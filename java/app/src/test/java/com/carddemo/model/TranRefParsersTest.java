package com.carddemo.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class TranRefParsersTest {
    @Test
    void parseTranType() {
        String line = "PU" + String.format("%-50s", "Purchase");
        TranTypeRecord r = TranTypeRecord.parse(line);
        assertEquals("PU", r.typeCd);
        assertEquals("Purchase", r.desc);
    }

    @Test
    void parseTranCatg() {
        String line = "PU" + "0123" + String.format("%-50s", "Electronics");
        TranCatgRecord r = TranCatgRecord.parse(line);
        assertEquals("PU", r.typeCd);
        assertEquals(123, r.catCd);
        assertEquals("Electronics", r.desc);
        assertEquals("PU0123", TranCatgRecord.key(r.typeCd, r.catCd));
    }
}
