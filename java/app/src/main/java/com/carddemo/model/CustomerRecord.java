package com.carddemo.model;

public class CustomerRecord {
    public int custId;              // 9
    public String firstName;        // 25
    public String middleName;       // 25
    public String lastName;         // 25
    public String addr1;            // 50
    public String addr2;            // 50
    public String addr3;            // 50
    public String stateCd;          // 2
    public String countryCd;        // 3
    public String zip;              // 10
    public String phone1;           // 15
    public String phone2;           // 15
    public String ssn;              // 9
    public String govtId;           // 20
    public String dob;              // 10 (YYYY-MM-DD)
    public String eftAccountId;     // 10
    public String primaryHolderInd; // 1
    public String ficoScore;        // 3

    public static final int LENGTH = 500;

    public static CustomerRecord parse(String line) {
        if (line.length() < LENGTH) line = String.format("%-" + LENGTH + "s", line);
        CustomerRecord r = new CustomerRecord();
        int p = 0;
        r.custId = Integer.parseInt(line.substring(p, p += 9));
        r.firstName = line.substring(p, p += 25).trim();
        r.middleName = line.substring(p, p += 25).trim();
        r.lastName = line.substring(p, p += 25).trim();
        r.addr1 = line.substring(p, p += 50).trim();
        r.addr2 = line.substring(p, p += 50).trim();
        r.addr3 = line.substring(p, p += 50).trim();
        r.stateCd = line.substring(p, p += 2).trim();
        r.countryCd = line.substring(p, p += 3).trim();
        r.zip = line.substring(p, p += 10).trim();
        r.phone1 = line.substring(p, p += 15).trim();
        r.phone2 = line.substring(p, p += 15).trim();
        r.ssn = line.substring(p, p += 9).trim();
        r.govtId = line.substring(p, p += 20).trim();
        r.dob = line.substring(p, p += 10).trim();
        r.eftAccountId = line.substring(p, p += 10).trim();
        r.primaryHolderInd = line.substring(p, p += 1);
        r.ficoScore = line.substring(p, p += 3).trim();
        return r;
    }

    public String toFixed() {
        StringBuilder sb = new StringBuilder(LENGTH);
        sb.append(zeroPad(custId, 9));
        sb.append(pad(firstName, 25));
        sb.append(pad(middleName, 25));
        sb.append(pad(lastName, 25));
        sb.append(pad(addr1, 50));
        sb.append(pad(addr2, 50));
        sb.append(pad(addr3, 50));
        sb.append(pad(stateCd, 2));
        sb.append(pad(countryCd, 3));
        sb.append(pad(zip, 10));
        sb.append(pad(phone1, 15));
        sb.append(pad(phone2, 15));
        sb.append(pad(ssn, 9));
        sb.append(pad(govtId, 20));
        sb.append(pad(dob, 10));
        sb.append(pad(eftAccountId, 10));
        sb.append(pad(primaryHolderInd, 1));
        sb.append(pad(ficoScore, 3));
        sb.append(" ".repeat(LENGTH - sb.length()));
        return sb.toString();
    }

    private static String pad(String s, int len) { if (s == null) s = ""; return s.length() >= len ? s.substring(0, len) : s + " ".repeat(len - s.length()); }
    private static String zeroPad(int v, int len) { String s = Integer.toString(v); return s.length() >= len ? s.substring(0, len) : "0".repeat(len - s.length()) + s; }
}
