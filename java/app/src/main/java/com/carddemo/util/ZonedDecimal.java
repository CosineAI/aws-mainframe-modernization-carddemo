package com.carddemo.util;

import java.math.BigDecimal;

/**
 * Utility to parse and format COBOL DISPLAY signed zoned decimals as found in the ASCII sample files.
 * CardDemo ASCII data uses EBCDIC overpunch characters in the last character for the sign:
 *   Positive: { = 0, A..I = 1..9
 *   Negative: } = 0, J..R = 1..9
 * The rest of the digits are 0-9.
 */
public final class ZonedDecimal {

    private ZonedDecimal() {}

    /**
     * Parse a signed zoned-decimal string (without explicit decimal point) into BigDecimal.
     * scale specifies the number of fractional digits (e.g., V99 -> scale=2).
     */
    public static BigDecimal parse(String s, int scale) {
        if (s == null || s.isEmpty()) return BigDecimal.ZERO;
        s = s.trim();
        if (s.isEmpty()) return BigDecimal.ZERO;
        char last = s.charAt(s.length() - 1);
        boolean negative = false;
        int digit;
        if (last >= '0' && last <= '9') {
            digit = last - '0';
        } else {
            switch (last) {
                case '{': digit = 0; negative = false; break; // +0
                case '}': digit = 0; negative = true;  break; // -0
                case 'A': case 'B': case 'C': case 'D': case 'E': case 'F': case 'G': case 'H': case 'I':
                    digit = (last - 'A') + 1; negative = false; break;
                case 'J': case 'K': case 'L': case 'M': case 'N': case 'O': case 'P': case 'Q': case 'R':
                    digit = (last - 'J') + 1; negative = true;  break;
                default:
                    // Some datasets may use ASCII strict zoned negatives p..y
                    if (last >= 'p' && last <= 'y') { digit = (last - 'p'); negative = true; }
                    else throw new IllegalArgumentException("Unexpected zoned-decimal sign char: '" + last + "' in '" + s + "'");
            }
        }
        String body = s.substring(0, s.length() - 1) + digit;
        // Remove leading spaces
        body = body.replaceAll("[^0-9]", "");
        if (body.isEmpty()) body = "0";
        BigDecimal val = new BigDecimal(body);
        if (scale > 0) val = val.movePointLeft(scale);
        if (negative && val.signum() != 0) val = val.negate();
        return val;
    }

    public static String format(BigDecimal value, int length, int scale) {
        if (value == null) value = BigDecimal.ZERO;
        boolean negative = value.signum() < 0;
        BigDecimal scaled = value.abs().movePointRight(scale);
        String digits = scaled.setScale(0).toPlainString();
        if (digits.length() > length) throw new IllegalArgumentException("Value too large: " + value + " for length " + length);
        // last digit replaced with overpunch
        char lastDigit = digits.charAt(digits.length() - 1);
        char over;
        switch (lastDigit) {
            case '0': over = negative ? '}' : '{'; break;
            case '1': over = negative ? 'J' : 'A'; break;
            case '2': over = negative ? 'K' : 'B'; break;
            case '3': over = negative ? 'L' : 'C'; break;
            case '4': over = negative ? 'M' : 'D'; break;
            case '5': over = negative ? 'N' : 'E'; break;
            case '6': over = negative ? 'O' : 'F'; break;
            case '7': over = negative ? 'P' : 'G'; break;
            case '8': over = negative ? 'Q' : 'H'; break;
            case '9': over = negative ? 'R' : 'I'; break;
            default: throw new IllegalArgumentException("Invalid digit: " + lastDigit);
        }
        String body = digits.substring(0, digits.length() - 1) + over;
        return leftPad(body, length, '0');
    }

    private static String leftPad(String s, int length, char ch) {
        if (s.length() >= length) return s;
        return String.valueOf(ch).repeat(length - s.length()) + s;
    }
}
