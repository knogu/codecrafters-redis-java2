import org.apache.commons.lang3.tuple.Pair;
import com.google.common.base.Preconditions;

public final class RespParser {
    private RespParser() {}

    private static Pair<Integer, Integer> getNum(String input, int idx) {
        int num = 0;
        while (Character.isDigit(input.charAt(idx))) {
            num *= 10;
            num += Character.digit(input.charAt(idx), 10);
            idx += 1;
        }
        return Pair.of(idx, num);
    }

    private static int assertSplit(String input, int idx) {
        Preconditions.checkState(input.charAt(idx) == '\r');
        Preconditions.checkState(input.charAt(idx + 1) == '\n');
        return idx + 2;
    }

    private static Pair<Integer, RespType> parse(String input, int idx) {
        if (input.charAt(idx) == '*') {
            idx += 1;
            final BulkStringArr arr = new BulkStringArr();
            final var getNumResult = getNum(input, idx);
            final int cnt = getNumResult.getRight();
            idx = getNumResult.getLeft();
            idx = assertSplit(input, idx);
            for (int i = 0; i < cnt; i++) {
                final Pair<Integer, RespType> child = parse(input, idx);
                arr.children.add((BulkString) child.getRight());
                idx = child.getLeft();
            }
            return Pair.of(idx, arr);
        }
        if (input.charAt(idx) == '$') {
            idx += 1;
            final var getNumResult = getNum(input, idx);
            idx = getNumResult.getLeft();
            final int len = getNumResult.getRight();
            idx = assertSplit(input, idx);
            final RespType str = new BulkString(input.substring(idx, idx + len));
            idx += len;
            idx = assertSplit(input, idx);
            return Pair.of(idx, str);
        }
        throw new IllegalStateException("unexpected");
    }

    public static RespType parse(String input) {
        return parse(input, 0).getRight();
    }
}
