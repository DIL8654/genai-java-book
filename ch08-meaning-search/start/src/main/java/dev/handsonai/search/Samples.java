package dev.handsonai.search;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Reads the sample files. Articles in kb/ are for everyone. Articles in kb-TENANT/ are for that tenant only. */
public final class Samples {

    private Samples() {}

    public static String system(Path dir) throws IOException {
        return Files.readString(dir.resolve("system.txt")).strip();
    }

    /** Article name to text, in name order: the shared articles, then the tenant's own. */
    public static Map<String, String> articles(Path dir, String tenant) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        for (String folder : List.of("kb", "kb-" + tenant)) {
            Path p = dir.resolve(folder);
            if (!Files.isDirectory(p)) {
                continue;
            }
            try (Stream<Path> files = Files.list(p)) {
                List<Path> sorted = new ArrayList<>(files.filter(f -> f.toString().endsWith(".md")).sorted().toList());
                for (Path f : sorted) {
                    out.put(f.getFileName().toString().replaceFirst("\\.md$", ""), Files.readString(f).strip());
                }
            }
        }
        return out;
    }
}
