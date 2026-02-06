package com.carddemo.db;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;

public class Db {
    private static volatile DataSource ds;

    public static DataSource get() {
        if (ds == null) {
            synchronized (Db.class) {
                if (ds == null) {
                    String url = env("DB_URL", "jdbc:postgresql://localhost:5432/carddemo");
                    String user = env("DB_USER", "carddemo");
                    String pass = env("DB_PASSWORD", "carddemo");
                    HikariConfig cfg = new HikariConfig();
                    cfg.setJdbcUrl(url);
                    cfg.setUsername(user);
                    cfg.setPassword(pass);
                    cfg.setMaximumPoolSize(Integer.parseInt(env("DB_POOL", "5")));
                    cfg.setAutoCommit(true);
                    ds = new HikariDataSource(cfg);
                }
            }
        }
        return ds;
    }

    private static String env(String k, String def) {
        String v = System.getenv(k);
        return v != null && !v.isEmpty() ? v : def;
    }
}
