import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.Channel;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Optional;
import java.util.Set;

import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;

import com.google.common.base.Preconditions;

public class Main {
    public static void main(String[] args) throws IOException {
        int port = 6379;
        String masterHostname = "";
        Integer masterPort = -1;
        for (int i = 0; i < args.length; i++) {
            if ("--replicaof".equalsIgnoreCase(args[i]) && i + 1 < args.length) {
                final String[] masterServerAddr = args[i + 1].split(" ");
                Preconditions.checkState(masterServerAddr.length == 2);
                masterHostname = masterServerAddr[0];
                masterPort = Integer.valueOf(masterServerAddr[1]);
                i++;
            }
            if ("--port".equalsIgnoreCase(args[i]) && i + 1 < args.length) {
                port = Integer.parseInt(args[i + 1]);
                i++;
            }
        }

        final DataStore dataStore = new DataStore();
        final Optional<Pair<String, Integer>> masterAddr = StringUtils.isBlank(masterHostname) ?
                                                           Optional.empty() :
                                                           Optional.of(Pair.of(masterHostname, masterPort));
        int handShakePhase = 0;
        final Handler handler = new Handler(dataStore, masterAddr);
        try (Selector selector = Selector.open();
             ServerSocketChannel server = ServerSocketChannel.open()) {

            if (masterAddr.isPresent()) {
                final InetSocketAddress masterAddress = new InetSocketAddress(masterAddr.get().getLeft(), masterAddr.get().getRight());
                final SocketChannel masterChannel = SocketChannel.open();
                masterChannel.configureBlocking(false);
                masterChannel.connect(masterAddress);
                masterChannel.register(selector, SelectionKey.OP_CONNECT);
            }

            server.setOption(StandardSocketOptions.SO_REUSEADDR, true);
            server.configureBlocking(false);
            server.bind(new InetSocketAddress(port));
            server.register(selector, SelectionKey.OP_ACCEPT);

            SocketChannel replicaChannel = null;

            while (true) {
                selector.select();
                Set<SelectionKey> keys = selector.selectedKeys();
                Iterator<SelectionKey> itr = keys.iterator();

                while (itr.hasNext()) {
                    SelectionKey key = itr.next();
                    itr.remove();

                    try {
                        if (!key.isValid()) continue;
                        if (key.isConnectable()) {
                            SocketChannel ch = (SocketChannel) key.channel();
                            ch.finishConnect();
                            ch.register(selector, SelectionKey.OP_READ, ByteBuffer.allocate(8192));
                            ByteBuffer out = ByteBuffer.wrap("*1\r\n$4\r\nPING\r\n".getBytes(StandardCharsets.UTF_8));
                            ch.write(out);
                        }
                        if (key.isAcceptable()) {
                            ServerSocketChannel ssc = (ServerSocketChannel) key.channel();
                            SocketChannel client = ssc.accept();
                            if (client != null) {
                                client.configureBlocking(false);
                                client.setOption(StandardSocketOptions.TCP_NODELAY, true);
                                client.register(selector, SelectionKey.OP_READ, ByteBuffer.allocate(8192));
                                System.out.println("Accepted from " + client.getRemoteAddress());
                            }

                        } else if (key.isReadable()) {
                            SocketChannel ch = (SocketChannel) key.channel();
                            ByteBuffer in = (ByteBuffer) key.attachment();

                            int n = ch.read(in);
                            if (n == -1) { closeKey(key); continue; }
                            if (n == 0) {
                                continue;
                            }

                            in.flip();
                            byte[] bytes = new byte[in.remaining()];
                            in.get(bytes);
                            final String strIn = new String(bytes, StandardCharsets.UTF_8);
                            System.out.println("strIn: " + strIn);
                            if (strIn.contains("PONG")) { // replication handshake
                                in.clear();
                                final String listeningPortCommandStr = String.format("*3\r\n$8\r\nREPLCONF\r\n$14\r\nlistening-port\r\n$4\r\n%d\r\n", port);
                                ByteBuffer out = ByteBuffer.wrap(listeningPortCommandStr.getBytes(StandardCharsets.UTF_8));
                                ch.write(out);
                                handShakePhase += 1;
                            } else if (strIn.contains("OK")) {
                                in.clear();
                                if (handShakePhase == 1) {
                                    ByteBuffer out = ByteBuffer.wrap(
                                            "*3\r\n$8\r\nREPLCONF\r\n$4\r\ncapa\r\n$6\r\npsync2\r\n".getBytes(
                                                    StandardCharsets.UTF_8));
                                    ch.write(out);
                                } else if (handShakePhase == 2) {
                                    ByteBuffer out = ByteBuffer.wrap(
                                            "*3\r\n$5\r\nPSYNC\r\n$1\r\n?\r\n$2\r\n-1\r\n".getBytes(
                                                    StandardCharsets.UTF_8));
                                    ch.write(out);
                                }
                                handShakePhase += 1;
                            } else if (strIn.contains("FULLRESYNC")) {
                                System.out.println("skipping fullResync response");
                            } else {
                                final Pair<RespType, ReplicationBehavior> result = handler.handle(strIn);
                                final ByteBuffer out = ByteBuffer.wrap(result.getLeft().encode());
                                ch.write(out);
                                switch (result.getRight()) {
                                    case START -> {
                                        replicaChannel = ch;
                                    }
                                    case PROPAGATE -> {
                                        if (replicaChannel != null) {
                                            replicaChannel.write(ByteBuffer.wrap(strIn.getBytes(StandardCharsets.UTF_8)));
                                        }
                                    }
                                    case NOOP -> {}
                                }
                                in.clear();

                                if (out.hasRemaining()) {
                                    key.attach(out);
                                    key.interestOps(key.interestOps() | SelectionKey.OP_WRITE);
                                } else {
                                    // if necessary to close
                                    // closeKey(key);
                                }
                            }
                        } else if (key.isWritable()) {
                            SocketChannel client = (SocketChannel) key.channel();
                            ByteBuffer buf = (ByteBuffer) key.attachment();

                            if (buf != null) {
                                client.write(buf);
                                if (buf.hasRemaining()) {
                                    System.out.println("couldn't write all data");
                                } else {
                                    buf.clear();
                                    key.interestOps(key.interestOps() & ~SelectionKey.OP_WRITE);
                                }
                            }
                        }
                    } catch (IOException e) {
                        closeKey(key);
                    }
                }
            }
        }
    }

    private static void closeKey(SelectionKey key) {
        try {
            Channel ch = key.channel();
            if (ch != null) ch.close();
        } catch (IOException ignore) {}
        key.cancel();
    }
}
