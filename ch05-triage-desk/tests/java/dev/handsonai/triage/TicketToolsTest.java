package dev.handsonai.triage;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TicketToolsTest {

    @Test
    void returnsThePlanForAKnownCustomer() {
        TicketTools tools = new TicketTools();

        assertThat(tools.getPlan("c-1003")).contains("Enterprise").contains("payment overdue");
    }

    @Test
    void listsOpenTickets() {
        assertThat(new TicketTools().listOpenTickets("c-1003")).contains("T-502 (urgent)");
        assertThat(new TicketTools().listOpenTickets("c-1002")).isEqualTo("No open tickets for c-1002.");
    }

    @Test
    void answersBadInputWithAMessageInsteadOfAnException() {
        TicketTools tools = new TicketTools();

        assertThat(tools.getPlan("1001")).isEqualTo("Error: customerId must look like c-1234.");
        assertThat(tools.getPlan(null)).startsWith("Error:");
        assertThat(tools.getPlan("c-9999")).isEqualTo("Error: no customer c-9999.");
    }

    @Test
    void keepsAnAuditTrailOfEveryCall() {
        TicketTools tools = new TicketTools();
        tools.getPlan("c-1001");
        tools.listOpenTickets("c-1001");

        assertThat(tools.calls()).containsExactly("getPlan(c-1001)", "listOpenTickets(c-1001)");
    }
}
