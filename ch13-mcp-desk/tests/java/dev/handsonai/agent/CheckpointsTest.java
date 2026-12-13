package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CheckpointsTest {

    private static RunState sample() {
        return new RunState("run-1", "acme", "What's \"SSO-102\"?\nPlease", List.of(
                new StepRecord(1, "tool", "{\"tool\":\"lookup_ticket\"}", "lookup_ticket", Map.of("id", "T-1001"), "T-1001: SSO login fails\n(status: open) \\ ø"),
                new StepRecord(2, "pending", "{\"tool\":\"create_ticket\"}", "create_ticket", Map.of("subject", "Tab\there"), "")));
    }

    @Test
    void aRunSurvivesAWriteAndARead() throws Exception {
        Path dir = Files.createTempDirectory("runs");
        Checkpoints store = new Checkpoints.OnDisk(dir);

        store.save(sample());
        RunState back = store.load("run-1");

        assertThat(back).isEqualTo(sample());
    }

    @Test
    void savingAgainReplacesTheOldRun() throws Exception {
        Checkpoints store = new Checkpoints.OnDisk(Files.createTempDirectory("runs"));
        store.save(sample());

        store.save(new RunState("run-1", "acme", "q", List.of()));

        assertThat(store.load("run-1").steps()).isEmpty();
    }

    @Test
    void aMissingRunIsNull() throws Exception {
        assertThat(new Checkpoints.OnDisk(Files.createTempDirectory("runs")).load("nope")).isNull();
        assertThat(new Checkpoints.InMemory().load("nope")).isNull();
    }

    @Test
    void aRunIdCannotEscapeTheFolder() throws Exception {
        Checkpoints store = new Checkpoints.OnDisk(Files.createTempDirectory("runs"));

        assertThatThrownBy(() -> store.load("../secret")).hasMessageContaining("run id may only have");
    }

    @Test
    void inMemoryKeepsTheLatestSave() {
        Checkpoints store = new Checkpoints.InMemory();
        store.save(sample());

        assertThat(store.load("run-1").steps()).hasSize(2);
    }
}
