package dev.handsonai.answer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

/** Picks the right loader for a file by its extension, and finds the files for a tenant. */
public final class Loaders {

    private Loaders() {}

    public static boolean supported(Path file) {
        String n = file.getFileName().toString().toLowerCase();
        return n.endsWith(".md") || n.endsWith(".json") || n.endsWith(".pdf");
    }

    /** Text formats. Used directly by tests, which have no files. */
    public static Doc fromText(String source, String content) {
        String lower = source.toLowerCase();
        List<Section> sections;
        if (lower.endsWith(".md")) {
            sections = MarkdownLoader.sections(source, content);
        } else if (lower.endsWith(".json")) {
            sections = JsonLoader.sections(source, content);
        } else {
            throw new IllegalArgumentException("Not a text format: " + source);
        }
        return new Doc(source, sha256(content.getBytes(StandardCharsets.UTF_8)), sections);
    }

    public static Doc load(Path file) throws IOException {
        String source = file.getFileName().toString();
        if (source.toLowerCase().endsWith(".pdf")) {
            return new Doc(source, sha256(Files.readAllBytes(file)), PdfCleaner.sections(source, PdfText.pages(file)));
        }
        return fromText(source, Files.readString(file));
    }

    /** The shared files in inbox/, then the tenant's own files in inbox-TENANT/. Each folder is read in name order. */
    public static List<Path> files(Path samples, String tenant) throws IOException {
        List<Path> out = new ArrayList<>();
        for (String folder : List.of("inbox", "inbox-" + tenant)) {
            Path dir = samples.resolve(folder);
            if (Files.isDirectory(dir)) {
                try (Stream<Path> list = Files.list(dir)) {
                    out.addAll(list.filter(Loaders::supported).sorted().toList());
                }
            }
        }
        return out;
    }

    public static String system(Path samples) throws IOException {
        return Files.readString(samples.resolve("system.txt")).strip();
    }

    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
