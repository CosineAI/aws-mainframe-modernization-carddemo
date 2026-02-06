package com.carddemo.web;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class WebUiServer {
    public static void main(String[] args) throws Exception {
        Path outDir = args.length > 0 ? Paths.get(args[0]) : Paths.get(System.getenv().getOrDefault("OUT_DIR", "/workspace/java/out"));
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        if (!Files.exists(outDir)) Files.createDirectories(outDir);

        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        server.createContext("/", new IndexHandler(outDir));
        server.createContext("/out/", new StaticHandler(outDir));
        server.setExecutor(null);
        System.out.println("Web UI available at http://0.0.0.0:" + port + "/");
        System.out.println("Serving files from: " + outDir.toAbsolutePath());
        server.start();
    }

    static class IndexHandler implements HttpHandler {
        private final Path outDir;
        IndexHandler(Path outDir) { this.outDir = outDir; }
        @Override public void handle(HttpExchange ex) throws IOException {
            StringBuilder sb = new StringBuilder();
            sb.append("<!doctype html><html><head><meta charset='utf-8'><title>CardDemo UI</title>");
            sb.append("<style>body{font-family:sans-serif;margin:20px;} table{border-collapse:collapse;width:100%;} td,th{border:1px solid #ddd;padding:8px;} .card{border:1px solid #ccc;padding:12px;margin:10px 0;}</style>");
            sb.append("</head><body>");
            sb.append("<h2>CardDemo Web UI</h2>");
            sb.append("<div class='card'>");
            sb.append("<p>Outputs directory: ").append(outDir.toAbsolutePath()).append("</p>");
            sb.append("<ul>");
            sb.append("<li><a href='/out/statements.html' target='_blank'>Statements (HTML)</a></li>");
            sb.append("<li><a href='/out/transaction_report.txt' target='_blank'>Transaction Report (text)</a></li>");
            sb.append("<li><a href='/out/tranfile.txt' target='_blank'>Posted Transactions (fixed)</a></li>");
            sb.append("<li><a href='/out/acctdata.txt' target='_blank'>Accounts (fixed)</a></li>");
            sb.append("<li><a href='/out/export_import_validation_report.txt' target='_blank'>Export/Import Validation Report</a></li>");
            sb.append("<li><a href='/out/dalyrejs_report.txt' target='_blank'>Daily Rejects Summary</a></li>");
            sb.append("</ul></div>");
            sb.append("<div class='card'><h3>All files</h3><table><tr><th>Name</th><th>Size (bytes)</th></tr>");
            try {
                List<Path> files = Files.list(outDir)
                        .sorted(Comparator.comparing(Path::getFileName))
                        .collect(Collectors.toList());
                for (Path p : files) {
                    String name = p.getFileName().toString();
                    long size = Files.size(p);
                    sb.append("<tr><td><a href='/out/").append(escape(name)).append("' target='_blank'>").append(escape(name)).append("</a></td><td>").append(Long.toString(size)).append("</td></tr>");
                }
            } catch (Exception ignore) {}
            sb.append("</table></div>");
            sb.append("</body></html>");
            byte[] body = sb.toString().getBytes();
            Headers h = ex.getResponseHeaders();
            h.set("Content-Type", "text/html; charset=utf-8");
            ex.sendResponseHeaders(200, body.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(body); }
        }
        private static String escape(String s) { return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"); }
    }

    static class StaticHandler implements HttpHandler {
        private final Path root;
        StaticHandler(Path root) { this.root = root; }
        @Override public void handle(HttpExchange ex) throws IOException {
            String raw = ex.getRequestURI().getPath().replaceFirst("^/out/", "");
            if (raw.contains("..")) { send(ex, 400, "Bad path"); return; }
            Path target = root.resolve(raw);
            if (!Files.exists(target) || Files.isDirectory(target)) { send(ex, 404, "Not found"); return; }
            String contentType = guessContentType(target.getFileName().toString());
            Headers h = ex.getResponseHeaders();
            h.set("Content-Type", contentType);
            byte[] data = Files.readAllBytes(target);
            ex.sendResponseHeaders(200, data.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(data); }
        }
        private static void send(HttpExchange ex, int code, String msg) throws IOException {
            byte[] b = msg.getBytes();
            ex.sendResponseHeaders(code, b.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(b); }
        }
        private static String guessContentType(String name) {
            if (name.endsWith(".html") || name.endsWith(".htm")) return "text/html; charset=utf-8";
            if (name.endsWith(".txt")) return "text/plain; charset=utf-8";
            if (name.endsWith(".json")) return "application/json; charset=utf-8";
            return "application/octet-stream";
        }
    }
}
