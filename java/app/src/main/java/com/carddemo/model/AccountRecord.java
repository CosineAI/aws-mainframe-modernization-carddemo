package com.carddemo.model;

import com.carddemo.util.ZonedDecimal;

import java.math.BigDecimal;

public class AccountRecord {
    public long acctId;                   // 11
    public String activeStatus;           // 1
    public BigDecimal currBal;            // S9(10)V99 -> 12 chars
    public BigDecimal creditLimit;        // S9(10)V99
    public BigDecimal cashCreditLimit;    // S9(10)V99
    public String openDate;               // X(10)
    public String expirationDate;         // X(10)
    public String reissueDate;            // X(10)
    public BigDecimal currCycleCredit;    // S9(10)V99
    public BigDecimal currCycleDebit;     // S9(10)V99
    // Note: In ASCII fixture, groupId appears before addrZip (contrary to copybook order).
    // Parse accordingly to match data: groupId at 103-112, addrZip at 113-122.
    public String groupId;                // X(10)
    public String addrZip;                // X(10)

    public static final int LENGTH = 300;

    public static AccountRecord parse(String line) {
        if (line.length() < LENGTH) line = String.format("%-" + LENGTH + "s", line);
        AccountRecord r = new AccountRecord();
        int p = 0;
        r.acctId = Long.parseLong(line.substring(p, p += 11));
        r.activeStatus = line.substring(p, p += 1);
        r.currBal = ZonedDecimal.parse(line.substring(p, p += 12), 2);
        r.creditLimit = ZonedDecimal.parse(line.substring(p, p += 12), 2);
        r.cashCreditLimit = ZonedDecimal.parse(line.substring(p, p += 12), 2);
        r.openDate = line.substring(p, p += 10);
        r.expirationDate = line.substring(p, p += 10);
        r.reissueDate = line.substring(p, p += 10);
        r.currCycleCredit = ZonedDecimal.parse(line.substring(p, p += 12), 2);
        r.currCycleDebit = ZonedDecimal.parse(line.substring(p, p += 12), 2);
        // Swap: groupId first (103-112), then addrZip (113-122)
        r.groupId = line.substring(p, p += 10);
        r.addrZip = line.substring(p, p += 10);
        return r;
    }

    public String toFixed() {
        StringBuilder sb = new StringBuilder(LENGTH);
        sb.append(zeroPad(acctId, 11));
        sb.append(activeStatus);
        sb.append(ZonedDecimal.format(currBal, 12, 2));
        sb.append(ZonedDecimal.format(creditLimit, 12, 2));
        sb.append(ZonedDecimal.format(cashCreditLimit, 12, 2));
        sb.append(pad(openDate, 10));
        sb.append(pad(expirationDate, 10));
        sb.append(pad(reissueDate, 10));
        sb.append(ZonedDecimal.format(currCycleCredit, 12, 2));
        sb.append(ZonedDecimal.format(currCycleDebit, 12, 2));
        // Swap: write groupId then addrZip to align with fixtures
        sb.append(pad(groupId, 10));
        sb.append(pad(addrZip, 10));
        sb.append(" ".repeat(300 - sb.length()));
        return sb.toString();
    }

    private static String pad(String s, int len) { if (s == null) s = ""; return s.length() >= len ? s.substring(0, len) : s + " ".repeat(len - s.length()); }
    private static String zeroPad(long v, int len) { String s = Long.toString(v); return s.length() >= len ? s.substring(0, len) : "0".repeat(len - s.length()) + s; }
}
