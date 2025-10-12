import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.StringJoiner;

import org.apache.commons.lang3.tuple.Pair;

import com.google.common.base.Preconditions;

public final class Handler {
    private final DataStore dataStore;
    private final Optional<Pair<String, Integer>> masterAddr;

    public Handler(DataStore dataStore, Optional<Pair<String, Integer>> masterAddr) {
        this.dataStore = dataStore;
        this.masterAddr = masterAddr;
    }

    private enum Command {
        PING,
        ECHO,
        GET,
        SET,
        INFO,
        REPLCONF,
    }

    // todo: refactor
    private static Pair<Command, List<String>> parse(String in) {
        final RespType inResp = RespParser.parse(in);
        Preconditions.checkState(inResp instanceof BulkStringArr);
        final String commandName = ((BulkStringArr) inResp).getFirst();
        final List<String> args = ((BulkStringArr) inResp).getFromSecond();
        if ("PING".equals(commandName)) {
            return Pair.of(Command.PING, Collections.emptyList());
        } else if ("ECHO".equals(commandName)) {
            return Pair.of(Command.ECHO, args);
        } else if ("GET".equalsIgnoreCase(commandName)) {
            return Pair.of(Command.GET, args);
        } else if ("SET".equalsIgnoreCase(commandName)) {
            return Pair.of(Command.SET, args);
        } else if ("INFO".equalsIgnoreCase(commandName)){
            return Pair.of(Command.INFO, args);
        } else if ("REPLCONF".equalsIgnoreCase(commandName)) {
            return Pair.of(Command.REPLCONF, args);
        }
        else {
            throw new IllegalStateException("unknown command name " + commandName);
        }
    }

    private RespType handle(Pair<Command, List<String>> commandAndArg) {
        final Command command = commandAndArg.getLeft();
        final List<String> args = commandAndArg.getRight();
        return switch (command) {
            case PING -> new SimpleString("PONG");
            case ECHO -> new BulkString(args.getFirst());
            case GET -> new BulkString(dataStore.get(args.getFirst()));
            case SET -> {
                // expiry
                Optional<Duration> duration = Optional.empty();
                if (3 <= args.size()) {
                    if (args.get(2).equalsIgnoreCase("PX")) {
                        final long millis = Long.parseLong(args.get(3));
                        duration = Optional.of(Duration.ofMillis(millis));
                    } else if (args.get(2).equalsIgnoreCase("EX")) {
                        final long s = Long.parseLong(args.get(3));
                        duration = Optional.of(Duration.ofSeconds(s));
                    }
                }
                dataStore.put(args.getFirst(), args.get(1), duration);
                yield new SimpleString("OK");
            }
            case INFO -> {
                if (masterAddr.isPresent()) {
                    yield new BulkString("role:slave");
                } else {
                    final StringJoiner joiner = new StringJoiner("\r\n");
                    joiner.add("role:master");
                    joiner.add("master_replid:8371b4fb1155b71f4a04d3e1bc3e18c4a990aeeb"); // psuedo random
                    joiner.add("master_repl_offset:0"); // todo: fill correct value
                    yield new BulkString(joiner.toString());
                }
            }
            case REPLCONF -> {
                yield new BulkString("OK");
            }
        };
    }

    public RespType handle(String in) {
        final Pair<Command, List<String>> commandAndArg = parse(in);
        return handle(commandAndArg);
    }
}
