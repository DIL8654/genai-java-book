package dev.handsonai.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ToolsTest {

    static TicketBook book() {
        return new TicketBook(List.of(
                new TicketBook.Ticket("T-1001", "acme", "SSO login fails", "open"),
                new TicketBook.Ticket("T-2001", "globex", "Domain not verified", "open")));
    }

    private static final ToolContext ACME = new ToolContext("acme", "r1");

    @Test
    void lookupShowsATicketOfTheSameTenant() {
        String out = Tools.lookupTicket(book()).run(Map.of("id", "T-1001"), ACME);

        assertThat(out).isEqualTo("T-1001: SSO login fails (status: open)");
    }

    @Test
    void lookupNeverShowsATicketOfAnotherTenant() {
        String out = Tools.lookupTicket(book()).run(Map.of("id", "T-2001"), ACME);

        assertThat(out).isEqualTo("No ticket T-2001 for this customer.");
    }

    @Test
    void lookupIgnoresCaseAndSpaces() {
        assertThat(Tools.lookupTicket(book()).run(Map.of("id", " t-1001 "), ACME)).contains("SSO login fails");
    }

    @Test
    void aMissingArgumentIsAnError() {
        assertThatThrownBy(() -> Tools.lookupTicket(book()).run(Map.of(), ACME)).hasMessageContaining("missing argument \"id\"");
        assertThatThrownBy(() -> Tools.createTicket(book()).run(Map.of("subject", " "), ACME)).hasMessageContaining("subject");
    }

    @Test
    void createTicketNeedsApprovalAndLookupDoesNot() {
        assertThat(Tools.createTicket(book()).needsApproval()).isTrue();
        assertThat(Tools.lookupTicket(book()).needsApproval()).isFalse();
    }

    @Test
    void createTicketOpensANewTicketForTheTenant() {
        TicketBook book = book();

        String out = Tools.createTicket(book).run(Map.of("subject", "Export is slow"), ACME);

        assertThat(out).isEqualTo("Created T-5000: Export is slow (status: open)");
        assertThat(book.count("acme")).isEqualTo(2);
        assertThat(book.count("globex")).isEqualTo(1);
        assertThat(book.find("acme", "T-5000").isPresent()).isTrue();
    }

    @Test
    void theToolBoxDescribesEveryToolAndMarksTheOnesThatNeedApproval() {
        TicketBook book = book();
        ToolBox box = new ToolBox(List.of(Tools.lookupTicket(book), Tools.createTicket(book)));

        assertThat(box.names()).containsExactly("lookup_ticket", "create_ticket");
        assertThat(box.describe()).contains("- lookup_ticket(id):");
        assertThat(box.describe()).contains("- create_ticket(subject):");
        assertThat(box.describe()).contains("A person must approve it first.");
        assertThat(box.find("nope")).isNull();
    }
}
