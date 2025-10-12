import java.util.Base64;

import org.apache.commons.lang3.NotImplementedException;

public class EmtpyRdbFullSyncRes implements RespType {
    public EmtpyRdbFullSyncRes() {
    }

    @Override
    public String encodeStr() {
        throw new NotImplementedException();
    }

    static byte[] concat(byte[] a, byte[] b) {
        final byte[] result = new byte[a.length + b.length];
        System.arraycopy(a, 0, result, 0, a.length);
        System.arraycopy(b, 0, result, a.length, b.length);
        return result;
    }

    @Override
    public byte[] encode() {
        final byte[] emptyRdbBytes = Base64.getDecoder().decode("UkVESVMwMDEx+glyZWRpcy12ZXIFNy4yLjD6CnJlZGlzLWJpdHPAQPoFY3RpbWXCbQi8ZfoIdXNlZC1tZW3CsMQQAPoIYW9mLWJhc2XAAP/wbjv+wP9aog==");
        final byte[] header = ("$" + emptyRdbBytes.length + "\r\n").getBytes();
        final byte[] res = concat(header, emptyRdbBytes);
        return concat(new SimpleString("FULLRESYNC 8371b4fb1155b71f4a04d3e1bc3e18c4a990aeeb 0").encode(), res);
    }
}
