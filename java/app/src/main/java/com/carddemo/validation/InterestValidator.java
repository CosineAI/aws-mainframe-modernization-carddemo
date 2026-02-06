package com.carddemo.validation;

import com.carddemo.model.AccountRecord;
import com.carddemo.model.TransRecord;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class InterestValidator {

    public static boolean validate(Path beforeDir, Path afterDir, Path reportPath) {
        StringBuilder rep = new StringBuilder();
        boolean ok = true;
        try {
            Path beforePath = afterDir.resolve("acctdata_before_interest.txt");
if (!Files.exists(beforePath)) beforePath = beforeDir.resolve("acctdata.txt");
Map<Long, AccountRecord> before = readAccounts(beforePath);
            Map<Long, AccountRecord> after = readAccounts(afterDir.resolve("acctdata.txt"));
            Map<Long, BigDecimal> interestByAcct = readInterest(afterDir.resolve("tranfile_interest.txt"));

            for (Map.Entry<Long, AccountRecord> e : after.entrySet()) {
                long acct = e.getKey();
                AccountRecord aAfter = e.getValue();
                AccountRecord aBefore = before.get(acct);
                if (aBefore == null) continue; // new account? ignore

                BigDecimal delta = aAfter.currBal.subtract(aBefore.currBal);
                BigDecimal iAmt = interestByAcct.getOrDefault(acct, BigDecimal.ZERO);
                if (delta.compareTo(iAmt) != 0) {
                    rep.append("ACCT ").append(acct).append(" balance delta ").append(delta)
                            .append(" != interest posted ").append(iAmt).append('\n');
                    ok = false;
                }
                if (aAfter.currCycleCredit.signum() != 0 || aAfter.currCycleDebit.signum() != 0) {
                    rep.append("ACCT ").append(acct).append(" cycle credit/debit not zero after interest\n");
                    ok = false;
                }
            }
        } catch (Exception ex) {
            rep.append("Validator exception: ").append(ex.getMessage()).append('\n');
            ok = false;
        }
        try { Files.writeString(reportPath, rep.toString()); } catch (IOException ignore) {}
        return ok;
    }

    private static Map<Long, AccountRecord> readAccounts(Path p) throws IOException {
        Map<Long, AccountRecord> map = new HashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(p.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isEmpty()) continue;
                AccountRecord a = AccountRecord.parse(line);
                map.put(a.acctId, a);
            }
        }
        return map;
    }

    private static Map<Long, BigDecimal> readInterest(Path p) throws IOException {
        Map<Long, BigDecimal> map = new HashMap<>();
        if (!Files.exists(p)) return map;
        try (BufferedReader br = new BufferedReader(new FileReader(p.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isEmpty()) continue;
                TransRecord t = TransRecord.parseFixed(line);
                // We need account id; interest file encodes card number only; we cannot resolve without xref
                // Therefore, infer acctId from description which is 'Int. for a/c ' + acctId
                long acctId = parseAcctFromDesc(t.desc);
                if (acctId > 0) {
                    map.merge(acctId, t.amt, BigDecimal::add);
                }
            }
        }
        return map;
    }

    private static long parseAcctFromDesc(String desc) {
        if (desc == null) return -1;
        String prefix = "Int. for a/c ";
        int i = desc.indexOf(prefix);
        if (i >= 0) {
            String rest = desc.substring(i + prefix.length()).trim();
            try {
                return Long.parseLong(rest);
            } catch (NumberFormatException ignore) {}
        }
        try {
            return Long.parseLong(desc.trim());
        } catch (NumberFormatException ignore) {}
        return -1;
    }
}
