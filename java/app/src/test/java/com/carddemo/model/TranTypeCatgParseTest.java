package com.carddemo.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class TranTypeCatgParseTest {
    @Test
    void parseTranType() {
        String line = "AA" + pad("Purchases", 50) + pad("", 8);
        TranTypeRecord tt = TranTypeRecord.parse(line);
        assertEquals("AA", tt.typeCd);
        assertEquals("Purchases", tt.desc);
    }

    @Test
    void parseTranCatg() {
        String line = "AA" + "0001" + pad("Groceries", 50) + pad("", 4);
        TranCatgRecord tc = TranCatgRecord.parse(line);
        assertEquals("AA", tc.typeCd);
        assertEquals(1, tc.catCd);
        assertEquals("Groceries", tc.desc);
    }

    private static String pad(String s, int len) { if (s == null) s = ""; return s.length() >= len ? s.substring(0, len) : s + " ".repeat(len - s.length()); }
}
