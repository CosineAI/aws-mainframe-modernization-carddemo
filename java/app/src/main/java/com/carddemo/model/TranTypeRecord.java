package com.carddemo.model;

public class TranTypeRecord {
    public String typeCd;      // X(02)
    public String desc;        // X(50)
    public static final int LENGTH = 60;

    public static TranTypeRecord parse(String line) {
        if (line.length() < LENGTH) line = String.format("%-" + LENGTH + "s", line);
        TranTypeRecord r = new TranTypeRecord();
        int p = 0;
        r.typeCd = line.substring(p, p += 2);
        r.desc = line.substring(p, p += 50).trim();
        return r;
    }
}
