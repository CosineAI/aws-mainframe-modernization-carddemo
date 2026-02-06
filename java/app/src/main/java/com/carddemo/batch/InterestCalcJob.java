package com.carddemo.batch;

import com.carddemo.model.*;
import com.carddemo.validation.InterestValidator;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class InterestCalcJob {

    public static void main(String[] args) throws Exception {
        // Args: <inputDir> <refDir> <outputDir>
        Path inputDir = args.length > 0 ? Path.of(args[0]) : Path.of("java/out");
        Path refDir = args.length > 1 ? Path.of(args[1]) : Path.of("app/data/ASCII");
        Path outputDir = args.length > 2 ? Path.of(args[2]) : inputDir;
        Files.createDirectories(outputDir);

        System.out.println("START OF EXECUTION OF PROGRAM CBACT04C (Java)");

        // Load data
        List<TranCatBalRecord> tcatList = readLines(inputDir.resolve("tcatbal.txt"), TranCatBalRecord::parse);
        // Sort by account then by type/cat
        tcatList = tcatList.stream().sorted(Comparator
                .comparingLong((TranCatBalRecord t) -> t.acctId)
                .thenComparing(t -> t.typeCd)
                .thenComparingInt(t -> t.catCd)).toList();

        List<AccountRecord> accounts = readLines(inputDir.resolve("acctdata.txt"), AccountRecord::parse);
        Map<Long, AccountRecord> acctMap = accounts.stream().collect(Collectors.toMap(a -> a.acctId, a -> a));

        // Xref: acctId -> cardNum (first seen)
        Map<Long, String> acctToCard = readLines(refDir.resolve("cardxref.txt"), XrefRecord::parse).stream()
                .collect(Collectors.toMap(x -> x.acctId, x -> x.cardNum, (a, b) -> a));

        // Disc groups: (groupId|typeCd+catCd) -> rate
        Map<String, DiscGroupRecord> discMap = readLines(refDir.resolve("discgrp.txt"), DiscGroupRecord::parse).stream()
                .collect(Collectors.toMap(d -> DiscGroupRecord.key(d.acctGroupId, d.typeCd, d.catCd), d -> d));

        // Date param
        String parmDate = readParmDate(refDir.resolve("dateparm.txt"));

        // Process
        long lastAcct = Long.MIN_VALUE;
        BigDecimal acctTotalInt = BigDecimal.ZERO;
        List<String> interestTranLines = new ArrayList<>();
        long tranSuffix = 0;
        BigDecimal grandTotal = BigDecimal.ZERO;
        int recsProcessed = 0;
        int interestCount = 0;

        for (TranCatBalRecord tb : tcatList) {
            recsProcessed++;
            if (tb.acctId != lastAcct) {
                if (lastAcct != Long.MIN_VALUE) {
                    // Update previous account
                    AccountRecord arPrev = acctMap.get(lastAcct);
                    if (arPrev != null) {
                        arPrev.currBal = arPrev.currBal.add(acctTotalInt);
                        arPrev.currCycleCredit = BigDecimal.ZERO;
                        arPrev.currCycleDebit = BigDecimal.ZERO;
                    }
                }
                lastAcct = tb.acctId;
                acctTotalInt = BigDecimal.ZERO;
            }

            AccountRecord ar = acctMap.get(tb.acctId);
            if (ar == null) continue; // should not happen

            BigDecimal rate = getRate(discMap, ar.groupId, tb.typeCd, tb.catCd);
            if (rate.signum() == 0) continue;

            BigDecimal monthlyInt = tb.bal.multiply(rate).divide(BigDecimal.valueOf(1200), 2, RoundingMode.HALF_UP);
            if (monthlyInt.signum() != 0) {
                acctTotalInt = acctTotalInt.add(monthlyInt);
                grandTotal = grandTotal.add(monthlyInt);

                TransRecord tr = new TransRecord();
                tr.id = parmDate + String.format("%06d", ++tranSuffix);
                tr.typeCd = "01";
                tr.catCd = 5;
                tr.source = "System";
                tr.desc = "Int. for a/c " + ar.acctId;
                tr.amt = monthlyInt;
                tr.merchantId = 0;
                tr.merchantName = "";
                tr.merchantCity = "";
                tr.merchantZip = "";
                tr.cardNum = acctToCard.getOrDefault(ar.acctId, "");
                String ts = getDb2TimestampNow();
                tr.origTs = ts;
                tr.procTs = ts;
                interestTranLines.add(tr.toFixed());
                interestCount++;
            }
        }

        // Final account update
        if (lastAcct != Long.MIN_VALUE) {
            AccountRecord arPrev = acctMap.get(lastAcct);
            if (arPrev != null) {
                arPrev.currBal = arPrev.currBal.add(acctTotalInt);
                arPrev.currCycleCredit = BigDecimal.ZERO;
                arPrev.currCycleDebit = BigDecimal.ZERO;
            }
        }

        // Write outputs
        // Snapshot 'before' accounts for validation
        try { java.nio.file.Files.copy(inputDir.resolve("acctdata.txt"), outputDir.resolve("acctdata_before_interest.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING); } catch (IOException ignore) {}
        writeLines(outputDir.resolve("tranfile_interest.txt"), interestTranLines);
        writeLines(outputDir.resolve("acctdata.txt"), accounts.stream().map(AccountRecord::toFixed).toList());

        System.out.println("TCATBAL RECORDS PROCESSED : " + recsProcessed);
        System.out.println("INTEREST TRANSACTIONS    : " + interestCount);
        System.out.println("TOTAL INTEREST POSTED    : " + grandTotal);

        // Validation
        boolean ok = InterestValidator.validate(inputDir, outputDir, outputDir.resolve("interest_validation_report.txt"));
        int rc = ok ? 0 : 8;
        System.out.println(ok ? "INTEREST VALIDATION: OK" : "INTEREST VALIDATION: FAILED (see interest_validation_report.txt)");

        // Optional baseline compare for interest artifacts (isolated to interest files)
        try {
            Path baselineDir = outputDir.resolve("baseline_interest");
            String createBase = System.getenv().getOrDefault("CREATE_BASELINE", "false");
            if ("true".equalsIgnoreCase(createBase) && !Files.exists(baselineDir)) {
                Files.createDirectories(baselineDir);
                Files.copy(outputDir.resolve("tranfile_interest.txt"), baselineDir.resolve("tranfile_interest.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                Files.copy(outputDir.resolve("acctdata.txt"), baselineDir.resolve("acctdata.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            String cmp = System.getenv().getOrDefault("COMPARE_WITH_BASELINE", "false");
            if ("true".equalsIgnoreCase(cmp) && Files.exists(baselineDir)) {
                java.util.List<String> diffs = com.carddemo.validation.OutputComparator.compareDirs(baselineDir, outputDir);
                Files.writeString(outputDir.resolve("interest_baseline_compare_report.txt"), String.join(System.lineSeparator(), diffs));
                if (!diffs.isEmpty()) rc = Math.max(rc, 8);
            }
        } catch (Exception ignore) { }

        System.out.println("END OF EXECUTION OF PROGRAM CBACT04C (Java)");
        System.exit(rc);
    }

    private static String readParmDate(Path dateParmPath) throws IOException {
        String today = LocalDate.now().format(DateTimeFormatter.ISO_DATE);
        if (Files.exists(dateParmPath)) {
            List<String> lines = readRawLines(dateParmPath);
            if (!lines.isEmpty()) {
                String s = lines.get(0);
                String start = safeSub(s, 0, 10);
                if (!start.isEmpty()) return start;
            }
        }
        return today;
    }

    private static BigDecimal getRate(Map<String, DiscGroupRecord> discMap, String groupId, String typeCd, int catCd) {
        if (groupId == null) groupId = "";
        DiscGroupRecord d = discMap.get(DiscGroupRecord.key(groupId, typeCd, catCd));
        if (d == null) d = discMap.get(DiscGroupRecord.key("DEFAULT", typeCd, catCd));
        return d != null ? d.intRate : BigDecimal.ZERO;
    }

    private static String getDb2TimestampNow() {
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH.mm.ss");
        return now.format(fmt) + ".0000";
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

    private static List<String> readRawLines(Path path) throws IOException {
        List<String> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                out.add(line);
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

    @FunctionalInterface
    private interface Parser<T> { T parse(String s); }

    private static String safeSub(String s, int start, int end) { return (s == null || s.length() < end) ? "" : s.substring(start, end); }
}
