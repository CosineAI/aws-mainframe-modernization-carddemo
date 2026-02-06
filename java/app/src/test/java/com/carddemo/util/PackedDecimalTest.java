package com.carddemo.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

public class PackedDecimalTest {
    @Test
    void roundTripOddDigits() {
        BigDecimal v = new BigDecimal("274");
        byte[] p = PackedDecimal.pack(v, 3, 0);
        // 27 4C expected
        assertArrayEquals(new byte[]{0x27, 0x4C}, p);
        BigDecimal u = PackedDecimal.unpack(p, 3, 0);
        assertEquals(v, u);
    }

    @Test
    void roundTripEvenDigits() {
        BigDecimal v = new BigDecimal("1234");
        byte[] p = PackedDecimal.pack(v, 4, 0);
        // Expected: 01 23 4C
        assertArrayEquals(new byte[]{0x01, 0x23, 0x4C}, p);
        BigDecimal u = PackedDecimal.unpack(p, 4, 0);
        assertEquals(v, u);
    }

    @Test
    void roundTripScale2() {
        BigDecimal v = new BigDecimal("-1317.22");
        byte[] p = PackedDecimal.pack(v, 12, 2);
        BigDecimal u = PackedDecimal.unpack(p, 12, 2);
        assertEquals(v, u);
    }
}
