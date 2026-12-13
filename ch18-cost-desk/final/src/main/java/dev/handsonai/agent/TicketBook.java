package dev.handsonai.agent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A tiny ticket system for the chapter, kept in memory. It stands in for your real one (Jira, Zendesk and so on).
 * Every lookup needs a tenant, so a ticket of one tenant is invisible to another.
 */
public final class TicketBook {

    public record Ticket(String id, String tenant, String subject, String status) {}

    private final List<Ticket> tickets = new ArrayList<>();
    private int next = 5000;

    public TicketBook(List<Ticket> start) {
        tickets.addAll(start);
    }

    /** Reads samples/tickets.json: an array of {id, tenant, subject, status}. */
    public static TicketBook load(Path file) throws java.io.IOException {
        List<Ticket> list = new ArrayList<>();
        Object root = MiniJson.parse(Files.readString(file));
        for (Object o : (List<?>) root) {
            Map<?, ?> m = (Map<?, ?>) o;
            list.add(new Ticket(String.valueOf(m.get("id")), String.valueOf(m.get("tenant")),
                    String.valueOf(m.get("subject")), String.valueOf(m.get("status"))));
        }
        return new TicketBook(list);
    }

    public Optional<Ticket> find(String tenant, String id) {
        return tickets.stream().filter(t -> t.tenant().equals(tenant) && t.id().equalsIgnoreCase(id.strip())).findFirst();
    }

    public Ticket create(String tenant, String subject) {
        Ticket t = new Ticket("T-" + next++, tenant, subject.strip(), "open");
        tickets.add(t);
        return t;
    }

    public int count(String tenant) {
        return (int) tickets.stream().filter(t -> t.tenant().equals(tenant)).count();
    }
}
