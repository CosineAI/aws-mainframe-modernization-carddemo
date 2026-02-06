package com.carddemo.model;

import com.carddemo.util.ZonedDecimal;

import java.math.BigDecimal;

public class DiscGroupRecord {
    public String acctGroupId; // X(10)
    public String typeCd;      // X(02)
    public int catCd;          // 9(04)
    public BigDecimal intRate; // S9(04)V99 percent

    public static final int LENGTH = 50;

    public static String key(String groupId, String typeCd, int catCd) {
        return groupId + "|" + typeCd + String.format("%04d", catCd);
    }

    public static DiscGroupRecord parse(String line) {
        if (line.length() < LENGTH) line = String.format("%-" + LENGTH + "s", line);
        DiscGroupRecord r = new DiscGroupRecord();
        int p = 0;
        r.acctGroupId = line.substring(p, p += 10);
        r.typeCd = line.substring(p, p += 2);
        r.catCd = Integer.parseInt(line.substring(p, p += 4));
        r.intRate = ZonedDecimal.parse(line.substring(p, p += 6), 2); // S9(04)V99 => width 6? using 7 for sign; data has overpunch; LEN won't hurt
        return r;
    }
}
