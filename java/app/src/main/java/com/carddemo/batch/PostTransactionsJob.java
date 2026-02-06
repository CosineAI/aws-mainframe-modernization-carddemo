package com.carddemo.batch;

import com.carddemo.model.*;
import com.carddemo.validation.PostingValidator;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class PostTransactionsJob {

    public static void main(String[] args) throws Exception {
        // Args: <inputDir> <outputDir>
        Path inputDir = args.length > 0 ? Path.of(args[0]) : Path.of("app/data/ASCII");
        Path outputDir = args.length > 1 ? Path.of(args[1]) : Path.of("java/out");
        Files.createDirectories(outputDir);

        System.out.println("START OF EXECUTION OF PROGRAM CBTRN02C (Java)");

        List<DalyTranRecord> daily = readLines(inputDir.resolve("dailytran.txt"), DalyTranRecord::parse);
        Map<String, XrefRecord> xref = readLines(inputDir.resolve("cardxref.txt"), XrefRecord::parse)
                .stream().collect(Collectors.toMap(x -> x.cardNum, x -> x));
        List<AccountRecord> accounts = readLines(inputDir.resolve("acctdata.txt"), AccountRecord::parse);
        Map<Long, AccountRecord> acctMap = accounts.stream().collect(Collectors.toMap(a -> a.acctId, a -> a));
        List<TranCatBalRecord> tcatList = readLines(inputDir.resolve("tcatbal.txt"), TranCatBalRecord::parse);
        Map<String, TranCatBalRecord> tcatMap = tcatList.stream().collect(Collectors.toMap(t -> TranCatBalRecord.key(t.acctId, t.typeCd, t.catCd), t -> t));

        int processed = 0;
        int rejected = 0;

        List<TransRecord> posted = new ArrayList<>();
        List<String> rejects = new ArrayList<>();

        for (DalyTranRecord dt : daily) {
            processed++;
            int failReason = 0;
            String failDesc = "";

            XrefRecord xr = xref.get(dt.cardNum);
            if (xr == null) { failReason = 100; failDesc = "INVALID CARD NUMBER FOUND"; }

            AccountRecord ar = null;
            if (failReason == 0) {
                ar = acctMap.get(xr.acctId);
                if (ar == null) { failReason = 101; failDesc = "ACCOUNT RECORD NOT FOUND"; }
            }

            if (failReason == 0 && ar != null) {
                BigDecimal tempBal = ar.currCycleCredit.subtract(ar.currCycleDebit).add(dt.amt);
                if (ar.creditLimit.compareTo(tempBal) < 0) { failReason = 102; failDesc = "OVERLIMIT TRANSACTION"; }
                String tranDate = dt.origTs.substring(0, 10);
                if (ar.expirationDate.compareTo(tranDate) < 0) { failReason = 103; failDesc = "TRANSACTION RECEIVED AFTER ACCT EXPIRATION"; }
            }

            if (failReason == 0) {
                // post transaction
                TransRecord tr = new TransRecord();
                tr.id = dt.id;
                tr.typeCd = dt.typeCd;
                tr.catCd = dt.catCd;
                tr.source = dt.source;
                tr.desc = dt.desc;
                tr.amt = dt.amt;
                tr.merchantId = dt.merchantId;
                tr.merchantName = dt.merchantName;
                tr.merchantCity = dt.merchantCity;
                tr.merchantZip = dt.merchantZip;
                tr.cardNum = dt.cardNum;
                tr.origTs = dt.origTs;
                tr.procTs = getDb2TimestampNow();

                // Update tcatbal
                String tkey = TranCatBalRecord.key(xr.acctId, dt.typeCd, dt.catCd);
                TranCatBalRecord tb = tcatMap.get(tkey);
                if (tb == null) {
                    tb = new TranCatBalRecord();
                    tb.acctId = xr.acctId;
                    tb.typeCd = dt.typeCd;
                    tb.catCd = dt.catCd;
                    tb.bal = BigDecimal.ZERO;
                    tcatMap.put(tkey, tb);
                }
                tb.bal = tb.bal.add(dt.amt);

                // Update account balances
                ar.currBal = ar.currBal.add(dt.amt);
                if (dt.amt.signum() >= 0) ar.currCycleCredit = ar.currCycleCredit.add(dt.amt);
                else ar.currCycleDebit = ar.currCycleDebit.add(dt.amt);

                posted.add(tr);
            } else {
                rejected++;
                // Build reject record: 350 + 80 trailer (reason code + description)
                String trailer = String.format("%04d%-76s", failReason, failDesc);
                String reject = toFixed(dt).substring(0, 350) + trailer;
                rejects.add(reject);
            }
        }

        // Write outputs
        writeLines(outputDir.resolve("tranfile.txt"), posted.stream().map(TransRecord::toFixed).toList());
        // Persist updated accounts and tcatbal
        writeLines(outputDir.resolve("acctdata.txt"), accounts.stream().map(AccountRecord::toFixed).toList());
        writeLines(outputDir.resolve("tcatbal.txt"), tcatMap.values().stream().sorted(Comparator
                .comparingLong((TranCatBalRecord t) -> t.acctId)
                .thenComparing(t -> t.typeCd)
                .thenComparingInt(t -> t.catCd)).map(TranCatBalRecord::toFixed).toList());
        writeLines(outputDir.resolve("dalyrejs.txt"), rejects);

        System.out.println("TRANSACTIONS PROCESSED : " + processed);
System.out.println("TRANSACTIONS REJECTED  : " + rejected);
// Validation against invariants
boolean validationOk = com.carddemo.validation.PostingValidator.validate(inputDir, outputDir, outputDir.resolve("validation_report.txt"));
int rc = 0;
if (!validationOk) rc = 8; else if (rejected > 0) rc = 4;
System.out.println("END OF EXECUTION OF PROGRAM CBTRN02C (Java)");
try {
    java.nio.file.Path baselineDir = outputDir.resolve("baseline");
    String createBase = System.getenv().getOrDefault("CREATE_BASELINE", "false");
    if ("true".equalsIgnoreCase(createBase) && !java.nio.file.Files.exists(baselineDir)) {
        com.carddemo.validation.OutputComparator.createBaseline(baselineDir, outputDir);
    }
    String cmp = System.getenv().getOrDefault("COMPARE_WITH_BASELINE", "false");
    if ("true".equalsIgnoreCase(cmp) && java.nio.file.Files.exists(baselineDir)) {
        java.util.List<String> diffs = com.carddemo.validation.OutputComparator.compareDirs(baselineDir, outputDir);
        java.nio.file.Files.writeString(outputDir.resolve("baseline_compare_report.txt"), String.join(System.lineSeparator(), diffs));
        if (!diffs.isEmpty()) rc = Math.max(rc, 8);
    }
} catch (Exception ignore) { }
System.exit(rc);

    }

    private static <T> List<T> readLines(Path path, Parser<T> parser) throws IOException {
        List<T> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isEmpty()) continue;
                out.add(parser.parse(line));
            }
        }
        return out;
    }

    private static void writeLines(Path path, List<String> lines) throws IOException {
        Files.createDirectories(path.getParent());
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(path.toFile()))) {
            for (String l : lines) {
                bw.write(l);
                bw.newLine();
            }
        }
    }

    private static String toFixed(DalyTranRecord r) {
        TransRecord t = new TransRecord();
        t.id = r.id; t.typeCd = r.typeCd; t.catCd = r.catCd; t.source = r.source; t.desc = r.desc;
        t.amt = r.amt; t.merchantId = r.merchantId; t.merchantName = r.merchantName; t.merchantCity = r.merchantCity;
        t.merchantZip = r.merchantZip; t.cardNum = r.cardNum; t.origTs = r.origTs; t.procTs = r.procTs;
        return t.toFixed();
    }

    private static String getDb2TimestampNow() {
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH.mm.ss");
        return now.format(fmt) + ".0000";
    }

    @FunctionalInterface
    private interface Parser<T> { T parse(String s); }
}
