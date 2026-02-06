package com.carddemo.util;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Binary (COMP) encoding helpers - big-endian mainframe style. */
public final class BinaryUtil {
    private BinaryUtil() {}

    public static byte[] packSignedInt(long v, int digits) {
        int bytes = bytesForDigits(digits);
        ByteBuffer bb = ByteBuffer.allocate(bytes).order(ByteOrder.BIG_ENDIAN);
        if (bytes == 2) {
            bb.putShort((short) v);
        } else if (bytes == 4) {
            bb.putInt((int) v);
        } else {
            bb.putLong(v);
        }
        return bb.array();
    }

    public static long unpackSignedInt(byte[] bytes, int digits) {
        int needed = bytesForDigits(digits);
        if (bytes.length < needed) throw new IllegalArgumentException("Not enough bytes");
        ByteBuffer bb = ByteBuffer.wrap(bytes, 0, needed).order(ByteOrder.BIG_ENDIAN);
        if (needed == 2) return bb.getShort();
        if (needed == 4) return bb.getInt();
        return bb.getLong();
    }

    private static int bytesForDigits(int digits) {
        return digits <= 4 ? 2 : digits <= 9 ? 4 : 8;
    }
}
