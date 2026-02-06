package com.carddemo.validation;

import com.carddemo.model.*;
import com.carddemo.util.ZonedDecimal;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class PostingValidator {

    public static boolean validate(Path inputDir, Path outputDir, Path reportPath) throws IOException {
        List<AccountRecord> origAccounts = readLines(inputDir.resolve("acctdata.txt"), AccountRecord::parse);
        Map<Long, AccountRecord> origAcctMap = origAccounts.stream().collect(Collectors.toMap(a -> a.acctId, a -> a));

        List<AccountRecord> newAccounts = readLines(outputDir.resolve("acctdata.txt"), AccountRecord::parse);
        Map<Long, AccountRecord> newAcctMap = newAccounts.stream().collect(Collectors.toMap(a -> a.acctId, a -> a));

        List<XrefRecord> xrefs = readLines(inputDir.resolve("cardxref.txt"), XrefRecord::parse);
        Map<String, XrefRecord> xrefMap = xrefs.stream().collect(Collectors.toMap(x -> x.cardNum, x -> x));

        List<TranCatBalRecord> origTcats = readLines(inputDir.resolve("tcatbal.txt"), TranCatBalRecord::parse);
        Map<String, TranCatBalRecord> origTcatMap = origTcats.stream().collect(Collectors.toMap(t -> TranCatBalRecord.key(t.acctId, t.typeCd, t.catCd), t -> t));

        List<TranCatBalRecord> newTcats = readLines(outputDir.resolve("tcatbal.txt"), TranCatBalRecord::parse);
        Map<String, TranCatBalRecord> newTcatMap = newTcats.stream().collect(Collectors.toMap(t -> TranCatBalRecord.key(t.acctId, t.typeCd, t.catCd), t -> t));

        List<TransRecord> posted = readLines(outputDir.resolve("tranfile.txt"), PostingValidator::parseTransRecordFixed);

        boolean ok = true;
        List<String> issues = new ArrayList<>();

        // Build per-account sums
        Map<Long, BigDecimal> sumByAcct = new HashMap<>();
        Map<Long, BigDecimal> sumCredit = new HashMap<>();
        Map<Long, BigDecimal> sumDebit = new HashMap<>();
        Map<String, BigDecimal> sumByTcat = new HashMap<>();

        for (TransRecord tr : posted) {
            XrefRecord xr = xrefMap.get(tr.cardNum);
            if (xr == null) {
                issues.add("Posted transaction with unknown card num: " + tr.cardNum);
                ok = false;
                continue;
            }
            long acctId = xr.acctId;
            sumByAcct.merge(acctId, tr.amt, BigDecimal::add);
            if (tr.amt.signum() >= 0) sumCredit.merge(acctId, tr.amt, BigDecimal::add);
            else sumDebit.merge(acctId, tr.amt, BigDecimal::add);

            String tkey = TranCatBalRecord.key(acctId, tr.typeCd, tr.catCd);
            sumByTcat.merge(tkey, tr.amt, BigDecimal::add);
        }

        // Account invariants
        for (Map.Entry<Long, AccountRecord> e : newAcctMap.entrySet()) {
            long acctId = e.getKey();
            AccountRecord newA = e.getValue();
            AccountRecord origA = origAcctMap.get(acctId);
            if (origA == null) {
                issues.add("New account not in original: " + acctId);
                ok = false;
                continue;
            }
            BigDecimal sum = sumByAcct.getOrDefault(acctId, BigDecimal.ZERO);
            BigDecimal expectedBal = origA.currBal.add(sum);
            if (newA.currBal.compareTo(expectedBal) != 0) {
                issues.add("Account " + acctId + " currBal mismatch. Expected " + expectedBal + " got " + newA.currBal);
                ok = false;
            }
            BigDecimal sumC = sumCredit.getOrDefault(acctId, BigDecimal.ZERO);
            BigDecimal expectedC = origA.currCycleCredit.add(sumC);
            if (newA.currCycleCredit.compareTo(expectedC) != 0) {
                issues.add("Account " + acctId + " cycleCredit mismatch. Expected " + expectedC + " got " + newA.currCycleCredit);
                ok = false;
            }
            BigDecimal sumD = sumDebit.getOrDefault(acctId, BigDecimal.ZERO);
            BigDecimal expectedD = origA.currCycleDebit.add(sumD);
            if (newA.currCycleDebit.compareTo(expectedD) != 0) {
                issues.add("Account " + acctId + " cycleDebit mismatch. Expected " + expectedD + " got " + newA.currCycleDebit);
                ok = false;
            }
        }

        // TCAT invariants
        for (Map.Entry<String, BigDecimal> e : sumByTcat.entrySet()) {
            String key = e.getKey();
            BigDecimal sum = e.getValue();
            BigDecimal orig = Optional.ofNullable(origTcatMap.get(key)).map(t -> t.bal).orElse(BigDecimal.ZERO);
            BigDecimal expected = orig.add(sum);
            BigDecimal got = Optional.ofNullable(newTcatMap.get(key)).map(t -> t.bal).orElse(BigDecimal.ZERO);
            if (expected.compareTo(got) != 0) {
                issues.add("TCATBAL " + key + " mismatch. Expected " + expected + " got " + got);
                ok = false;
            }
        }

        // Write report
        Files.createDirectories(reportPath.getParent());
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(reportPath.toFile()))) {
            if (ok) {
                bw.write("Posting validation OK");
                bw.newLine();
                bw.write("Accounts validated: " + newAcctMap.size());
                bw.newLine();
                bw.write("Tcat keys validated: " + sumByTcat.size());
                bw.newLine();
            } else {
                bw.write("Posting validation FAILED");
                bw.newLine();
                for (String s : issues) {
                    bw.write("- " + s);
                    bw.newLine();
                }
            }
        }
        return ok;
    }

    private static <T> List<T> readLines(Path path, Parser<T> parser) throws IOException {
        List<T> out = new ArrayList<>();
        if (!Files.exists(path)) return out;
        try (BufferedReader br = new BufferedReader(new FileReader(path.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isEmpty()) continue;
                out.add(parser.parse(line));
            }
        }
        return out;
    }

    private static TransRecord parseTransRecordFixed(String line) {
        // Parse fields using the same fixed-length layout as TransRecord
        TransRecord r = new TransRecord();
        int p = 0;
        r.id = line.substring(p, p += 16);
        r.typeCd = line.substring(p, p += 2);
        r.catCd = Integer.parseInt(line.substring(p, p += 4));
        r.source = line.substring(p, p += 10).trim();
        r.desc = line.substring(p, p += 100).trim();
        r.amt = ZonedDecimal.parse(line.substring(p, p += 11), 2);
        r.merchantId = Long.parseLong(line.substring(p, p += 9));
        r.merchantName = line.substring(p, p += 50).trim();
        r.merchantCity = line.substring(p, p += 50).trim();
        r.merchantZip = line.substring(p, p += 10).trim();
        r.cardNum = line.substring(p, p += 16);
        r.origTs = line.substring(p, p += 26);
        r.procTs = line.substring(p, p += 26);
        return r;
    }

    @FunctionalInterface
    private interface Parser<T> { T parse(String s); }
}
