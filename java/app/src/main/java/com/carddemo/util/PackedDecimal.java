package com.carddemo.util;

import java.math.BigDecimal;
import java.math.BigInteger;

/** COMP-3 Packed Decimal utilities (mainframe-compatible). */
public final class PackedDecimal {
    private PackedDecimal() {}

    /** Pack a signed decimal value into COMP-3 (packed decimal) bytes. */
    public static byte[] pack(BigDecimal value, int totalDigits, int scale) {
        BigDecimal scaled = value.setScale(scale);
        BigInteger unscaled = scaled.movePointRight(scale).toBigIntegerExact();
        boolean negative = unscaled.signum() < 0;
        String digits = unscaled.abs().toString();
        if (digits.length() > totalDigits) {
            throw new IllegalArgumentException("Too many digits for packed decimal: " + digits.length() + "/" + totalDigits);
        }
        // Left pad with zeros to totalDigits
        digits = "0".repeat(totalDigits - digits.length()) + digits;
        // Ensure sign nibble becomes the low nibble of the last byte.
        // If the number of digits is even, prepend a half-digit '0' nibble.
        if ((digits.length() % 2) == 0) {
            digits = "0" + digits;
        }
        // Add sign nibble (low nibble of last byte)
        char signNibble = negative ? 'D' : 'C';
        String nibbles = digits + signNibble; // last nibble is sign
        int byteLen = (nibbles.length() + 1) / 2;
        byte[] out = new byte[byteLen];
        int ni = 0;
        for (int i = 0; i < byteLen; i++) {
            int hi = Character.digit(nibbles.charAt(ni++), 16);
            int lo = (ni < nibbles.length()) ? Character.digit(nibbles.charAt(ni++), 16) : 0;
            out[i] = (byte)((hi << 4) | lo);
        }
        return out;
    }

    /** Unpack COMP-3 bytes to BigDecimal with given total digits and scale. */
    public static BigDecimal unpack(byte[] bytes, int totalDigits, int scale) {
        StringBuilder sb = new StringBuilder(totalDigits);
        for (int i = 0; i < bytes.length; i++) {
            int b = bytes[i] & 0xFF;
            int hi = (b >>> 4) & 0x0F;
            int lo = b & 0x0F;
            if (i < bytes.length - 1) {
                if (hi > 9 || lo > 9) throw new IllegalArgumentException("Non-decimal digit nibble in packed value");
                sb.append((char) ('0' + hi));
                sb.append((char) ('0' + lo));
            } else {
                // last byte: hi is digit, lo is sign nibble (C/D/F)
                if (hi > 9) throw new IllegalArgumentException("Non-decimal digit nibble in packed last byte");
                sb.append((char) ('0' + hi));
                boolean negative;
                if (lo == 0x0C || lo == 0x0F) {
                    negative = false;
                } else if (lo == 0x0D) {
                    negative = true;
                } else {
                    throw new IllegalArgumentException("Invalid sign nibble in packed value: 0x" + Integer.toHexString(lo));
                }
                String digits = sb.toString();
                if (digits.length() > totalDigits) digits = digits.substring(digits.length() - totalDigits);
                BigInteger unscaled = new BigInteger(digits);
                if (negative) unscaled = unscaled.negate();
                return new BigDecimal(unscaled, scale);
            }
        }
        throw new IllegalArgumentException("Invalid packed decimal bytes");
    }
}
