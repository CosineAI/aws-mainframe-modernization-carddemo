package com.carddemo.model;

public class TranCatgRecord {
    public String typeCd;  // X(02)
    public int catCd;      // 9(04)
    public String desc;    // X(50)
    public static final int LENGTH = 60;

    public static String key(String typeCd, int catCd) {
        return typeCd + String.format("%04d", catCd);
    }

    public static TranCatgRecord parse(String line) {
        if (line.length() < LENGTH) line = String.format("%-" + LENGTH + "s", line);
        TranCatgRecord r = new TranCatgRecord();
        int p = 0;
        r.typeCd = line.substring(p, p += 2);
        r.catCd = Integer.parseInt(line.substring(p, p += 4));
        r.desc = line.substring(p, p += 50).trim();
        return r;
    }
}
