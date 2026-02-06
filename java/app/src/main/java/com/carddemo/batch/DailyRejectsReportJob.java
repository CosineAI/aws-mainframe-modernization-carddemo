package com.carddemo.batch;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Simple report for daily rejection file (dalyrejs.txt). */
public class DailyRejectsReportJob {
    public static void main(String[] args) throws Exception {
        // Args: <inputDir(out)> <outputDir>
        Path inputDir = args.length > 0 ? Path.of(args[0]) : Path.of("java/out");
        Path outputDir = args.length > 1 ? Path.of(args[1]) : inputDir;
        Files.createDirectories(outputDir);
        Path rej = inputDir.resolve("dalyrejs.txt");
        if (!Files.exists(rej)) {
            System.out.println("No dalyrejs.txt found in " + inputDir);
            System.exit(0);
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        try (BufferedReader br = new BufferedReader(new FileReader(rej.toFile()))) {
            String line; while ((line = br.readLine()) != null) {
                if (line.length() >= 430) {
                    String trailer = line.substring(line.length() - 80);
                    String code = trailer.substring(0, 4);
                    String desc = trailer.substring(4).trim();
                    String key = code + " " + desc;
                    counts.put(key, counts.getOrDefault(key, 0) + 1);
                }
            }
        }
        List<String> report = new ArrayList<>();
        report.add("Reason Code Summary");
        report.add("===================");
        counts.forEach((k, v) -> report.add(String.format("%s : %d", k, v)));
        Files.write(outputDir.resolve("dalyrejs_report.txt"), report);
        System.out.println("Daily Rejects report written to " + outputDir.resolve("dalyrejs_report.txt"));
    }
}
