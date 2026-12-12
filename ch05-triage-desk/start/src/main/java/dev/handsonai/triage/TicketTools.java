package dev.handsonai.triage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * The tools the model may ask for. Both only READ, and both work on made-up data.
 * A tool is ordinary code. The model sees only its name and its description.
 * Bad input returns a message, not an exception, so the model can fix its request.
 */
public final class TicketTools {

    record Customer(String name, String plan, int seats, String status, String renews) {}

    record Ticket(String id, String title, String priority) {}

    private static final Pattern CUSTOMER_ID = Pattern.compile("c-\\d{4}");

    private static final Map<String, Customer> CUSTOMERS = Map.of(
            "c-1001", new Customer("Fjordline Oslo AS", "Business", 25, "active", "2027-01-15"),
            "c-1002", new Customer("Nordlys Bakery", "Starter", 3, "active", "2027-03-01"),
            "c-1003", new Customer("Havn Logistics", "Enterprise", 400, "payment overdue", "2026-12-31"));

    private static final Map<String, List<Ticket>> OPEN_TICKETS = Map.of(
            "c-1001", List.of(new Ticket("T-501", "SSO login loop", "high")),
            "c-1003", List.of(
                    new Ticket("T-488", "Invoice 2214 does not match order", "normal"),
                    new Ticket("T-502", "API timeouts since Monday", "urgent")));

    private final List<String> calls = new ArrayList<>();

    /** Every call the model made, in order, for the audit trail and for tests. */
    public List<String> calls() {
        return List.copyOf(calls);
    }

    @Tool(description = "Look up a customer's plan, seats and account status. Input: a customer id like c-1001.")
    public String getPlan(@ToolParam(description = "Customer id, like c-1001") String customerId) {
        calls.add("getPlan(" + customerId + ")");
        String problem = check(customerId);
        if (problem != null) {
            return problem;
        }
        Customer c = CUSTOMERS.get(customerId);
        return c.name() + ": " + c.plan() + " plan, " + c.seats() + " seats, status " + c.status()
                + ", renews " + c.renews() + ".";
    }

    @Tool(description = "List a customer's open support tickets with their priority. Input: a customer id like c-1001.")
    public String listOpenTickets(@ToolParam(description = "Customer id, like c-1001") String customerId) {
        calls.add("listOpenTickets(" + customerId + ")");
        String problem = check(customerId);
        if (problem != null) {
            return problem;
        }
        List<Ticket> open = OPEN_TICKETS.getOrDefault(customerId, List.of());
        if (open.isEmpty()) {
            return "No open tickets for " + customerId + ".";
        }
        StringBuilder out = new StringBuilder();
        for (Ticket t : open) {
            out.append(t.id()).append(" (").append(t.priority()).append("): ").append(t.title()).append('\n');
        }
        return out.toString().strip();
    }

    private static String check(String customerId) {
        if (customerId == null || !CUSTOMER_ID.matcher(customerId).matches()) {
            return "Error: customerId must look like c-1234.";
        }
        return CUSTOMERS.containsKey(customerId) ? null : "Error: no customer " + customerId + ".";
    }
}
