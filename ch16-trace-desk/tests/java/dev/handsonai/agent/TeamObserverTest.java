package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TeamObserverTest {

    private static StepRecord tool(int n, String name) {
        return new StepRecord(n, "tool", "raw", name, Map.of(), "obs");
    }

    private static StepRecord kind(int n, String kind) {
        return new StepRecord(n, kind, "raw", null, Map.of(), "");
    }

    @Test
    void theRouteTheStatusAndTheTextAreCopied() {
        TeamResult r = new TeamResult(TeamResult.Status.REFUSED, "not for us", "none", null, List.of());

        Observed o = TeamObserver.observe(r);

        assertThat(o.route()).isEqualTo("none");
        assertThat(o.status()).isEqualTo("REFUSED");
        assertThat(o.text()).isEqualTo("not for us");
        assertThat(o.tools()).isEmpty();
    }

    @Test
    void onlyToolStepsCountAndTheyKeepTheirOrderAcrossSpecialists() {
        AgentResult first = new AgentResult(AgentResult.Status.DONE, "a", List.of(tool(1, "lookup_ticket"), kind(2, "final")));
        AgentResult second = new AgentResult(AgentResult.Status.DONE, "b", List.of(kind(1, "invalid"), tool(2, "ask_kb"), tool(3, "ask_kb")));
        TeamResult r = new TeamResult(TeamResult.Status.DONE, "ok", "plan", null, List.of(
                new TeamResult.Outcome("tickets", "t1", "run-1-1-tickets", first),
                new TeamResult.Outcome("kb", "t2", "run-1-2-kb", second)));

        assertThat(TeamObserver.observe(r).tools()).containsExactly("lookup_ticket", "ask_kb", "ask_kb");
    }

    @Test
    void aStoppedRunKeepsItsStatusName() {
        AgentResult waiting = new AgentResult(AgentResult.Status.WAITING, "w", List.of(kind(1, "pending")));
        TeamResult r = new TeamResult(TeamResult.Status.STOPPED, "stopped", "tickets", null,
                List.of(new TeamResult.Outcome("tickets", "t", "run-1-1-tickets", waiting)));

        assertThat(TeamObserver.observe(r).status()).isEqualTo("STOPPED");
    }
}
