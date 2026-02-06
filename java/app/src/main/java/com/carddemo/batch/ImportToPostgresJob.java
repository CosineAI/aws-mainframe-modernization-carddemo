package com.carddemo.batch;

import com.carddemo.db.Db;
import com.carddemo.db.SchemaLoader;
import com.carddemo.model.*;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.FileReader;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;

public class ImportToPostgresJob {
    public static void main(String[] args) throws Exception {
        Path ascii = args.length > 0 ? Path.of(args[0]) : Path.of("app/data/ASCII");
        System.out.println("Initializing Postgres schema...");
        SchemaLoader.run();
        DataSource ds = Db.get();

        System.out.println("Importing customers...");
        List<CustomerRecord> customers = readLines(ascii.resolve("custdata.txt"), CustomerRecord::parse);
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO customers(cust_id,first_name,last_name,addr1,addr2,addr3,fico_score) VALUES (?,?,?,?,?,?,?) " +
                        "ON CONFLICT (cust_id) DO UPDATE SET first_name=excluded.first_name,last_name=excluded.last_name,addr1=excluded.addr1,addr2=excluded.addr2,addr3=excluded.addr3,fico_score=excluded.fico_score")) {
            for (CustomerRecord r : customers) {
                ps.setInt(1, r.custId);
                ps.setString(2, r.firstName);
                ps.setString(3, r.lastName);
                ps.setString(4, r.addr1);
                ps.setString(5, r.addr2);
                ps.setString(6, r.addr3);
                ps.setString(7, r.ficoScore);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        System.out.println("Importing accounts...");
        List<AccountRecord> accounts = readLines(ascii.resolve("acctdata.txt"), AccountRecord::parse);
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO accounts(acct_id,curr_bal,curr_cycle_credit,curr_cycle_debit,credit_limit,expiration_date) VALUES (?,?,?,?,?,?) " +
                        "ON CONFLICT (acct_id) DO UPDATE SET curr_bal=excluded.curr_bal,curr_cycle_credit=excluded.curr_cycle_credit,curr_cycle_debit=excluded.curr_cycle_debit,credit_limit=excluded.credit_limit,expiration_date=excluded.expiration_date")) {
            for (AccountRecord r : accounts) {
                ps.setLong(1, r.acctId);
                ps.setBigDecimal(2, r.currBal);
                ps.setBigDecimal(3, r.currCycleCredit);
                ps.setBigDecimal(4, r.currCycleDebit);
                ps.setBigDecimal(5, r.creditLimit);
                ps.setString(6, r.expirationDate);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        System.out.println("Importing cardxref...");
        List<XrefRecord> xrefs = readLines(ascii.resolve("cardxref.txt"), XrefRecord::parse);
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO cardxref(card_num,acct_id,cust_id) VALUES (?,?,?) " +
                        "ON CONFLICT (card_num) DO UPDATE SET acct_id=excluded.acct_id,cust_id=excluded.cust_id")) {
            for (XrefRecord r : xrefs) {
                ps.setString(1, r.cardNum);
                ps.setLong(2, r.acctId);
                ps.setInt(3, r.custId);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        System.out.println("Importing posted transactions (if present)...");
        // Use java/out/tranfile.txt when present (after POST step)
        Path outTran = Path.of("java/out/tranfile.txt");
        List<TransRecord> trans;
        if (java.nio.file.Files.exists(outTran)) {
            trans = readLines(outTran, TransRecord::parseFixed);
        } else {
            // Fall back to ASCII sample? There may not be a source. Skip if absent.
            trans = new ArrayList<>();
        }
        try (Connection c = ds.getConnection(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO transactions(id,type_cd,cat_cd,source,desc_txt,amt,merchant_id,merchant_name,merchant_city,merchant_zip,card_num,orig_ts,proc_ts) " +
                        "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT (id) DO UPDATE SET type_cd=excluded.type_cd,cat_cd=excluded.cat_cd,source=excluded.source,desc_txt=excluded.desc_txt,amt=excluded.amt,merchant_id=excluded.merchant_id,merchant_name=excluded.merchant_name,merchant_city=excluded.merchant_city,merchant_zip=excluded.merchant_zip,card_num=excluded.card_num,orig_ts=excluded.orig_ts,proc_ts=excluded.proc_ts")) {
            for (TransRecord t : trans) {
                ps.setString(1, t.id);
                ps.setString(2, t.typeCd);
                ps.setInt(3, t.catCd);
                ps.setString(4, t.source);
                ps.setString(5, t.desc);
                ps.setBigDecimal(6, t.amt);
                ps.setLong(7, t.merchantId);
                ps.setString(8, t.merchantName);
                ps.setString(9, t.merchantCity);
                ps.setString(10, t.merchantZip);
                ps.setString(11, t.cardNum);
                ps.setString(12, t.origTs);
                ps.setString(13, t.procTs);
                ps.addBatch();
            }
            if (!trans.isEmpty()) ps.executeBatch();
        }

        System.out.println("Postgres import complete.");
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
