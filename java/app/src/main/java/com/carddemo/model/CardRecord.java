package com.carddemo.model;

public class CardRecord {
    public String cardNum;     // 16
    public long acctId;        // 11
    public int cvv;            // 3
    public String embossedName;// 50
    public String expirationDate; // 10
    public String activeStatus;   // 1

    public static final int LENGTH = 150;

    public static CardRecord parse(String line) {
        if (line.length() < LENGTH) line = String.format("%-" + LENGTH + "s", line);
        CardRecord r = new CardRecord();
        int p = 0;
        r.cardNum = line.substring(p, p += 16);
        r.acctId = Long.parseLong(line.substring(p, p += 11));
        r.cvv = Integer.parseInt(line.substring(p, p += 3));
        r.embossedName = line.substring(p, p += 50).trim();
        r.expirationDate = line.substring(p, p += 10).trim();
        r.activeStatus = line.substring(p, p += 1);
        return r;
    }

    public String toFixed() {
        StringBuilder sb = new StringBuilder(LENGTH);
        sb.append(pad(cardNum, 16));
        sb.append(zeroPad(acctId, 11));
        sb.append(zeroPad(cvv, 3));
        sb.append(pad(embossedName, 50));
        sb.append(pad(expirationDate, 10));
        sb.append(pad(activeStatus, 1));
        sb.append(" ".repeat(LENGTH - sb.length()));
        return sb.toString();
    }

    private static String pad(String s, int len) { if (s == null) s = ""; return s.length() >= len ? s.substring(0, len) : s + " ".repeat(len - s.length()); }
    private static String zeroPad(long v, int len) { String s = Long.toString(v); return s.length() >= len ? s.substring(0, len) : "0".repeat(len - s.length()) + s; }
    private static String zeroPad(int v, int len) { String s = Integer.toString(v); return s.length() >= len ? s.substring(0, len) : "0".repeat(len - s.length()) + s; }
}
