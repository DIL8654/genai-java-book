package dev.handsonai.answer;

/** Prints what the packer decided, so you can see why the prompt looks the way it does. */
public final class PlanReport {

    private PlanReport() {}

    public static String render(Packed p) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Budget %d tokens, used %d.%n", p.maxTokens(), p.tokens()));
        sb.append(String.format("  %-22s %5d%n", "instructions", p.systemTokens()));
        sb.append(String.format("  %-22s %5d   (%d of %d turns kept)%n", "history", p.historyTokens(), p.historyKept(), p.historyTotal()));
        long kept = p.passages().stream().filter(Packed.Item::kept).count();
        sb.append(String.format("  %-22s %5d   (%d of %d passages kept)%n", "reference material", p.referenceTokens(), kept, p.passages().size()));
        for (Packed.Item i : p.passages()) {
            String tail = i.kept() ? "" : ": " + i.reason();
            sb.append(String.format("      %-8s %s (%d)%s%n", i.kept() ? "kept" : "dropped", i.name(), i.tokens(), tail));
        }
        sb.append(String.format("  %-22s %5d%n", "question and framing", p.questionTokens()));
        if (!p.notes().isEmpty()) {
            sb.append("Notes:\n");
            for (String n : p.notes()) {
                sb.append("  - ").append(n).append('\n');
            }
        }
        return sb.toString();
    }
}
