package com.carddemo.model;

import com.carddemo.util.ZonedDecimal;

import java.math.BigDecimal;

public class TransRecord {
    public String id;              // 16
    public String typeCd;          // 2
    public int catCd;              // 4
    public String source;          // 10
    public String desc;            // 100
    public BigDecimal amt;         // S9(9)V99
    public long merchantId;        // 9
    public String merchantName;    // 50
    public String merchantCity;    // 50
    public String merchantZip;     // 10
    public String cardNum;         // 16
    public String origTs;          // 26
    public String procTs;          // 26

    public static final int LENGTH = 350;

    public static TransRecord parseFixed(String line) {
        if (line.length() < LENGTH) {
            line = String.format("%-" + LENGTH + "s", line);
        }
        TransRecord r = new TransRecord();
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
        return r;
    }

    public String toFixed() {
        StringBuilder sb = new StringBuilder(LENGTH);
        sb.append(pad(id, 16));
        sb.append(pad(typeCd, 2));
        sb.append(zeroPad(catCd, 4));
        sb.append(pad(source, 10));
        sb.append(pad(desc, 100));
        sb.append(ZonedDecimal.format(amt, 11, 2));
        sb.append(zeroPad(merchantId, 9));
        sb.append(pad(merchantName, 50));
        sb.append(pad(merchantCity, 50));
        sb.append(pad(merchantZip, 10));
        sb.append(pad(cardNum, 16));
        sb.append(pad(origTs, 26));
        sb.append(pad(procTs, 26));
        sb.append(" ".repeat(20)); // filler
        return sb.toString();
    }

    private static String pad(String s, int len) {
        if (s == null) s = "";
        if (s.length() >= len) return s.substring(0, len);
        return s + " ".repeat(len - s.length());
    }
    private static String zeroPad(long v, int len) { return zeroPad(Long.toString(v), len); }
    private static String zeroPad(int v, int len) { return zeroPad(Integer.toString(v), len); }
    private static String zeroPad(String s, int len) {
        if (s.length() >= len) return s.substring(0, len);
        return "0".repeat(len - s.length()) + s;
    }
}
