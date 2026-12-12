package dev.handsonai.context;

import java.util.List;

/** Summarises with a model. The summary is model output built from customer text, so treat it as untrusted too. */
public final class ModelSummarizer implements Summarizer {

    static final String PROMPT = "You summarise support conversations in at most 80 words. "
            + "Keep names, numbers, decisions and open questions. Add nothing new. Write only the summary.";

    private final Chat chat;

    public ModelSummarizer(Chat chat) {
        this.chat = chat;
    }

    @Override
    public String summarize(String previousSummary, List<Turn> older) {
        StringBuilder sb = new StringBuilder();
        if (!previousSummary.isBlank()) {
            sb.append("Earlier summary:\n").append(previousSummary).append("\n\n");
        }
        sb.append("New messages:\n");
        for (Turn t : older) {
            sb.append(t.role() == Role.USER ? "Customer: " : "Assistant: ").append(t.text()).append('\n');
        }
        return chat.complete(List.of(new Turn(Role.SYSTEM, PROMPT), new Turn(Role.USER, sb.toString()))).strip();
    }
}
