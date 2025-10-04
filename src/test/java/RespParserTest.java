import static org.junit.Assert.*;

import org.junit.Test;

public class RespParserTest {
    @Test
    public void parseBulkString() {
        final String input = "$5\r\nhello\r\n";
        final BulkString res = (BulkString) RespParser.parse(input);
        assertEquals("hello", res.getValue());
    }

    @Test
    public void parseArrayOfBulkString() {
        final String input = "*2\r\n$5\r\nhello\r\n$5\r\nworld\r\n";
        final BulkStringArr res = (BulkStringArr) RespParser.parse(input);
        assertEquals(2, res.children.size());
        assertEquals("hello", ((BulkString) res.children.get(0)).getValue());
        assertEquals("world", ((BulkString) res.children.get(1)).getValue());
    }
}
