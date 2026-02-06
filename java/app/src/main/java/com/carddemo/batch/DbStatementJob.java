package com.carddemo.batch;

import com.carddemo.db.Db;

import javax.sql.DataSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class DbStatementJob {
    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.out.println("Usage: DbStatementJob <outputDir>");
            System.exit(12);
        }
        Path outputDir = Path.of(args[0]);
        Files.createDirectories(outputDir);
        System.out.println("START OF EXECUTION OF PROGRAM CBSTM03A (Java/PG)");

        DataSource ds = Db.get();
        Map<Long, Acct> accounts = loadAccounts(ds);
        Map<Long, Cust> custByAcct = loadCustomersByAcct(ds);
        Map<Long, List<Tran>> transByAcct = loadTransByAcct(ds);

        // Generate text
        List<String> text = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        for (long acctId : new TreeSet<>(accounts.keySet())) {
            Acct a = accounts.get(acctId);
            Cust c = custByAcct.get(acctId);
            String name = c != null ? (c.firstName + " " + c.lastName).trim() : "Unknown";
            text.add("***************************************START OF STATEMENT***************************************");
            text.add(pad(name, 75) + pad("", 5));
            text.add(pad(c != null ? c.addr1 : "", 50) + pad("", 30));
            text.add(pad(c != null ? c.addr2 : "", 50) + pad("", 30));
            text.add(pad(c != null ? c.addr3 : "", 80));
            text.add("--------------------------------------------------------------------------------");
            text.add(pad("", 33) + "Basic Details" + pad("", 33));
            text.add("Account ID         :" + pad(Long.toString(a.acctId), 20) + pad("", 40));
            text.add("Current Balance    :" + fmtAmt(a.currBal) + pad("", 7) + pad("", 40));
            text.add("FICO Score         :" + pad(c != null ? c.fico : "", 20) + pad("", 40));
            text.add("--------------------------------------------------------------------------------");
            text.add(pad("", 30) + "TRANSACTION SUMMARY " + pad("", 30));
            text.add("--------------------------------------------------------------------------------");
            text.add("Tran ID         Tran Details                                               " + "  Tran Amount");
            BigDecimal charges = BigDecimal.ZERO, payments = BigDecimal.ZERO, interest = BigDecimal.ZERO, total = BigDecimal.ZERO;
            for (Tran t : transByAcct.getOrDefault(acctId, Collections.emptyList())) {
                String det = t.desc != null && !t.desc.isEmpty() ? t.desc : t.source;
                if (det.length() > 49) det = det.substring(0, 49);
                text.add(pad(t.id, 16) + " " + pad(det, 49) + "$" + fmtAmtNum(t.amt));
                total = total.add(t.amt);
                if ("01".equals(t.typeCd) && t.catCd == 5) interest = interest.add(t.amt);
                else if (t.amt.signum() >= 0) charges = charges.add(t.amt);
                else payments = payments.add(t.amt);
            }
            text.add("Total EXP:" + pad("", 56) + "$" + fmtAmtNum(total));
            text.add("--------------------------------------------------------------------------------");
            text.add(pad("", 31) + "CYCLE SUMMARY" + pad("", 31));
            text.add("--------------------------------------------------------------------------------");
            text.add(pad("Purchases/Charges:", 25) + "$" + fmtAmtNum(charges));
            text.add(pad("Payments/Credits:", 25) + "$" + fmtAmtNum(payments));
            text.add(pad("Interest Charges:", 25) + "$" + fmtAmtNum(interest));
            text.add("--------------------------------------------------------------------------------");
            BigDecimal newBalance = a.currBal;
            BigDecimal minPayment = newBalance.multiply(new BigDecimal("0.02")).setScale(2, RoundingMode.HALF_UP);
            if (minPayment.compareTo(new BigDecimal("25.00")) < 0) minPayment = new BigDecimal("25.00");
            if (minPayment.compareTo(newBalance.max(BigDecimal.ZERO)) > 0) minPayment = newBalance.max(BigDecimal.ZERO);
            String dueDate = LocalDate.now().plusDays(25).format(fmt);
            text.add(pad("New Balance:", 25) + "$" + fmtAmtNum(newBalance));
            text.add(pad("Minimum Payment Due:", 25) + "$" + fmtAmtNum(minPayment));
            text.add(pad("Payment Due Date:", 25) + pad(dueDate, 10));
            text.add("**************************************END OF STATEMENT**************************************");
            text.add(pad("", 80));
        }
        write(outputDir.resolve("statements.txt"), text);

        // HTML
        String today = LocalDate.now().format(fmt);
        List<String> html = new ArrayList<>();
        html.add("<!DOCTYPE html>");
        html.add("<html lang=\"en\"><head><meta charset=\"utf-8\"><title>Statements</title></head><body>");
        html.add("<h2>Statements as of " + today + "</h2>");
        for (long acctId : new TreeSet<>(accounts.keySet())) {
            Acct a = accounts.get(acctId);
            Cust c = custByAcct.get(acctId);
            String name = c != null ? (c.firstName + " " + c.lastName).trim() : "Unknown";
            List<Tran> list = transByAcct.getOrDefault(acctId, Collections.emptyList());
            BigDecimal charges = BigDecimal.ZERO, payments = BigDecimal.ZERO, interest = BigDecimal.ZERO, total = BigDecimal.ZERO;
            for (Tran t : list) {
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
            for (Tran t : list) {
                String det = t.desc != null && !t.desc.isEmpty() ? t.desc : t.source;
                html.add("<tr><td>" + escape(t.id) + "</td><td>" + escape(det) + "</td><td style=\"text-align:right\">" + t.amt + "</td></tr>");
            }
            html.add("</table></div>");
        }
        html.add("</body></html>");
        write(outputDir.resolve("statements.html"), html);

        System.out.println("END OF EXECUTION OF PROGRAM CBSTM03A (Java/PG)");
    }

    // Data loading
    record Acct(long acctId, BigDecimal currBal) {}
    record Cust(long acctId, String firstName, String lastName, String addr1, String addr2, String addr3, String fico) {}
    record Tran(String id, String typeCd, int catCd, String source, String desc, BigDecimal amt) {}

    private static Map<Long, Acct> loadAccounts(DataSource ds) throws Exception {
        Map<Long, Acct> m = new HashMap<>();
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(
                "SELECT acct_id,curr_bal FROM accounts"); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) m.put(rs.getLong(1), new Acct(rs.getLong(1), rs.getBigDecimal(2)));
        }
        return m;
    }

    private static Map<Long, Cust> loadCustomersByAcct(DataSource ds) throws Exception {
        Map<Long, Cust> m = new HashMap<>();
        String sql = "SELECT a.acct_id, cu.first_name, cu.last_name, cu.addr1, cu.addr2, cu.addr3, cu.fico_score " +
                "FROM accounts a JOIN cardxref x ON x.acct_id=a.acct_id JOIN customers cu ON cu.cust_id=x.cust_id";
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) m.put(rs.getLong(1), new Cust(
                    rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7)));
        }
        return m;
    }

    private static Map<Long, List<Tran>> loadTransByAcct(DataSource ds) throws Exception {
        Map<Long, List<Tran>> m = new HashMap<>();
        String sql = "SELECT xr.acct_id, t.id, t.type_cd, t.cat_cd, t.source, t.desc_txt, t.amt " +
                "FROM transactions t JOIN cardxref xr ON xr.card_num=t.card_num ORDER BY xr.acct_id";
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                long acctId = rs.getLong(1);
                m.computeIfAbsent(acctId, k -> new ArrayList<>()).add(new Tran(
                        rs.getString(2), rs.getString(3), rs.getInt(4), rs.getString(5), rs.getString(6), rs.getBigDecimal(7)
                ));
            }
        }
        return m;
    }

    private static void write(Path p, List<String> lines) throws IOException { Files.write(p, lines); }
    private static String escape(String s) { return s == null ? "" : s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"); }
    private static String pad(String s, int len) { if (s == null) s = ""; return s.length() >= len ? s.substring(0, len) : s + " ".repeat(len - s.length()); }
    private static String fmtAmt(BigDecimal v) { return String.format("%9.2f-", v); }
    private static String fmtAmtNum(BigDecimal v) { return String.format("%9.2f-", v); }
}
