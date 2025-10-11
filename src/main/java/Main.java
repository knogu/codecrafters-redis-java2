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
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        int port = 6379;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equalsIgnoreCase("--port") && i + 1 < args.length) {
                port = Integer.parseInt(args[i + 1]);
                i++;
            }
        }

        final DataStore dataStore = new DataStore();
        final Handler handler = new Handler(dataStore);
        try (Selector selector = Selector.open();
             ServerSocketChannel server = ServerSocketChannel.open()) {

            server.setOption(StandardSocketOptions.SO_REUSEADDR, true);
            server.configureBlocking(false);
            server.bind(new InetSocketAddress(port));
            server.register(selector, SelectionKey.OP_ACCEPT);

            while (true) {
                selector.select();
                Set<SelectionKey> keys = selector.selectedKeys();
                Iterator<SelectionKey> itr = keys.iterator();

                while (itr.hasNext()) {
                    SelectionKey key = itr.next();
                    itr.remove();

                    try {
                        if (!key.isValid()) continue;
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
                            String res = handler.handle(strIn).encode();
                            in.clear();

                            ByteBuffer out = ByteBuffer.wrap(res.getBytes(StandardCharsets.UTF_8));
                            ch.write(out);

                            if (out.hasRemaining()) {
                                key.attach(out);
                                key.interestOps(key.interestOps() | SelectionKey.OP_WRITE);
                            } else {
                                // if necessary to close
                                // closeKey(key);
                            }
                        } else if (key.isWritable()) {
                            SocketChannel client = (SocketChannel) key.channel();
                            ByteBuffer buf = (ByteBuffer) key.attachment();

                            if (buf != null) {
                                client.write(buf);
                                if (!buf.hasRemaining()) {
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
