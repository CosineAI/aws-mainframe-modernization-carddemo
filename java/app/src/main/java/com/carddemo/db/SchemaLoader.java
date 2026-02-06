package com.carddemo.db;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.sql.Connection;
import java.sql.Statement;
import java.util.stream.Collectors;

public class SchemaLoader {
    public static void main(String[] args) throws Exception {
        run();
        System.out.println("Postgres schema ensured.");
    }

    public static void run() throws Exception {
        DataSource ds = Db.get();
        String sql = readResource("/schema.sql");
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            for (String stmt : sql.split(";\\s*\n")) {
                String s = stmt.trim();
                if (s.isEmpty()) continue;
                st.execute(s);
            }
        }
    }

    private static String readResource(String path) throws Exception {
        try (InputStream in = SchemaLoader.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("resource not found: " + path);
            try (BufferedReader br = new BufferedReader(new InputStreamReader(in))) {
                return br.lines().collect(Collectors.joining("\n"));
            }
        }
    }
}
