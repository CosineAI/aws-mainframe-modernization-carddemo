package com.carddemo.batch;

import com.carddemo.model.*;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public class TransactionReportJob {

    private static final int PAGE_SIZE = 20;

    public static void main(String[] args) throws Exception {
        // Args: <inputDir> <outputDir>
        Path inputDir = args.length > 0 ? Path.of(args[0]) : Path.of("java/out"); // reads tranfile from previous step
        Path refDir = args.length > 1 ? Path.of(args[1]) : Path.of("app/data/ASCII"); // xref, trantype, trancatg
        Path outputDir = args.length > 2 ? Path.of(args[2]) : Path.of("java/out");
        Files.createDirectories(outputDir);

        List<String> tranLines = readLines(inputDir.resolve("tranfile.txt"));
        List<TransRecord> trans = tranLines.stream().map(TransRecord::parseFixed).toList();

        Map<String, XrefRecord> xrefs = readLines(refDir.resolve("cardxref.txt")).stream()
                .map(XrefRecord::parse).collect(Collectors.toMap(x -> x.cardNum, x -> x));
        Map<String, String> typeMap = readLines(refDir.resolve("trantype.txt")).stream()
                .map(TranTypeRecord::parse).collect(Collectors.toMap(t -> t.typeCd, t -> t.desc));
        Map<String, String> catMap = readLines(refDir.resolve("trancatg.txt")).stream()
                .map(TranCatgRecord::parse).collect(Collectors.toMap(c -> TranCatgRecord.key(c.typeCd, c.catCd), c -> c.desc));

        DateRange range = readDateRange(refDir.resolve("dateparm.txt"), trans);

        List<TransRecord> filtered = trans.stream()
                .filter(t -> {
                    String d = safeSub(t.procTs, 0, 10);
                    return !d.isEmpty() && (d.compareTo(range.start) >= 0) && (d.compareTo(range.end) <= 0);
                })
                .toList();

        Path reportPath = outputDir.resolve("transaction_report.txt");
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(reportPath.toFile()))) {
            int lineCounter = 0;
            boolean firstTime = true;
            String currCard = "";
            BigDecimal pageTotal = BigDecimal.ZERO;
            BigDecimal acctTotal = BigDecimal.ZERO;
            BigDecimal grandTotal = BigDecimal.ZERO;

            // Headers
            writeHeaders(bw, range);

            for (TransRecord t : filtered) {
                if (!Objects.equals(currCard, t.cardNum)) {
                    if (!firstTime) {
                        // Account totals then separator line
                        writeAccountTotals(bw, acctTotal);
                        lineCounter += 2; // totals + header-2 line
                    }
                    firstTime = false;
                    currCard = t.cardNum;
                    acctTotal = BigDecimal.ZERO;
                }

                // Page break check
                if (lineCounter > 0 && (lineCounter % PAGE_SIZE) == 0) {
                    writePageTotals(bw, pageTotal);
                    lineCounter += 2;
                    writeHeaders(bw, range); // new page header
                }

                String typeDesc = typeMap.getOrDefault(t.typeCd, "");
                String catDesc = catMap.getOrDefault(TranCatgRecord.key(t.typeCd, t.catCd), "");
                XrefRecord xr = xrefs.get(t.cardNum);
                long acctId = xr != null ? xr.acctId : 0L;

                // Detail line (length 133) using CVTRA07Y layout
                String detail = buildDetailLine(t, acctId, typeDesc, catDesc);
                bw.write(detail);
                bw.newLine();
                lineCounter++;

                pageTotal = pageTotal.add(t.amt);
                acctTotal = acctTotal.add(t.amt);
                grandTotal = grandTotal.add(t.amt);
            }

            // Flush remaining totals
            if (!firstTime) {
                writeAccountTotals(bw, acctTotal);
                lineCounter += 2;
            }
            if (lineCounter % PAGE_SIZE != 0) {
                writePageTotals(bw, pageTotal);
                lineCounter += 2;
            }
            writeGrandTotals(bw, grandTotal);
        }

        // Optional baseline comparison for regression control (isolated to report file)
        int rc = 0;
        try {
            Path baselineDir = outputDir.resolve("baseline_report");
            String createBase = System.getenv().getOrDefault("CREATE_BASELINE", "false");
            if ("true".equalsIgnoreCase(createBase) && !Files.exists(baselineDir)) {
                Files.createDirectories(baselineDir);
                Files.copy(reportPath, baselineDir.resolve(reportPath.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            String cmp = System.getenv().getOrDefault("COMPARE_WITH_BASELINE", "false");
            if ("true".equalsIgnoreCase(cmp) && Files.exists(baselineDir)) {
                java.util.List<String> diffs = com.carddemo.validation.OutputComparator.compareDirs(baselineDir, outputDir);
                Files.writeString(outputDir.resolve("report_baseline_compare_report.txt"), String.join(System.lineSeparator(), diffs));
                if (!diffs.isEmpty()) rc = 8;
            }
        } catch (Exception ignore) { }
        if (rc != 0) System.exit(rc);
    }

    private static void writeHeaders(BufferedWriter bw, DateRange r) throws IOException {
        // REPORT-NAME-HEADER
        String head = pad("DALYREPT", 38)
                + pad("Daily Transaction Report", 41)
                + pad("Date Range: ", 12)
                + pad(r.start, 10)
                + pad(" to ", 4)
                + pad(r.end, 10);
        bw.write(head);
        bw.newLine();
        // blank line
        bw.write(pad("", 133));
        bw.newLine();
        // TRANSACTION-HEADER-1
        String h1 = pad("Transaction ID", 17)
                + pad("Account ID", 12)
                + pad("Transaction Type", 19)
                + pad("Tran Category", 35)
                + pad("Tran Source", 14)
                + pad("", 1)
                + pad("        Amount", 16);
        bw.write(h1);
        bw.newLine();
        // TRANSACTION-HEADER-2 (all '-') length 133
        bw.write("-".repeat(133));
        bw.newLine();
    }

    private static void writePageTotals(BufferedWriter bw, BigDecimal pageTotal) throws IOException {
        // REPORT-PAGE-TOTALS: 'Page Total'(11) + dots(86) + amount(??)
        String left = pad("Page Total", 11) + repeat('.', 86);
        String amt = formatSigned(pageTotal, 13); // +ZZZ,ZZZ,ZZZ.ZZ width ~ 15 incl sign and commas; adjust to 13 fits at end
        String line = padToLength(left + amt, 133);
        bw.write(line);
        bw.newLine();
        // Separator line
        bw.write("-".repeat(133));
        bw.newLine();
    }

    private static void writeAccountTotals(BufferedWriter bw, BigDecimal acctTotal) throws IOException {
        String left = pad("Account Total", 13) + repeat('.', 84);
        String amt = formatSigned(acctTotal, 13);
        String line = padToLength(left + amt, 133);
        bw.write(line);
        bw.newLine();
        // Separator line
        bw.write("-".repeat(133));
        bw.newLine();
    }

    private static void writeGrandTotals(BufferedWriter bw, BigDecimal grandTotal) throws IOException {
        String left = pad("Grand Total", 11) + repeat('.', 86);
        String amt = formatSigned(grandTotal, 13);
        String line = padToLength(left + amt, 133);
        bw.write(line);
        bw.newLine();
    }

    private static String buildDetailLine(TransRecord t, long acctId, String typeDesc, String catDesc) {
        StringBuilder sb = new StringBuilder(133);
        sb.append(pad(t.id, 16));
        sb.append(" ");
        sb.append(pad(String.format("%011d", acctId), 11));
        sb.append(" ");
        sb.append(pad(t.typeCd, 2));
        sb.append("-");
        sb.append(pad(typeDesc, 15));
        sb.append(" ");
        sb.append(String.format("%04d", t.catCd));
        sb.append("-");
        sb.append(pad(catDesc, 29));
        sb.append(" ");
        sb.append(pad(t.source, 10));
        sb.append(" ".repeat(4));
        sb.append(formatSigned(t.amt, 13));
        return padToLength(sb.toString(), 133);
    }

    private static DateRange readDateRange(Path dateParmPath, List<TransRecord> trans) throws IOException {
        if (Files.exists(dateParmPath)) {
            List<String> lines = readLines(dateParmPath);
            if (!lines.isEmpty()) {
                String s = lines.get(0);
                String start = safeSub(s, 0, 10);
                String end = safeSub(s, 11, 21);
                if (!start.isEmpty() && !end.isEmpty()) return new DateRange(start, end);
            }
        }
        // Derive from transactions
        String min = "9999-99-99";
        String max = "0000-00-00";
        for (TransRecord t : trans) {
            String d = safeSub(t.procTs, 0, 10);
            if (d.isEmpty()) continue;
            if (d.compareTo(min) < 0) min = d;
            if (d.compareTo(max) > 0) max = d;
        }
        if (min.equals("9999-99-99")) {
            String today = LocalDate.now().format(DateTimeFormatter.ISO_DATE);
            return new DateRange(today, today);
        }
        return new DateRange(min, max);
    }

    private static List<String> readLines(Path path) throws IOException {
        List<String> out = new ArrayList<>();
        if (!Files.exists(path)) return out;
        try (BufferedReader br = new BufferedReader(new FileReader(path.toFile()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.isEmpty()) out.add(line);
            }
        }
        return out;
    }

    private static String pad(String s, int len) {
        if (s == null) s = "";
        if (s.length() >= len) return s.substring(0, len);
        return s + " ".repeat(len - s.length());
    }

    private static String padToLength(String s, int len) {
        if (s.length() >= len) return s.substring(0, len);
        return s + " ".repeat(len - s.length());
    }

    private static String repeat(char c, int count) { return String.valueOf(c).repeat(count); }

    private static String formatSigned(BigDecimal v, int width) {
        // approximate COBOL PIC +ZZZ,ZZZ,ZZZ.ZZ or -ZZZ,ZZZ,ZZZ.ZZ
        boolean neg = v.signum() < 0;
        BigDecimal a = v.abs();
        String s = String.format("%,.2f", a);
        if (neg) s = "-" + s; else s = "+" + s;
        if (s.length() < width) return " ".repeat(width - s.length()) + s;
        return s;
    }

    private static String safeSub(String s, int start, int end) {
        if (s == null || s.length() < end) return "";
        return s.substring(start, end);
    }

    private record DateRange(String start, String end) {}
}
