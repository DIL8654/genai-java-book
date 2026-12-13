package dev.handsonai.agent;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Where team states are kept, so that a plan can carry on after a stop. In a product this is a table. Here it is a folder of files. */
public interface TeamStates {

    void save(TeamState state);

    /** The saved state, or null. */
    TeamState load(String runId);

    final class InMemory implements TeamStates {
        private final Map<String, TeamState> states = new HashMap<>();

        public void save(TeamState state) {
            states.put(state.runId(), state);
        }

        public TeamState load(String runId) {
            return states.get(runId);
        }
    }

    /** One file per team run: {@code <folder>/<runId>.team.json}. */
    final class OnDisk implements TeamStates {
        private final Path folder;

        public OnDisk(Path folder) {
            this.folder = folder;
        }

        private Path file(String runId) {
            if (!runId.matches("[A-Za-z0-9._-]+")) {
                throw new IllegalArgumentException("run id may only have letters, digits, dot, dash and underscore");
            }
            return folder.resolve(runId + ".team.json");
        }

        public void save(TeamState s) {
            try {
                Files.createDirectories(folder);
                Files.writeString(file(s.runId()), toJson(s));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        public TeamState load(String runId) {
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

    static String toJson(TeamState s) {
        StringBuilder sb = new StringBuilder("{\"runId\":").append(JsonRpc.quote(s.runId()))
                .append(",\"tenant\":").append(JsonRpc.quote(s.tenant()))
                .append(",\"question\":").append(JsonRpc.quote(s.question())).append(",\"steps\":[");
        for (int i = 0; i < s.steps().size(); i++) {
            Plan.Step st = s.steps().get(i);
            sb.append(i == 0 ? "" : ",").append("{\"specialist\":").append(JsonRpc.quote(st.specialist()))
                    .append(",\"task\":").append(JsonRpc.quote(st.task())).append("}");
        }
        sb.append("],\"results\":[");
        for (int i = 0; i < s.results().size(); i++) {
            sb.append(i == 0 ? "" : ",").append(JsonRpc.quote(s.results().get(i)));
        }
        return sb.append("]}").toString();
    }

    static TeamState fromJson(String json) {
        Map<?, ?> root = (Map<?, ?>) MiniJson.parse(json);
        List<Plan.Step> steps = new ArrayList<>();
        for (Object o : (List<?>) root.get("steps")) {
            Map<?, ?> m = (Map<?, ?>) o;
            steps.add(new Plan.Step((String) m.get("specialist"), (String) m.get("task")));
        }
        List<String> results = new ArrayList<>();
        for (Object o : (List<?>) root.get("results")) {
            results.add((String) o);
        }
        return new TeamState((String) root.get("runId"), (String) root.get("tenant"), (String) root.get("question"), steps, results);
    }
}
