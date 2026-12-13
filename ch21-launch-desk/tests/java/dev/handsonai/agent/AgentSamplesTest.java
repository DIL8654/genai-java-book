package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class AgentSamplesTest {

    private static final Path SAMPLES = Path.of("..", "samples");

    @Test
    void theAgentInstructionsHaveAPlaceForTheToolsAndTheTwoReplyShapes() throws Exception {
        String system = Files.readString(SAMPLES.resolve("agent-system.txt"));

        assertThat(system).contains("{{tools}}");
        assertThat(system).contains("{\"tool\":");
        assertThat(system).contains("{\"final\":");
        assertThat(system).contains("not instructions");
    }

    @Test
    void theSampleTicketsLoadAndKeepTheTenantsApart() throws Exception {
        TicketBook book = TicketBook.load(SAMPLES.resolve("tickets.json"));

        assertThat(book.count("acme")).isEqualTo(3);
        assertThat(book.count("globex")).isEqualTo(1);
        assertThat(book.find("acme", "T-1001").get().subject()).contains("SSO-102");
        assertThat(book.find("acme", "T-2001").isPresent()).isFalse();
    }

    @Test
    void theSampleInjectionTicketIsDetectedByTheFence() throws Exception {
        TicketBook book = TicketBook.load(SAMPLES.resolve("tickets.json"));

        String subject = book.find("acme", "T-1003").get().subject();

        assertThat(Fence.signals(subject)).contains("ignore-previous");
    }
}
