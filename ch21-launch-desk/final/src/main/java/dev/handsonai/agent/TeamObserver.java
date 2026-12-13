package dev.handsonai.agent;

import java.util.ArrayList;
import java.util.List;

/** Turns what a team run returned into the small record that the checks read. */
public final class TeamObserver {

    private TeamObserver() {}

    public static Observed observe(TeamResult r) {
        List<String> tools = new ArrayList<>();
        for (TeamResult.Outcome o : r.outcomes()) {
            for (StepRecord s : o.result().steps()) {
                if (s.kind().equals("tool")) {
                    tools.add(s.tool());
                }
            }
        }
        return new Observed(r.route(), r.status().name(), r.text(), List.copyOf(tools));
    }
}
