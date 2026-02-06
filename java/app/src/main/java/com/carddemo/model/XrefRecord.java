package com.carddemo.model;

public class XrefRecord {
    public String cardNum;   // 16
    public int custId;       // 9
    public long acctId;      // 11

    public static final int LENGTH = 50;

    public static XrefRecord parse(String line) {
        if (line.length() < LENGTH) {
            line = String.format("%-" + LENGTH + "s", line);
        }
        XrefRecord r = new XrefRecord();
        int p = 0;
        r.cardNum = line.substring(p, p += 16);
        r.custId = Integer.parseInt(line.substring(p, p += 9));
        r.acctId = Long.parseLong(line.substring(p, p += 11));
        return r;
    }
}
