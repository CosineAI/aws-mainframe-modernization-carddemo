package com.carddemo.batch;

import com.carddemo.model.*;
import com.carddemo.util.PackedDecimal;
import com.carddemo.util.ZonedDecimal;
import com.carddemo.util.BinaryUtil;

import java.io.*;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Java equivalent of CBEXPORT: produce 500-byte multi-record export file. */
public class ExportJob {
    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Usage: ExportJob <inputDir(out)> <refDir(ASCII)> <outputDir>");
            System.exit(12);
        }
        Path inputDir = Path.of(args[0]); // outDir: tranfile, acctdata
        Path refDir = Path.of(args[1]);   // ASCII: xref, customer, card
        Path outputDir = Path.of(args[2]);
        Files.createDirectories(outputDir);

        System.out.println("START OF EXECUTION OF PROGRAM CBEXPORT (Java)");

        String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + ".00";
        int seq = 0;
        int custN=0, acctN=0, xrefN=0, tranN=0, cardN=0, total=0;
        try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(outputDir.resolve("export.bin")))) {
            // Customers
            for (CustomerRecord c : readLines(refDir.resolve("custdata.txt"), CustomerRecord::parse)) {
                byte[] rec = buildHeader('C', ts, ++seq, "0001", "NORTH");
                byte[] data = buildCustomerData(c);
                out.write(rec);
                out.write(data);
                custN++; total++;
            }
            // Accounts
            for (AccountRecord a : readLines(inputDir.resolve("acctdata.txt"), AccountRecord::parse)) {
                byte[] rec = buildHeader('A', ts, ++seq, "0001", "NORTH");
                byte[] data = buildAccountData(a);
                out.write(rec);
                out.write(data);
                acctN++; total++;
            }
            // XREF
            for (XrefRecord x : readLines(refDir.resolve("cardxref.txt"), XrefRecord::parse)) {
                byte[] rec = buildHeader('X', ts, ++seq, "0001", "NORTH");
                byte[] data = buildXrefData(x);
                out.write(rec);
                out.write(data);
                xrefN++; total++;
            }
            // Transactions
            for (TransRecord t : readLines(inputDir.resolve("tranfile.txt"), TransRecord::parseFixed)) {
                byte[] rec = buildHeader('T', ts, ++seq, "0001", "NORTH");
                byte[] data = buildTransactionData(t);
                out.write(rec);
                out.write(data);
                tranN++; total++;
            }
            // Cards
            for (CardRecord c : readLines(refDir.resolve("carddata.txt"), CardRecord::parse)) {
                byte[] rec = buildHeader('D', ts, ++seq, "0001", "NORTH");
                byte[] data = buildCardData(c);
                out.write(rec);
                out.write(data);
                cardN++; total++;
            }
        }
        System.out.printf("CBEXPORT: Customers Exported: %d%n", custN);
        System.out.printf("CBEXPORT: Accounts Exported: %d%n", acctN);
        System.out.printf("CBEXPORT: XRefs Exported: %d%n", xrefN);
        System.out.printf("CBEXPORT: Transactions Exported: %d%n", tranN);
        System.out.printf("CBEXPORT: Cards Exported: %d%n", cardN);
        System.out.printf("CBEXPORT: Total Records Exported: %d%n", total);
        System.out.println("END OF EXECUTION OF PROGRAM CBEXPORT (Java)");
    }

    private static byte[] buildHeader(char recType, String timestamp, int seq, String branch, String region) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(40);
        writeAscii(bos, String.valueOf(recType), 1);
        writeAscii(bos, pad(timestamp, 26), 26);
        bos.write(BinaryUtil.packSignedInt(seq, 9)); // 9(9) COMP -> 4 bytes
        writeAscii(bos, pad(branch, 4), 4);
        writeAscii(bos, pad(region, 5), 5);
        return bos.toByteArray();
    }

    private static byte[] buildCustomerData(CustomerRecord c) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(460);
        bos.write(BinaryUtil.packSignedInt(c.custId, 9));
        writeAscii(bos, pad(c.firstName, 25), 25);
        writeAscii(bos, pad(c.middleName, 25), 25);
        writeAscii(bos, pad(c.lastName, 25), 25);
        writeAscii(bos, pad(c.addr1, 50), 50);
        writeAscii(bos, pad(c.addr2, 50), 50);
        writeAscii(bos, pad(c.addr3, 50), 50);
        writeAscii(bos, pad(c.stateCd, 2), 2);
        writeAscii(bos, pad(c.countryCd, 3), 3);
        writeAscii(bos, pad(c.zip, 10), 10);
        writeAscii(bos, pad(c.phone1, 15), 15);
        writeAscii(bos, pad(c.phone2, 15), 15);
        writeAscii(bos, pad(c.ssn, 9), 9);
        writeAscii(bos, pad(c.govtId, 20), 20);
        writeAscii(bos, pad(c.dob, 10), 10);
        writeAscii(bos, pad(c.eftAccountId, 10), 10);
        writeAscii(bos, pad(c.primaryHolderInd, 1), 1);
        // FICO is COMP-3 in copybook (PIC 9(03) COMP-3)
        bos.write(PackedDecimal.pack(new BigDecimal(c.ficoScore.isEmpty() ? "0" : c.ficoScore), 3, 0));
        // filler to 460
        padTo(bos, 460);
        return bos.toByteArray();
    }

    private static byte[] buildAccountData(AccountRecord a) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(460);
        writeAscii(bos, zeroPad(a.acctId, 11), 11);
        writeAscii(bos, pad(a.activeStatus, 1), 1);
        bos.write(PackedDecimal.pack(a.currBal, 12, 2)); // S9(10)V99 -> 12 digits
        writeAscii(bos, ZonedDecimal.format(a.creditLimit, 12, 2), 12);
        bos.write(PackedDecimal.pack(a.cashCreditLimit, 12, 2));
        writeAscii(bos, pad(a.openDate, 10), 10);
        writeAscii(bos, pad(a.expirationDate, 10), 10);
        writeAscii(bos, pad(a.reissueDate, 10), 10);
        writeAscii(bos, ZonedDecimal.format(a.currCycleCredit, 12, 2), 12);
        // curr cycle debit COMP in copybook -> pack to binary by digits rule (12 digits)
        bos.write(BinaryUtil.packSignedInt(a.currCycleDebit.movePointRight(2).longValue(), 12));
        writeAscii(bos, pad(a.addrZip, 10), 10);
        writeAscii(bos, pad(a.groupId, 10), 10);
        padTo(bos, 460);
        return bos.toByteArray();
    }

    private static byte[] buildXrefData(XrefRecord x) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(460);
        writeAscii(bos, pad(x.cardNum, 16), 16);
        writeAscii(bos, zeroPad(x.custId, 9), 9);
        bos.write(BinaryUtil.packSignedInt(x.acctId, 11));
        padTo(bos, 460);
        return bos.toByteArray();
    }

    private static byte[] buildTransactionData(TransRecord t) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(460);
        writeAscii(bos, pad(t.id, 16), 16);
        writeAscii(bos, pad(t.typeCd, 2), 2);
        writeAscii(bos, String.format("%04d", t.catCd), 4);
        writeAscii(bos, pad(t.source, 10), 10);
        writeAscii(bos, pad(t.desc, 100), 100);
        bos.write(PackedDecimal.pack(t.amt, 11, 2)); // S9(9)V99 -> 11 digits
        bos.write(BinaryUtil.packSignedInt(t.merchantId, 9));
        writeAscii(bos, pad(t.merchantName, 50), 50);
        writeAscii(bos, pad(t.merchantCity, 50), 50);
        writeAscii(bos, pad(t.merchantZip, 10), 10);
        writeAscii(bos, pad(t.cardNum, 16), 16);
        writeAscii(bos, pad(t.origTs, 26), 26);
        writeAscii(bos, pad(t.procTs, 26), 26);
        padTo(bos, 460);
        return bos.toByteArray();
    }

    private static byte[] buildCardData(CardRecord c) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream(460);
        writeAscii(bos, pad(c.cardNum, 16), 16);
        bos.write(BinaryUtil.packSignedInt(c.acctId, 11));
        bos.write(BinaryUtil.packSignedInt(c.cvv, 3));
        writeAscii(bos, pad(c.embossedName, 50), 50);
        writeAscii(bos, pad(c.expirationDate, 10), 10);
        writeAscii(bos, pad(c.activeStatus, 1), 1);
        padTo(bos, 460);
        return bos.toByteArray();
    }

    private static void writeAscii(OutputStream os, String s, int len) throws IOException {
        if (s.length() > len) s = s.substring(0, len);
        if (s.length() < len) s = s + " ".repeat(len - s.length());
        os.write(s.getBytes());
    }
    private static void padTo(OutputStream os, int len) throws IOException {
        if (os instanceof ByteArrayOutputStream baos) {
            int cur = baos.size();
            if (cur < len) baos.write(new byte[len - cur]);
        }
    }
    private static String pad(String s, int len) { if (s == null) s = ""; return s.length() >= len ? s.substring(0, len) : s + " ".repeat(len - s.length()); }
    private static String zeroPad(long v, int len) { String s = Long.toString(v); return s.length() >= len ? s.substring(0, len) : "0".repeat(len - s.length()) + s; }
    private static String zeroPad(int v, int len) { String s = Integer.toString(v); return s.length() >= len ? s.substring(0, len) : "0".repeat(len - s.length()) + s; }

    private interface Parser<T> { T parse(String s); }
    private static <T> List<T> readLines(Path path, Parser<T> parser) throws IOException {
        List<T> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path.toFile()))) {
            String line; while ((line = br.readLine()) != null) out.add(parser.parse(line));
        }
        return out;
    }
}
