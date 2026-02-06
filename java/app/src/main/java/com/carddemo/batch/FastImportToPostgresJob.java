package com.carddemo.batch;

import com.carddemo.db.Db;
import com.carddemo.db.SchemaLoader;
import com.carddemo.model.*;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyManager;

import javax.sql.DataSource;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class FastImportToPostgresJob {
    public static void main(String[] args) throws Exception {
        Path ascii = args.length > 0 ? Path.of(args[0]) : Path.of("app/data/ASCII");
        SchemaLoader.run();
        DataSource ds = Db.get();
        try (Connection c = ds.getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("SET LOCAL synchronous_commit = off");
            }
            PGConnection pg = c.unwrap(PGConnection.class);
            CopyManager cm = pg.getCopyAPI();

            // customers
            System.out.println("COPY customers...");
            List<CustomerRecord> customers = readLines(ascii.resolve("custdata.txt"), CustomerRecord::parse);
            try (InputStream in = toCsvStream(customers, FastImportToPostgresJob::csvRowCustomer)) {
                cm.copyIn("COPY customers(cust_id,first_name,last_name,addr1,addr2,addr3,fico_score) FROM STDIN WITH (FORMAT csv)", in);
            }

            // accounts
            System.out.println("COPY accounts...");
            List<AccountRecord> accounts = readLines(ascii.resolve("acctdata.txt"), AccountRecord::parse);
            try (InputStream in = toCsvStream(accounts, FastImportToPostgresJob::csvRowAccount)) {
                cm.copyIn("COPY accounts(acct_id,curr_bal,curr_cycle_credit,curr_cycle_debit,credit_limit,expiration_date) FROM STDIN WITH (FORMAT csv)", in);
            }

            // cardxref
            System.out.println("COPY cardxref...");
            List<XrefRecord> xrefs = readLines(ascii.resolve("cardxref.txt"), XrefRecord::parse);
            try (InputStream in = toCsvStream(xrefs, FastImportToPostgresJob::csvRowXref)) {
                cm.copyIn("COPY cardxref(card_num,acct_id,cust_id) FROM STDIN WITH (FORMAT csv)", in);
            }

            // posted transactions (optional)
            Path outTran = Path.of("java/out/tranfile.txt");
            if (Files.exists(outTran)) {
                System.out.println("COPY transactions (from out/tranfile.txt)...");
                List<TransRecord> trans = readLines(outTran, TransRecord::parseFixed);
                try (InputStream in = toCsvStream(trans, FastImportToPostgresJob::csvRowTrans)) {
                    cm.copyIn("COPY transactions(id,type_cd,cat_cd,source,desc_txt,amt,merchant_id,merchant_name,merchant_city,merchant_zip,card_num,orig_ts,proc_ts) FROM STDIN WITH (FORMAT csv)", in);
                }
            }

            c.commit();
            System.out.println("Fast COPY import complete.");
        }
    }

    // CSV builders
    private interface CsvFn<T> { String row(T t); }
    private static <T> InputStream toCsvStream(List<T> list, CsvFn<T> fn) throws IOException {
        PipedInputStream pin = new PipedInputStream(1 << 16);
        PipedOutputStream pout = new PipedOutputStream(pin);
        new Thread(() -> {
            try (OutputStream out = pout; BufferedWriter w = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8), 1<<16)) {
                for (T t : list) {
                    w.write(fn.row(t));
                    w.write('\n');
                }
                w.flush();
            } catch (IOException ignored) { }
        }, "csv-writer").start();
        return pin;
    }
    private static String q(String s) {
        if (s == null) s = "";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
    private static String csvRowCustomer(CustomerRecord r) {
        return r.custId + "," + q(r.firstName) + "," + q(r.lastName) + "," + q(r.addr1) + "," + q(r.addr2) + "," + q(r.addr3) + "," + q(r.ficoScore);
    }
    private static String csvRowAccount(AccountRecord r) {
        return r.acctId + "," + r.currBal + "," + r.currCycleCredit + "," + r.currCycleDebit + "," + r.creditLimit + "," + q(r.expirationDate);
    }
    private static String csvRowXref(XrefRecord r) {
        return q(r.cardNum) + "," + r.acctId + "," + r.custId;
    }
    private static String csvRowTrans(TransRecord t) {
        return q(t.id) + "," + q(t.typeCd) + "," + t.catCd + "," + q(t.source) + "," + q(t.desc) + "," + t.amt + "," + Long.toString(t.merchantId) + "," + q(t.merchantName) + "," + q(t.merchantCity) + "," + q(t.merchantZip) + "," + q(t.cardNum) + "," + q(t.origTs) + "," + q(t.procTs);
    }

    private interface Parser<T> { T parse(String s); }
    private static <T> List<T> readLines(Path path, Parser<T> parser) throws Exception {
        List<T> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(path.toFile()))) {
            String line; while ((line = br.readLine()) != null) if (!line.isEmpty()) out.add(parser.parse(line));
        }
        return out;
    }
}
