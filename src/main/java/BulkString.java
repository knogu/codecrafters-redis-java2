public class BulkString implements RespType {
    private final String string;

    public BulkString(String string) {
        this.string = string;
    }

    public String getValue() {
        return string;
    }

    @Override
    public String encode() {
        return "$" + string.length() + "\r\n" + string + "\r\n";
    }
}
