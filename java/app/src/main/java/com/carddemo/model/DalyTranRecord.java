package com.carddemo.model;

import com.carddemo.util.ZonedDecimal;

import java.math.BigDecimal;

public class DalyTranRecord {
    public String id;              // 16
    public String typeCd;          // 2
    public int catCd;              // 4
    public String source;          // 10
    public String desc;            // 100
    public BigDecimal amt;         // S9(9)V99 -> scale 2, 11 chars
    public long merchantId;        // 9
    public String merchantName;    // 50
    public String merchantCity;    // 50
    public String merchantZip;     // 10
    public String cardNum;         // 16
    public String origTs;          // 26
    public String procTs;          // 26

    public static final int LENGTH = 350;

    public static DalyTranRecord parse(String line) {
        if (line.length() < LENGTH) {
            line = String.format("%-" + LENGTH + "s", line);
        }
        DalyTranRecord r = new DalyTranRecord();
        int p = 0;
        r.id = line.substring(p, p += 16);
        r.typeCd = line.substring(p, p += 2);
        r.catCd = Integer.parseInt(line.substring(p, p += 4));
        r.source = line.substring(p, p += 10).trim();
        r.desc = line.substring(p, p += 100).trim();
        r.amt = ZonedDecimal.parse(line.substring(p, p += 11), 2);
        r.merchantId = Long.parseLong(line.substring(p, p += 9));
        r.merchantName = line.substring(p, p += 50).trim();
        r.merchantCity = line.substring(p, p += 50).trim();
        r.merchantZip = line.substring(p, p += 10).trim();
        r.cardNum = line.substring(p, p += 16);
        r.origTs = line.substring(p, p += 26);
        r.procTs = line.substring(p, p += 26);
        // FILLER 20 ignored
        return r;
    }
}
