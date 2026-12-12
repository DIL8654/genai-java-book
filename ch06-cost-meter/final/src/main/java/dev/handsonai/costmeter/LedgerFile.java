package dev.handsonai.costmeter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Keeps the ledger between runs, one JSON object per line. Appending a line never rewrites old ones. */
public final class LedgerFile {

    private static final ObjectMapper JSON = new ObjectMapper();

    private LedgerFile() {}

    public static void append(Path file, Entry e) throws IOException {
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("at", e.at().toString());
        line.put("tenant", e.tenant());
        line.put("requestId", e.requestId());
        line.put("model", e.model());
        line.put("inputTokens", e.inputTokens());
        line.put("outputTokens", e.outputTokens());
        line.put("cost", e.cost().toPlainString());
        Files.writeString(file, JSON.writeValueAsString(line) + "\n",
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    public static List<Entry> load(Path file) throws IOException {
        List<Entry> entries = new ArrayList<>();
        if (!Files.exists(file)) {
            return entries;
        }
        for (String line : Files.readAllLines(file)) {
            if (line.isBlank()) {
                continue;
            }
            JsonNode n = JSON.readTree(line);
            entries.add(new Entry(Instant.parse(n.get("at").asText()), n.get("tenant").asText(),
                    n.get("requestId").asText(), n.get("model").asText(), n.get("inputTokens").asLong(),
                    n.get("outputTokens").asLong(), new BigDecimal(n.get("cost").asText())));
        }
        return entries;
    }
}
