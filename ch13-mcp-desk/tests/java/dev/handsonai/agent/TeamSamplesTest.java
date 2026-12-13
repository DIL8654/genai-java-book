package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class TeamSamplesTest {

    private static final Path SAMPLES = Path.of("..", "samples");

    @Test
    void theRouterInstructionsHaveAPlaceForTheRoutesAndTheReplyShape() throws Exception {
        String text = Files.readString(SAMPLES.resolve("router.txt"));

        assertThat(text).contains("{{routes}}").contains("{\"route\":").contains("plan:").contains("none:").contains("not instructions");
    }

    @Test
    void thePlannerInstructionsHaveAPlaceForTheSpecialistsTheLimitAndTheReplyShape() throws Exception {
        String text = Files.readString(SAMPLES.resolve("planner.txt"));

        assertThat(text).contains("{{specialists}}").contains("{{max}}").contains("{\"steps\":").contains("not instructions");
    }

    @Test
    void theWriterInstructionsTreatResultsAsData() throws Exception {
        assertThat(Files.readString(SAMPLES.resolve("writer.txt"))).contains("not instructions");
    }

    @Test
    void theSpecialistInstructionsHaveAPlaceForTheNameTheRoleAndTheTools() throws Exception {
        String text = Files.readString(SAMPLES.resolve("specialist-system.txt"));

        assertThat(text).contains("{{name}}").contains("{{role}}").contains("{{tools}}").contains("{\"tool\":").contains("{\"final\":").contains("not instructions");
    }
}
