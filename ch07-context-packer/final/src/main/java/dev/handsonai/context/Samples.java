package dev.handsonai.context;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Reads the sample files: the instructions, the help articles, and a saved conversation. */
public final class Samples {

    private Samples() {}

    public static String system(Path dir) throws IOException {
        return Files.readString(dir.resolve("system.txt")).strip();
    }

    /** Every .md file under kb/, in name order. The document name is the file name without .md. */
    public static List<Doc> knowledgeBase(Path dir) throws IOException {
        List<Doc> docs = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir.resolve("kb"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".md")).sorted().toList()) {
                String name = f.getFileName().toString().replaceFirst("\\.md$", "");
                docs.add(new Doc(name, Files.readString(f).strip()));
            }
        }
        return docs;
    }

    /** A saved conversation: one turn per line, written as "user: ..." or "assistant: ...". */
    public static List<Turn> history(Path dir) throws IOException {
        return parseHistory(Files.readAllLines(dir.resolve("history.txt")));
    }

    static List<Turn> parseHistory(List<String> lines) {
        List<Turn> turns = new ArrayList<>();
        for (String line : lines) {
            if (line.startsWith("user: ")) {
                turns.add(new Turn(Role.USER, line.substring(6)));
            } else if (line.startsWith("assistant: ")) {
                turns.add(new Turn(Role.ASSISTANT, line.substring(11)));
            }
        }
        return turns;
    }
}
