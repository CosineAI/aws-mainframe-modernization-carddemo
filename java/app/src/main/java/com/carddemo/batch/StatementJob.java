package com.carddemo.batch;

import com.carddemo.model.*;
import com.carddemo.util.ZonedDecimal;

import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class StatementJob {
    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Usage: StatementJob <inputDir(out)> <refDir(ASCII)> <outputDir>");
            System.exit(12);
        }
        Path inputDir = Path.of(args[0]); // outDir: tranfile, acctdata
        Path refDir = Path.of(args[1]);   // ASCII: xref, customer
        Path outputDir = Path.of(args[2]);
        Files.createDirectories(outputDir);

        System.out.println("START OF EXECUTION OF PROGRAM CBSTM03A (Java)");

        // Load data
        List<TransRecord> trans = readLines(inputDir.resolve("tranfile.txt"), TransRecord::parseFixed);
        Map<String, XrefRecord> xrefByCard = readLines(refDir.resolve("cardxref.txt"), XrefRecord::parse)
                .stream().collect(Collectors.toMap(x -> x.cardNum, x -> x));
        Map<Long, List<TransRecord>> transByAcct = new HashMap<>();
        for (TransRecord t : trans) {
            XrefRecord xr = xrefByCard.get(t.cardNum);
            if (xr != null) transByAcct.computeIfAbsent(xr.acctId, k -> new ArrayList<>()).add(t);
        }
        Map<Long, AccountRecord> accounts = readLines(inputDir.resolve("acctdata.txt"), AccountRecord::parse)
                .stream().collect(Collectors.toMap(a -> a.acctId, a -> a));
        Map<Integer, CustomerRecord> customers = readLines(refDir.resolve("custdata.txt"), CustomerRecord::parse)
                .stream().collect(Collectors.toMap(c -> c.custId, c -> c));
        Map<Long, Integer> custIdByAcct = readLines(refDir.resolve("cardxref.txt"), XrefRecord::parse)
                .stream().collect(Collectors.toMap(x -> x.acctId, x -> x.custId, (a, b) -> a));

        // Generate plain text statements (80 chars)
        List<String> textLines = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        String today = LocalDate.now().format(fmt);
        for (AccountRecord a : accounts.values().stream().sorted(Comparator.comparingLong(ac -> ac.acctId)).toList()) {
            Integer custId = custIdByAcct.get(a.acctId);
            CustomerRecord c = custId != null ? customers.get(custId) : null;
            String name = c != null ? (c.firstName + " " + c.lastName).trim() : "Unknown";
            String addr1 = c != null ? c.addr1 : "";
            String addr2 = c != null ? c.addr2 : "";
            String addr3 = c != null ? c.addr3 : "";
            String fico = c != null ? c.ficoScore : "";

            // Header
            textLines.add(repeat('*', 31) + "START OF STATEMENT" + repeat('*', 31));
            textLines.add(pad(name, 75) + pad("", 5));
            textLines.add(pad(addr1, 50) + pad("", 30));
            textLines.add(pad(addr2, 50) + pad("", 30));
            textLines.add(pad(addr3, 80));
            textLines.add(repeat('-', 80));
            textLines.add(pad("", 33) + "Basic Details" + pad("", 33));
            textLines.add("Account ID         :" + pad(Long.toString(a.acctId), 20) + pad("", 40));
            textLines.add("Current Balance    :" + fmtAmt(a.currBal) + pad("", 7) + pad("", 40));
            textLines.add("FICO Score         :" + pad(fico, 20) + pad("", 40));
            textLines.add(repeat('-', 80));
            textLines.add(pad("", 30) + "TRANSACTION SUMMARY " + pad("", 30));
            textLines.add(repeat('-', 80));
            textLines.add("Tran ID         Tran Details                                               "+"  Tran Amount");

            BigDecimal total = BigDecimal.ZERO;
            BigDecimal charges = BigDecimal.ZERO;
            BigDecimal payments = BigDecimal.ZERO;
            BigDecimal interest = BigDecimal.ZERO;
            for (TransRecord t : transByAcct.getOrDefault(a.acctId, Collections.emptyList())) {
                String det = t.desc != null && !t.desc.isEmpty() ? t.desc : t.source;
                if (det.length() > 49) det = det.substring(0, 49);
                textLines.add(pad(t.id, 16) + " " + pad(det, 49) + "$" + fmtAmtNum(t.amt));
                total = total.add(t.amt);
                if ("01".equals(t.typeCd) && t.catCd == 5) {
                    interest = interest.add(t.amt);
                } else if (t.amt.signum() >= 0) {
                    charges = charges.add(t.amt);
                } else {
                    payments = payments.add(t.amt);
                }
            }
            textLines.add("Total EXP:" + pad("", 56) + "$" + fmtAmtNum(total));

            // Cycle summary
            textLines.add(repeat('-', 80));
            textLines.add(pad("", 31) + "CYCLE SUMMARY" + pad("", 31));
            textLines.add(repeat('-', 80));
            textLines.add(pad("Purchases/Charges:", 25) + "$" + fmtAmtNum(charges));
            textLines.add(pad("Payments/Credits:", 25) + "$" + fmtAmtNum(payments));
            textLines.add(pad("Interest Charges:", 25) + "$" + fmtAmtNum(interest));
            textLines.add(repeat('-', 80));

            // Minimum payment and due date (simplified policy)
            BigDecimal newBalance = a.currBal;
            BigDecimal minPct = new BigDecimal("0.02");
            BigDecimal minPayment = newBalance.multiply(minPct).setScale(2, RoundingMode.HALF_UP);
            BigDecimal minFixed = new BigDecimal("25.00");
            if (minPayment.compareTo(minFixed) < 0) minPayment = minFixed;
            if (minPayment.compareTo(newBalance.max(BigDecimal.ZERO)) > 0) minPayment = newBalance.max(BigDecimal.ZERO);
            String dueDate = LocalDate.now().plusDays(25).format(fmt);

            textLines.add(pad("New Balance:", 25) + "$" + fmtAmtNum(newBalance));
            textLines.add(pad("Minimum Payment Due:", 25) + "$" + fmtAmtNum(minPayment));
            textLines.add(pad("Payment Due Date:", 25) + pad(dueDate, 10));

            textLines.add(repeat('*', 32) + "END OF STATEMENT" + repeat('*', 32));
            textLines.add(pad("", 80)); // spacer
        }
        writeLines(outputDir.resolve("statements.txt"), textLines);

        // Minimal HTML summary (one file)
        List<String> html = new ArrayList<>();
        html.add("<!DOCTYPE html>");
        html.add("<html lang=\"en\"><head><meta charset=\"utf-8\"><title>Statements</title></head><body>");
        html.add("<h2>Statements as of " + today + "</h2>");
        for (AccountRecord a : accounts.values().stream().sorted(Comparator.comparingLong(ac -> ac.acctId)).toList()) {
            Integer custId = custIdByAcct.get(a.acctId);
            CustomerRecord c = custId != null ? customers.get(custId) : null;
            String name = c != null ? (c.firstName + " " + c.lastName).trim() : "Unknown";
            List<TransRecord> list = transByAcct.getOrDefault(a.acctId, Collections.emptyList());
            BigDecimal charges = BigDecimal.ZERO, payments = BigDecimal.ZERO, interest = BigDecimal.ZERO, total = BigDecimal.ZERO;
            for (TransRecord t : list) {
                total = total.add(t.amt);
                if ("01".equals(t.typeCd) && t.catCd == 5) interest = interest.add(t.amt);
                else if (t.amt.signum() >= 0) charges = charges.add(t.amt);
                else payments = payments.add(t.amt);
            }
            BigDecimal newBalance = a.currBal;
            BigDecimal minPayment = newBalance.multiply(new BigDecimal("0.02")).setScale(2, RoundingMode.HALF_UP);
            if (minPayment.compareTo(new BigDecimal("25.00")) < 0) minPayment = new BigDecimal("25.00");
            if (minPayment.compareTo(newBalance.max(BigDecimal.ZERO)) > 0) minPayment = newBalance.max(BigDecimal.ZERO);
            String dueDate = LocalDate.now().plusDays(25).format(fmt);

            html.add("<div style=\"border:1px solid #ccc; margin:10px; padding:10px;\">");
            html.add("<h3>Account " + a.acctId + " - " + escape(name) + "</h3>");
            html.add("<p>Current Balance: " + a.currBal + "</p>");
            html.add("<p><b>Cycle Summary</b>: Purchases/Charges " + charges + ", Payments/Credits " + payments + ", Interest " + interest + "</p>");
            html.add("<p><b>Minimum Payment Due</b>: " + minPayment + " by " + dueDate + "</p>");
            html.add("<table style=\"width:100%\"><tr><th>Tran ID</th><th>Details</th><th style=\"text-align:right\">Amount</th></tr>");
            for (TransRecord t : list) {
                String det = t.desc != null && !t.desc.isEmpty() ? t.desc : t.source;
                html.add("<tr><td>" + escape(t.id) + "</td><td>" + escape(det) + "</td><td style=\"text-align:right\">" + t.amt + "</td></tr>");
            }
            html.add("</table></div>");
        }
        html.add("</body></html>");
        writeLines(outputDir.resolve("statements.html"), html);

        System.out.println("END OF EXECUTION OF PROGRAM CBSTM03A (Java)");
    }

    private static String escape(String s) { return s == null ? "" : s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"); }
    private static String pad(String s, int len) { if (s == null) s = ""; return s.length() >= len ? s.substring(0, len) : s + " ".repeat(len - s.length()); }
    private static String repeat(char c, int n) { return ("" + c).repeat(n); }
    private static String repeat(String s, int n) { return s.repeat(n); }
    private static String fmtAmt(BigDecimal v) { return String.format("%9.2f-", v); }
    private static String fmtAmtNum(BigDecimal v) { return String.format("%9.2f-", v); }

    private interface Parser<T> { T parse(String s); }
    private static <T> List<T> readLines(Path path, Parser<T> parser) throws IOException {
        List<T> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path.toFile()))) {
            String line; while ((line = br.readLine()) != null) out.add(parser.parse(line));
        }
        return out;
    }
    private static void writeLines(Path path, List<String> lines) throws IOException { Files.write(path, lines); }
}
