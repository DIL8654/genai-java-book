package dev.handsonai.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where a run is saved after every step. If the program stops, or waits for a person, the run can be loaded and
 * continued. In a product this is a database table. Here it is a folder of small JSON files.
 */
public interface Checkpoints {

    void save(RunState state);

    /** The saved run, or null if there is none with this id. */
    RunState load(String runId);

    /** Keeps runs in memory. For tests. */
    final class InMemory implements Checkpoints {
        private final Map<String, RunState> runs = new HashMap<>();

        public void save(RunState state) {
            runs.put(state.runId(), state);
        }

        public RunState load(String runId) {
            return runs.get(runId);
        }
    }

    /** One file per run: {@code <folder>/<runId>.json}. */
    final class OnDisk implements Checkpoints {
        private final Path folder;

        public OnDisk(Path folder) {
            this.folder = folder;
        }

        private Path file(String runId) {
            if (!runId.matches("[A-Za-z0-9._-]+")) {
                throw new IllegalArgumentException("run id may only have letters, digits, dot, dash and underscore");
            }
            return folder.resolve(runId + ".json");
        }

        public void save(RunState s) {
            try {
                Files.createDirectories(folder);
                Files.writeString(file(s.runId()), toJson(s));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        public RunState load(String runId) {
            Path f = file(runId);
            if (!Files.exists(f)) {
                return null;
            }
            try {
                return fromJson(Files.readString(f));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    static String toJson(RunState s) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"runId\":").append(q(s.runId())).append(",\"tenant\":").append(q(s.tenant()))
                .append(",\"question\":").append(q(s.question())).append(",\"steps\":[");
        boolean first = true;
        for (StepRecord r : s.steps()) {
            sb.append(first ? "" : ",").append("{\"n\":").append(r.n()).append(",\"kind\":").append(q(r.kind()))
                    .append(",\"raw\":").append(q(r.raw())).append(",\"tool\":").append(q(r.tool())).append(",\"args\":{");
            boolean firstArg = true;
            for (Map.Entry<String, String> e : r.args().entrySet()) {
                sb.append(firstArg ? "" : ",").append(q(e.getKey())).append(":").append(q(e.getValue()));
                firstArg = false;
            }
            sb.append("},\"observation\":").append(q(r.observation())).append("}");
            first = false;
        }
        return sb.append("]}").toString();
    }

    static RunState fromJson(String json) {
        Map<?, ?> root = (Map<?, ?>) MiniJson.parse(json);
        List<StepRecord> steps = new ArrayList<>();
        for (Object o : (List<?>) root.get("steps")) {
            Map<?, ?> m = (Map<?, ?>) o;
            Map<String, String> args = new LinkedHashMap<>();
            for (Map.Entry<?, ?> e : ((Map<?, ?>) m.get("args")).entrySet()) {
                args.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
            }
            steps.add(new StepRecord(((Double) m.get("n")).intValue(), (String) m.get("kind"), (String) m.get("raw"),
                    (String) m.get("tool"), args, (String) m.get("observation")));
        }
        return new RunState((String) root.get("runId"), (String) root.get("tenant"), (String) root.get("question"), steps);
    }

    private static String q(String s) {
        if (s == null) {
            return "\"\"";
        }
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
