public class BulkString implements RespType {
    private final String string;

    public BulkString(String string) {
        this.string = string;
    }

    public String getValue() {
        return string;
    }

    @Override
    public String encodeStr() {
        if (string == null) {
            return "$-1\r\n";
        }
        return "$" + string.length() + "\r\n" + string + "\r\n";
    }
}
