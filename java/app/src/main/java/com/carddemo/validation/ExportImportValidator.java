package com.carddemo.validation;

import java.io.BufferedReader;
import java.io.FileReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class ExportImportValidator {
    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Usage: ExportImportValidator <importDir> <asciiRefDir> <outDir>");
            System.exit(12);
        }
        Path importDir = Path.of(args[0]);
        Path asciiDir = Path.of(args[1]);
        Path outDir = Path.of(args[2]);
        Files.createDirectories(outDir);

        List<String> report = new ArrayList<>();
        boolean ok = true;
        ok &= comparePair(importDir.resolve("custdata_import.txt"), asciiDir.resolve("custdata.txt"), "CUSTDATA", report);
        ok &= comparePair(importDir.resolve("cardxref_import.txt"), asciiDir.resolve("cardxref.txt"), "CARDXREF", report);
        ok &= comparePair(importDir.resolve("carddata_import.txt"), asciiDir.resolve("carddata.txt"), "CARDDATA", report);
        ok &= comparePair(importDir.resolve("acctdata_import.txt"), Path.of(outDir.toString(), "acctdata.txt"), "ACCTDATA", report);
        ok &= comparePair(importDir.resolve("tranfile_import.txt"), Path.of(outDir.toString(), "tranfile.txt"), "TRANFILE", report);

        Path rpt = outDir.resolve("export_import_validation_report.txt");
        Files.write(rpt, report);
        System.out.println("Export/Import validation report at: " + rpt);
        if (!ok) {
            System.err.println("Export/Import validation FAILED");
            System.exit(8);
        } else {
            System.out.println("Export/Import validation OK");
        }
    }

    private static boolean comparePair(Path imported, Path expected, String label, List<String> report) throws Exception {
        report.add("-- " + label + " --");
        List<String> a = readAll(imported);
        List<String> b = readAll(expected);
        boolean ok = true;
        if (a.size() != b.size()) {
            report.add(String.format("Count mismatch: %d vs %d", a.size(), b.size()));
            ok = false;
        }
        int n = Math.min(a.size(), b.size());
        int diffs = 0;
        for (int i = 0; i < n; i++) {
            String sa = a.get(i);
            String sb = b.get(i);
            if (!sa.equals(sb)) {
                if (diffs < 5) {
                    report.add(String.format("Line %d differs:\n  IMP: %s\n  EXP: %s", i + 1, sa, sb));
                }
                diffs++;
                ok = false;
            }
        }
        report.add("Differences: " + diffs);
        report.add("");
        return ok;
    }

    private static List<String> readAll(Path p) throws Exception {
        List<String> out = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new FileReader(p.toFile()))) {
            String line; while ((line = br.readLine()) != null) out.add(line);
        }
        return out;
    }
}
