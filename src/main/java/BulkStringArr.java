import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

// TODO: consider to accept any type of children
public class BulkStringArr implements RespType {
    List<BulkString> children = new ArrayList<>();

    // e.g., for getting command name
    public String getFirst() {
        return children.getFirst().getValue();
    }

    // e.g., for getting args
    public List<String> getFromSecond() {
        if (children.size() < 2) {
            return List.of();
        }
        return children.subList(1, children.size()).stream().map(BulkString::getValue).collect(Collectors.toList());
    }

    @Override
    public String encodeStr() {
        // todo
        return "";
    }
}
