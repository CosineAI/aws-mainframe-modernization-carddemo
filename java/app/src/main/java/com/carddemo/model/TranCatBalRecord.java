package com.carddemo.model;

import com.carddemo.util.ZonedDecimal;

import java.math.BigDecimal;

public class TranCatBalRecord {
    public long acctId;       // 11
    public String typeCd;     // 2
    public int catCd;         // 4
    public BigDecimal bal;    // S9(9)V99 -> 11 chars

    public static final int LENGTH = 50;

    public static String key(long acctId, String typeCd, int catCd) {
        return String.format("%011d%s%04d", acctId, typeCd, catCd);
    }

    public static TranCatBalRecord parse(String line) {
        if (line.length() < LENGTH) line = String.format("%-" + LENGTH + "s", line);
        TranCatBalRecord r = new TranCatBalRecord();
        int p = 0;
        r.acctId = Long.parseLong(line.substring(p, p += 11));
        r.typeCd = line.substring(p, p += 2);
        r.catCd = Integer.parseInt(line.substring(p, p += 4));
        r.bal = ZonedDecimal.parse(line.substring(p, p += 11), 2);
        return r;
    }

    public String toFixed() {
        StringBuilder sb = new StringBuilder(LENGTH);
        sb.append(String.format("%011d", acctId));
        sb.append(typeCd);
        sb.append(String.format("%04d", catCd));
        sb.append(ZonedDecimal.format(bal, 11, 2));
        sb.append(" ".repeat(22));
        return sb.toString();
    }
}
