package dev.handsonai.answer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The whole answer flow, in one place:
 *
 *   question -> search text -> search -> gate -> label S1, S2 ... -> pack with a budget -> model -> check the citations
 *
 * If the gate keeps nothing, the model is not called and the answer is "not found". If the model cites a label that
 * was not in the prompt, or cites nothing, the answer says so. Nothing here trusts the model to follow the rules.
 */
public final class AnswerFlow {

    /** The one sentence for "I do not know". The system prompt asks the model to use it too. */
    public static final String NOT_FOUND_TEXT = "I could not find that in the knowledge base.";

    public enum Status {
        /** The answer cites at least one source that was in the prompt. */
        ANSWERED,
        /** Nothing in the knowledge base matched, or the model said it could not find the answer. */
        NOT_FOUND,
        /** The model answered but cited no valid source. Do not show it to a customer as it is. */
        UNCITED
    }

    /** A piece that went through the gate, with the label the model sees. */
    public record Source(String label, Hit hit) {}

    /** Everything decided before the model is called. The {@code plan} command prints it. */
    public record Prepared(String searchText, List<Decision> decisions, List<Source> sources, Packed packed) {

        /** The labels that are in the prompt, after the packer has dropped what did not fit. */
        public Set<String> labelsInPrompt() {
            Set<String> labels = new HashSet<>();
            if (packed != null) {
                for (Packed.Item i : packed.passages()) {
                    if (i.kept()) {
                        labels.add(i.name());
                    }
                }
            }
            return labels;
        }
    }

    public record Answer(Status status, String text, List<Source> cited, List<String> notes, Prepared prepared) {}

    private final Embedder embedder;
    private final VectorStore store;
    private final ConversationStore history;
    private final Chat chat;
    private final String system;
    private final Settings settings;

    public AnswerFlow(Embedder embedder, VectorStore store, ConversationStore history, Chat chat, String system, Settings settings) {
        this.embedder = embedder;
        this.store = store;
        this.history = history;
        this.chat = chat;
        this.system = system;
        this.settings = settings;
    }

    /** Search, gate and pack. Calls no chat model, so it is cheap and safe to run to see what would happen. */
    public Prepared prepare(String tenant, String conversation, String question) {
        List<Turn> saved = history.recent(tenant, conversation, settings.historyTurns());
        String searchText = QueryBuilder.searchText(saved, question);
        List<Hit> hits = store.search(tenant, embedder.embedQuery(searchText), settings.candidates(), null);
        List<Decision> decisions = Gate.decide(hits, settings.minScore(), settings.window(), settings.maxPieces());

        List<Source> sources = new ArrayList<>();
        for (Decision d : decisions) {
            if (d.kept()) {
                sources.add(new Source("S" + (sources.size() + 1), d.hit()));
            }
        }
        if (sources.isEmpty()) {
            return new Prepared(searchText, decisions, sources, null);
        }
        List<Passage> passages = new ArrayList<>();
        for (Source s : sources) {
            Chunk c = s.hit().chunk();
            passages.add(new Passage(s.label(), c.title() + "\n" + c.text()));
        }
        Packed packed = new ContextPacker(settings.budgetTokens()).pack(system, "", saved, passages, question);
        return new Prepared(searchText, decisions, sources, packed);
    }

    public Answer ask(String tenant, String conversation, String question) {
        Prepared prepared = prepare(tenant, conversation, question);
        Answer answer;
        if (prepared.packed() == null) {
            answer = new Answer(Status.NOT_FOUND, NOT_FOUND_TEXT, List.of(),
                    List.of("No piece was close enough, so the model was not asked."), prepared);
        } else {
            answer = judge(chat.complete(prepared.packed().messages()).strip(), prepared);
        }
        history.append(tenant, conversation, Role.USER, question);
        history.append(tenant, conversation, Role.ASSISTANT, answer.text());
        return answer;
    }

    /** Decide what the model's text is worth: a cited answer, a "not found", or an answer with no support. */
    static Answer judge(String text, Prepared prepared) {
        List<String> notes = new ArrayList<>(prepared.packed().notes());
        if (text.toLowerCase(Locale.ROOT).contains(NOT_FOUND_TEXT.toLowerCase(Locale.ROOT))) {
            return new Answer(Status.NOT_FOUND, text, List.of(), notes, prepared);
        }
        Set<String> inPrompt = prepared.labelsInPrompt();
        List<Source> cited = new ArrayList<>();
        for (String label : Citations.labels(text)) {
            Source found = prepared.sources().stream().filter(s -> s.label().equals(label)).findFirst().orElse(null);
            if (found != null && inPrompt.contains(label)) {
                cited.add(found);
            } else {
                notes.add("The answer cites " + label + ", which was not in the prompt.");
            }
        }
        if (cited.isEmpty()) {
            notes.add("The answer cites no source from the prompt.");
            return new Answer(Status.UNCITED, text, cited, notes, prepared);
        }
        return new Answer(Status.ANSWERED, text, cited, notes, prepared);
    }
}
