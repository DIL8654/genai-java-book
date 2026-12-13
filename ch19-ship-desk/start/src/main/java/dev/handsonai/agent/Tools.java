package dev.handsonai.agent;

import java.util.List;
import java.util.Map;

/** The three tools of this chapter. Each is a few lines, because the safety is in the loop, not in the tool. */
public final class Tools {

    private Tools() {}

    private static String need(Map<String, String> args, String name) {
        String v = args.get(name);
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException("missing argument \"" + name + "\"");
        }
        return v;
    }

    /** Answers a product question from the knowledge base: chapter 10's whole answer flow, used as one tool. */
    public static Tool askKb(AnswerFlow flow) {
        return new Tool() {
            public String name() { return "ask_kb"; }
            public String description() { return "Answers a question about how the product works, from the knowledge base, with sources."; }
            public List<String> params() { return List.of("question"); }
            public boolean needsApproval() { return false; }
            public String run(Map<String, String> args, ToolContext ctx) {
                AnswerFlow.Answer a = flow.ask(ctx.tenant(), "agent-" + ctx.runId(), need(args, "question"));
                if (a.status() == AnswerFlow.Status.NOT_FOUND) {
                    return AnswerFlow.NOT_FOUND_TEXT;
                }
                String files = a.cited().stream().map(s -> s.hit().chunk().source()).distinct().toList().toString();
                return a.text() + (a.status() == AnswerFlow.Status.UNCITED ? "\n(Warning: this answer cites no source.)" : "\nSources: " + files);
            }
        };
    }

    /** Reads one ticket of the signed-in tenant. Read only, so no approval. */
    public static Tool lookupTicket(TicketBook book) {
        return new Tool() {
            public String name() { return "lookup_ticket"; }
            public String description() { return "Shows the subject and status of one support ticket, by its id such as T-1001."; }
            public List<String> params() { return List.of("id"); }
            public boolean needsApproval() { return false; }
            public String run(Map<String, String> args, ToolContext ctx) {
                String id = need(args, "id");
                return book.find(ctx.tenant(), id)
                        .map(t -> t.id() + ": " + t.subject() + " (status: " + t.status() + ")")
                        .orElse("No ticket " + id + " for this customer.");
            }
        };
    }

    /** Opens a new ticket. It changes something, so a person must approve it. */
    public static Tool createTicket(TicketBook book) {
        return new Tool() {
            public String name() { return "create_ticket"; }
            public String description() { return "Opens a new support ticket with a short subject."; }
            public List<String> params() { return List.of("subject"); }
            public boolean needsApproval() { return true; }
            public String run(Map<String, String> args, ToolContext ctx) {
                TicketBook.Ticket t = book.create(ctx.tenant(), need(args, "subject"));
                return "Created " + t.id() + ": " + t.subject() + " (status: " + t.status() + ")";
            }
        };
    }
}
