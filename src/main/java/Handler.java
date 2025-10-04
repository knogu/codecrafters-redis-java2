import java.util.Collections;
import java.util.List;

import org.apache.commons.lang3.tuple.Pair;

import com.google.common.base.Preconditions;

public final class Handler {
    private Handler() {}

    private enum Command {
        PING,
        ECHO
    }

    private static Pair<Command, List<String>> parse(String in) {
        final RespType inResp = RespParser.parse(in);
        Preconditions.checkState(inResp instanceof BulkStringArr);
        final String commandName = ((BulkStringArr) inResp).getFirst();
        if ("PING".equals(commandName)) {
            return Pair.of(Command.PING, Collections.emptyList());
        } else {
            final List<String> args = ((BulkStringArr) inResp).getFromSecond();
            return Pair.of(Command.ECHO, args);
        }
    }

    private static RespType handle(Pair<Command, List<String>> commandAndArg) {
        final Command command = commandAndArg.getLeft();
        final List<String> args = commandAndArg.getRight();
        return switch (command) {
            case PING -> new SimpleString("PONG");
            case ECHO -> new BulkString(args.getFirst());
        };
    }

    public static RespType handle(String in) {
        final Pair<Command, List<String>> commandAndArg = parse(in);
        return handle(commandAndArg);
    }
}
