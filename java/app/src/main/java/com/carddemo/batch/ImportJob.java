package com.carddemo.batch;

import com.carddemo.model.*;
import com.carddemo.util.BinaryUtil;
import com.carddemo.util.PackedDecimal;
import com.carddemo.util.ZonedDecimal;

import java.io.*;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Java equivalent of CBIMPORT: parse 500-byte export.bin and split. */
public class ImportJob {
    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("Usage: ImportJob <exportFile> <outputDir>");
            System.exit(12);
        }
        Path exportFile = Path.of(args[0]);
        Path outputDir = Path.of(args[1]);
        Files.createDirectories(outputDir);
        System.out.println("START OF EXECUTION OF PROGRAM CBIMPORT (Java)");

        List<String> custOut = new ArrayList<>();
        List<String> acctOut = new ArrayList<>();
        List<String> xrefOut = new ArrayList<>();
        List<String> tranOut = new ArrayList<>();
        List<String> cardOut = new ArrayList<>();

        try (InputStream in = new BufferedInputStream(Files.newInputStream(exportFile))) {
            byte[] rec = new byte[500];
            int n;
            while ((n = in.read(rec)) == 500) {
                char typ = (char) rec[0];
                // header offsets: 1 (type) + 26 (ts) + 4 (seq) + 4 (branch) + 5 (region) = 40
                int off = 40;
                switch (typ) {
                    case 'C': {
                        // Customer
                        int custId = (int) BinaryUtil.unpackSignedInt(slice(rec, off, 2 + 2), 9); off += 4;
                        String first = ascii(rec, off, 25); off += 25;
                        String mid = ascii(rec, off, 25); off += 25;
                        String last = ascii(rec, off, 25); off += 25;
                        String addr1 = ascii(rec, off, 50); off += 50;
                        String addr2 = ascii(rec, off, 50); off += 50;
                        String addr3 = ascii(rec, off, 50); off += 50;
                        String state = ascii(rec, off, 2); off += 2;
                        String country = ascii(rec, off, 3); off += 3;
                        String zip = ascii(rec, off, 10); off += 10;
                        String phone1 = ascii(rec, off, 15); off += 15;
                        String phone2 = ascii(rec, off, 15); off += 15;
                        String ssn = ascii(rec, off, 9); off += 9;
                        String govt = ascii(rec, off, 20); off += 20;
                        String dob = ascii(rec, off, 10); off += 10;
                        String eft = ascii(rec, off, 10); off += 10;
                        String pri = ascii(rec, off, 1); off += 1;
                        BigDecimal fico = PackedDecimal.unpack(slice(rec, off, 2), 3, 0); off += 2;
                        CustomerRecord c = new CustomerRecord();
                        c.custId = custId; c.firstName = first; c.middleName = mid; c.lastName = last;
                        c.addr1 = addr1; c.addr2 = addr2; c.addr3 = addr3; c.stateCd = state; c.countryCd = country; c.zip = zip;
                        c.phone1 = phone1; c.phone2 = phone2; c.ssn = ssn; c.govtId = govt; c.dob = dob; c.eftAccountId = eft;
                        c.primaryHolderInd = pri; c.ficoScore = String.format("%03d", fico.intValue());
                        custOut.add(c.toFixed());
                        break;
                    }
                    case 'A': {
                        AccountRecord a = new AccountRecord();
                        a.acctId = Long.parseLong(ascii(rec, off, 11)); off += 11;
                        a.activeStatus = ascii(rec, off, 1); off += 1;
                        a.currBal = PackedDecimal.unpack(slice(rec, off, 7), 12, 2); off += 7;
                        a.creditLimit = ZonedDecimal.parse(ascii(rec, off, 12), 2); off += 12;
                        a.cashCreditLimit = PackedDecimal.unpack(slice(rec, off, 7), 12, 2); off += 7;
                        a.openDate = ascii(rec, off, 10); off += 10;
                        a.expirationDate = ascii(rec, off, 10); off += 10;
                        a.reissueDate = ascii(rec, off, 10); off += 10;
                        a.currCycleCredit = ZonedDecimal.parse(ascii(rec, off, 12), 2); off += 12;
                        long debitScaled = BinaryUtil.unpackSignedInt(slice(rec, off, 8), 12); off += 8;
                        a.currCycleDebit = new BigDecimal(debitScaled).movePointLeft(2);
                        a.addrZip = ascii(rec, off, 10); off += 10;
                        a.groupId = ascii(rec, off, 10); off += 10;
                        acctOut.add(a.toFixed());
                        break;
                    }
                    case 'X': {
                        String cardNum = ascii(rec, off, 16); off += 16;
                        int custId = Integer.parseInt(ascii(rec, off, 9)); off += 9;
                        long acctId = BinaryUtil.unpackSignedInt(slice(rec, off, 8), 11); off += 8;
                        XrefRecord x = new XrefRecord();
                        x.cardNum = cardNum; x.custId = custId; x.acctId = acctId;
                        xrefOut.add(String.format("%s%09d%011d", cardNum, custId, acctId));
                        break;
                    }
                    case 'T': {
                        String id = ascii(rec, off, 16); off += 16;
                        String typeCd = ascii(rec, off, 2); off += 2;
                        int catCd = Integer.parseInt(ascii(rec, off, 4)); off += 4;
                        String src = ascii(rec, off, 10).trim(); off += 10;
                        String desc = ascii(rec, off, 100).trim(); off += 100;
                        BigDecimal amt = PackedDecimal.unpack(slice(rec, off, 6), 11, 2); off += 6;
                        long merchId = BinaryUtil.unpackSignedInt(slice(rec, off, 4), 9); off += 4;
                        String merchName = ascii(rec, off, 50).trim(); off += 50;
                        String merchCity = ascii(rec, off, 50).trim(); off += 50;
                        String merchZip = ascii(rec, off, 10).trim(); off += 10;
                        String card = ascii(rec, off, 16); off += 16;
                        String origTs = ascii(rec, off, 26); off += 26;
                        String procTs = ascii(rec, off, 26); off += 26;
                        TransRecord t = new TransRecord();
                        t.id = id; t.typeCd = typeCd; t.catCd = catCd; t.source = src; t.desc = desc; t.amt = amt;
                        t.merchantId = merchId; t.merchantName = merchName; t.merchantCity = merchCity; t.merchantZip = merchZip;
                        t.cardNum = card; t.origTs = origTs; t.procTs = procTs;
                        tranOut.add(t.toFixed());
                        break;
                    }
                    case 'D': {
                        String card = ascii(rec, off, 16); off += 16;
                        long acctId = BinaryUtil.unpackSignedInt(slice(rec, off, 8), 11); off += 8;
                        int cvv = (int) BinaryUtil.unpackSignedInt(slice(rec, off, 2), 3); off += 2;
                        String embossed = ascii(rec, off, 50).trim(); off += 50;
                        String exp = ascii(rec, off, 10).trim(); off += 10;
                        String status = ascii(rec, off, 1); off += 1;
                        CardRecord c = new CardRecord();
                        c.cardNum = card; c.acctId = acctId; c.cvv = cvv; c.embossedName = embossed; c.expirationDate = exp; c.activeStatus = status;
                        cardOut.add(c.toFixed());
                        break;
                    }
                    default:
                        throw new IllegalStateException("Unknown record type: " + typ);
                }
            }
        }
        Files.write(outputDir.resolve("custdata_import.txt"), custOut);
        Files.write(outputDir.resolve("acctdata_import.txt"), acctOut);
        Files.write(outputDir.resolve("cardxref_import.txt"), xrefOut);
        Files.write(outputDir.resolve("tranfile_import.txt"), tranOut);
        Files.write(outputDir.resolve("carddata_import.txt"), cardOut);
        System.out.println("END OF EXECUTION OF PROGRAM CBIMPORT (Java)");
    }

    private static byte[] slice(byte[] src, int off, int len) {
        byte[] out = new byte[len];
        System.arraycopy(src, off, out, 0, len);
        return out;
    }
    private static String ascii(byte[] src, int off, int len) {
        return new String(src, off, len);
    }
}
