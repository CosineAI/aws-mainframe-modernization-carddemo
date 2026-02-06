package com.carddemo.validation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

public class OutputComparator {

    public static List<String> compareDirs(Path baselineDir, Path outputDir) throws IOException {
        List<String> issues = new ArrayList<>();
        if (!Files.exists(baselineDir)) {
            issues.add("Baseline directory does not exist: " + baselineDir);
            return issues;
        }
        // Compare same-named files present in baseline
        try (var stream = Files.list(baselineDir)) {
            for (Path baseFile : stream.toList()) {
                Path outFile = outputDir.resolve(baseFile.getFileName());
                if (!Files.exists(outFile)) {
                    issues.add("Missing output file: " + outFile.getFileName());
                    continue;
                }
                String bHash = sha256(baseFile);
                String oHash = sha256(outFile);
                if (!bHash.equals(oHash)) {
                    issues.add("Mismatch: " + baseFile.getFileName());
                }
            }
        }
        return issues;
    }

    public static void createBaseline(Path baselineDir, Path outputDir) throws IOException {
        Files.createDirectories(baselineDir);
        try (var stream = Files.list(outputDir)) {
            for (Path p : stream.toList()) {
                Files.copy(p, baselineDir.resolve(p.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static String sha256(Path p) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] data = Files.readAllBytes(p);
            return HexFormat.of().formatHex(md.digest(data));
        } catch (Exception e) {
            throw new IOException(e);
        }
    }
}
