package com.carddemo.web;

import com.carddemo.db.Db;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

public class AdminUiServer {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", new IndexHandler());
        server.createContext("/retro.css", ex -> respond(ex, 200, "text/css", CSS));
        server.createContext("/customers", new CustomersHandler());
        server.createContext("/accounts", new AccountsHandler());
        server.createContext("/cards", new CardsHandler());
        server.createContext("/transactions", new TransactionsHandler());
        server.setExecutor(null);
        System.out.println("DB Web UI listening on http://0.0.0.0:" + port + "/");
        server.start();
    }

    static class IndexHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String html = """
<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>CardDemo DB Admin</title>
<link rel=\"stylesheet\" href=\"/retro.css\"></head><body class=\"saas\"><div class=\"container\">
<header class=\"topbar\"><div class=\"brand\">CardDemo Admin</div><nav><a href=\"/customers\">Customers</a><a href=\"/accounts\">Accounts</a><a href=\"/cards\">Cards</a><a href=\"/transactions\">Transactions</a></nav></header>
<main>
<section class=\"panel\"><h2>Data Entry</h2><p>Use the navigation to manage records.</p></section>
</main>
<footer class=\"footer\">© CardDemo</footer>
</div></body></html>
""";
            respond(ex, 200, "text/html; charset=utf-8", html);
        }
    }

    static class CustomersHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            try {
                if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                    Map<String,String> f = form(ex);
                    try (Connection c = ds().getConnection(); PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO customers(cust_id,first_name,last_name,addr1,addr2,addr3,fico_score) VALUES (?,?,?,?,?,?,?) " +
                                    "ON CONFLICT (cust_id) DO UPDATE SET first_name=excluded.first_name,last_name=excluded.last_name,addr1=excluded.addr1,addr2=excluded.addr2,addr3=excluded.addr3,fico_score=excluded.fico_score")) {
                        ps.setInt(1, Integer.parseInt(f.getOrDefault("cust_id","0")));
                        ps.setString(2, f.getOrDefault("first_name",""));
                        ps.setString(3, f.getOrDefault("last_name",""));
                        ps.setString(4, f.getOrDefault("addr1",""));
                        ps.setString(5, f.getOrDefault("addr2",""));
                        ps.setString(6, f.getOrDefault("addr3",""));
                        ps.setString(7, f.getOrDefault("fico_score",""));
                        ps.executeUpdate();
                    }
                    redirect(ex, "/customers");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                sb.append(head("Customers"));
                sb.append("<form method=post class=\"form\"><div class=\"card grid\">");
                sb.append(tf("cust_id","Customer ID","number") + tf("first_name","First Name","text") + tf("last_name","Last Name","text") + tf("addr1","Addr1","text") + tf("addr2","Addr2","text") + tf("addr3","Addr3","text") + tf("fico_score","FICO","text") + "<button class=btn type=submit>Upsert</button></div></form>");
                sb.append("<div class=\"tablewrap\"><table class=\"table\"><thead><tr><th>ID</th><th>Name</th><th>Addr</th><th>FICO</th></tr></thead><tbody>");
                try (Connection c = ds().getConnection(); PreparedStatement ps = c.prepareStatement("SELECT cust_id,first_name,last_name,addr1,addr2,addr3,fico_score FROM customers ORDER BY cust_id LIMIT 200"); ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        sb.append("<tr><td>").append(rs.getInt(1)).append("</td><td>")
                          .append(html(rs.getString(2))).append(" ").append(html(rs.getString(3)))
                          .append("</td><td>")
                          .append(html(rs.getString(4))).append(" ")
                          .append(html(rs.getString(5))).append(" ")
                          .append(html(rs.getString(6)))
                          .append("</td><td>")
                          .append(html(rs.getString(7))).append("</td></tr>");
                    }
                }
                sb.append("</tbody></table></div>");
                sb.append(foot());
                respond(ex, 200, "text/html; charset=utf-8", sb.toString());
            } catch (Exception e) { respond(ex, 500, "text/plain", e.toString()); }
        }
    }

    static class AccountsHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            try {
                if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                    Map<String,String> f = form(ex);
                    try (Connection c = ds().getConnection(); PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO accounts(acct_id,curr_bal,curr_cycle_credit,curr_cycle_debit,credit_limit,expiration_date) VALUES (?,?,?,?,?,?) " +
                                    "ON CONFLICT (acct_id) DO UPDATE SET curr_bal=excluded.curr_bal,curr_cycle_credit=excluded.curr_cycle_credit,curr_cycle_debit=excluded.curr_cycle_debit,credit_limit=excluded.credit_limit,expiration_date=excluded.expiration_date")) {
                        ps.setLong(1, Long.parseLong(f.getOrDefault("acct_id","0")));
                        ps.setBigDecimal(2, new java.math.BigDecimal(f.getOrDefault("curr_bal","0")));
                        ps.setBigDecimal(3, new java.math.BigDecimal(f.getOrDefault("curr_cycle_credit","0")));
                        ps.setBigDecimal(4, new java.math.BigDecimal(f.getOrDefault("curr_cycle_debit","0")));
                        ps.setBigDecimal(5, new java.math.BigDecimal(f.getOrDefault("credit_limit","0")));
                        ps.setString(6, f.getOrDefault("expiration_date",""));
                        ps.executeUpdate();
                    }
                    redirect(ex, "/accounts");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                sb.append(head("Accounts"));
                sb.append("<form method=post class=\"form\"><div class=\"card grid\">");
                sb.append(tf("acct_id","Account ID","number") + tf("curr_bal","Current Balance","number") + tf("curr_cycle_credit","Cycle Credit","number") + tf("curr_cycle_debit","Cycle Debit","number") + tf("credit_limit","Credit Limit","number") + tf("expiration_date","Expiration (YYYY-MM-DD)","text"));
                sb.append("<button class=btn type=submit>Upsert</button></div></form>");
                sb.append("<div class=\"tablewrap\"><table class=\"table\"><thead><tr><th>ID</th><th>Bal</th><th>Limit</th><th>Expiry</th></tr></thead><tbody>");
                try (Connection c = ds().getConnection(); PreparedStatement ps = c.prepareStatement("SELECT acct_id,curr_bal,credit_limit,expiration_date FROM accounts ORDER BY acct_id LIMIT 200"); ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        sb.append("<tr><td>").append(rs.getLong(1)).append("</td><td>")
                          .append(rs.getBigDecimal(2)).append("</td><td>")
                          .append(rs.getBigDecimal(3)).append("</td><td>")
                          .append(html(rs.getString(4))).append("</td></tr>");
                    }
                }
                sb.append("</tbody></table></div>");
                sb.append(foot());
                respond(ex, 200, "text/html; charset=utf-8", sb.toString());
            } catch (Exception e) { respond(ex, 500, "text/plain", e.toString()); }
        }
    }

    static class CardsHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            try {
                if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                    Map<String,String> f = form(ex);
                    try (Connection c = ds().getConnection(); PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO cardxref(card_num,acct_id,cust_id) VALUES (?,?,?) ON CONFLICT (card_num) DO UPDATE SET acct_id=excluded.acct_id,cust_id=excluded.cust_id")) {
                        ps.setString(1, f.getOrDefault("card_num",""));
                        ps.setLong(2, Long.parseLong(f.getOrDefault("acct_id","0")));
                        ps.setInt(3, Integer.parseInt(f.getOrDefault("cust_id","0")));
                        ps.executeUpdate();
                    }
                    redirect(ex, "/cards");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                sb.append(head("Cards"));
                sb.append("<form method=post class=\"form\"><div class=\"card grid\">");
                sb.append(tf("card_num","Card Number","text") + tf("acct_id","Account ID","number") + tf("cust_id","Customer ID","number") + "<button class=btn type=submit>Upsert</button></div></form>");
                sb.append("<div class=\"tablewrap\"><table class=\"table\"><thead><tr><th>Card</th><th>Account</th><th>Customer</th></tr></thead><tbody>");
                try (Connection c = ds().getConnection(); PreparedStatement ps = c.prepareStatement("SELECT card_num,acct_id,cust_id FROM cardxref ORDER BY card_num LIMIT 200"); ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        sb.append("<tr><td>").append(html(rs.getString(1))).append("</td><td>").append(rs.getLong(2)).append("</td><td>").append(rs.getInt(3)).append("</td></tr>");
                    }
                }
                sb.append("</tbody></table></div>");
                sb.append(foot());
                respond(ex, 200, "text/html; charset=utf-8", sb.toString());
            } catch (Exception e) { respond(ex, 500, "text/plain", e.toString()); }
        }
    }

    static class TransactionsHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            try {
                if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                    Map<String,String> f = form(ex);
                    try (Connection c = ds().getConnection(); PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO transactions(id,type_cd,cat_cd,source,desc_txt,amt,merchant_id,merchant_name,merchant_city,merchant_zip,card_num,orig_ts,proc_ts) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET type_cd=excluded.type_cd,cat_cd=excluded.cat_cd,source=excluded.source,desc_txt=excluded.desc_txt,amt=excluded.amt,merchant_id=excluded.merchant_id,merchant_name=excluded.merchant_name,merchant_city=excluded.merchant_city,merchant_zip=excluded.merchant_zip,card_num=excluded.card_num,orig_ts=excluded.orig_ts,proc_ts=excluded.proc_ts")) {
                        ps.setString(1, f.getOrDefault("id", UUID.randomUUID().toString().replace("-","")));
                        ps.setString(2, f.getOrDefault("type_cd","00"));
                        ps.setInt(3, Integer.parseInt(f.getOrDefault("cat_cd","0")));
                        ps.setString(4, f.getOrDefault("source","UI"));
                        ps.setString(5, f.getOrDefault("desc_txt",""));
                        ps.setBigDecimal(6, new java.math.BigDecimal(f.getOrDefault("amt","0")));
                        ps.setString(7, f.getOrDefault("merchant_id",""));
                        ps.setString(8, f.getOrDefault("merchant_name",""));
                        ps.setString(9, f.getOrDefault("merchant_city",""));
                        ps.setString(10, f.getOrDefault("merchant_zip",""));
                        ps.setString(11, f.getOrDefault("card_num",""));
                        ps.setString(12, f.getOrDefault("orig_ts", java.time.LocalDateTime.now().toString()));
                        ps.setString(13, f.getOrDefault("proc_ts", java.time.LocalDateTime.now().toString()));
                        ps.executeUpdate();
                    }
                    redirect(ex, "/transactions");
                    return;
                }
                StringBuilder sb = new StringBuilder();
                sb.append(head("Transactions"));
                sb.append("<form method=post class=\"form\"><div class=\"card grid\">");
                sb.append(tf("id","ID (blank for auto)","text") + tf("type_cd","Type (e.g. 01)","text") + tf("cat_cd","Category (int)","number") + tf("source","Source","text") + tf("desc_txt","Description","text") + tf("amt","Amount","number") + tf("merchant_id","Merchant ID","text") + tf("merchant_name","Merchant Name","text") + tf("merchant_city","City","text") + tf("merchant_zip","Zip","text") + tf("card_num","Card Number","text") + tf("orig_ts","Orig TS","text") + tf("proc_ts","Proc TS","text"));
                sb.append("<button class=btn type=submit>Upsert</button></div></form>");
                sb.append("<div class=\"tablewrap\"><table class=\"table\"><thead><tr><th>ID</th><th>Card</th><th>Amt</th><th>Desc</th></tr></thead><tbody>");
                try (Connection c = ds().getConnection(); PreparedStatement ps = c.prepareStatement("SELECT id,card_num,amt,desc_txt FROM transactions ORDER BY id DESC LIMIT 200"); ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        sb.append("<tr><td>").append(html(rs.getString(1))).append("</td><td>").append(html(rs.getString(2))).append("</td><td>").append(rs.getBigDecimal(3)).append("</td><td>").append(html(rs.getString(4))).append("</td></tr>");
                    }
                }
                sb.append("</tbody></table></div>");
                sb.append(foot());
                respond(ex, 200, "text/html; charset=utf-8", sb.toString());
            } catch (Exception e) { respond(ex, 500, "text/plain", e.toString()); }
        }
    }

    // Helpers
    static DataSource ds() { return Db.get(); }
    static Map<String,String> form(HttpExchange ex) throws IOException {
        byte[] body = ex.getRequestBody().readAllBytes();
        String s = new String(body, StandardCharsets.UTF_8);
        Map<String,String> m = new HashMap<>();
        for (String p : s.split("&")) {
            if (p.isEmpty()) continue;
            String[] kv = p.split("=",2);
            String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String v = kv.length>1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            m.put(k, v);
        }
        return m;
    }
    static String tf(String name, String label, String type) {
        return "<label class=\"lbl\">"+label+"</label><input name=\""+name+"\" type=\""+type+"\" class=\"in\" placeholder=\""+label+"\" />";
    }
    static String head(String title){
        return "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>"+title+" · CardDemo Admin</title><link rel=\"stylesheet\" href=\"/retro.css\"></head><body class=\"saas\"><div class=container><header class=topbar><div class=brand>CardDemo Admin</div><nav><a href=\"/customers\">Customers</a><a href=\"/accounts\">Accounts</a><a href=\"/cards\">Cards</a><a href=\"/transactions\">Transactions</a></nav></header><main><h1>"+title+"</h1>";
    }
    static String foot(){ return "</main><footer class=footer>© CardDemo</footer></div></body></html>"; }
    static void respond(HttpExchange ex, int code, String ct, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", ct);
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(b); }
    }
    static void redirect(HttpExchange ex, String path) throws IOException {
        ex.getResponseHeaders().add("Location", path);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }
    static String html(String s){ if (s==null) return ""; return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"); }

    static final String CSS = """
/* Modern SaaS admin theme */
:root{--bg:#0b1020;--card:#11162a;--muted:#98a2b3;--txt:#e6edf3;--accent:#22a6f2;--accent-2:#7c3aed;--border:#1f2a44}
*{box-sizing:border-box}html,body{height:100%}
body.saas{margin:0;background:linear-gradient(180deg,#0b1020,#0a0f1c);color:var(--txt);font:14px/1.45 Inter,ui-sans-serif,system-ui,Segoe UI,Roboto,Helvetica,Arial}
.container{max-width:1100px;margin:0 auto;padding:24px}
.topbar{display:flex;align-items:center;justify-content:space-between;margin-bottom:18px}
.brand{font-weight:700;letter-spacing:.4px}
.topbar nav a{color:var(--muted);text-decoration:none;margin:0 8px;padding:6px 8px;border-radius:6px}
.topbar nav a:hover{background:rgba(255,255,255,.06);color:var(--txt)}
.panel{border:1px solid var(--border);background:var(--card);border-radius:10px;padding:16px;margin:16px 0;box-shadow:0 4px 24px rgba(0,0,0,.25)}
.card{border:1px dashed var(--border);background:rgba(255,255,255,.02);border-radius:10px;padding:16px;margin:12px 0}
.form .grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px}
.lbl{display:block;margin-top:6px;margin-bottom:6px;color:var(--muted);font-size:12px}
.in{width:100%;padding:10px 12px;border:1px solid var(--border);border-radius:8px;background:#0d1326;color:var(--txt);outline:none}
.in:focus{border-color:var(--accent);box-shadow:0 0 0 3px rgba(34,166,242,.15)}
.btn{display:inline-block;margin-top:8px;background:linear-gradient(135deg,var(--accent),#2dd4f7);border:0;color:#00131d;padding:10px 14px;border-radius:8px;font-weight:600;cursor:pointer;text-decoration:none}
.btn:hover{filter:brightness(1.03)}
.tablewrap{border:1px solid var(--border);border-radius:10px;overflow:hidden;background:var(--card)}
.table{width:100%;border-collapse:collapse}
.table thead th{background:#0d1326;color:var(--muted);text-align:left;padding:10px;border-bottom:1px solid var(--border)}
.table tbody td{padding:10px;border-bottom:1px solid var(--border)}
.footer{margin-top:24px;color:var(--muted)}
@media (max-width:900px){.form .grid{grid-template-columns:1fr}}
""";
}

