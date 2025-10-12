import java.nio.charset.StandardCharsets;

interface RespType {
    String encodeStr();

    default byte[] encode() {
        return encodeStr().getBytes(StandardCharsets.UTF_8);
    }
}
