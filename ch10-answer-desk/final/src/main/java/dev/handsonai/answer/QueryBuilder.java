package dev.handsonai.answer;

import java.util.List;

/**
 * Chooses the text that is sent to the search. A short follow-up such as "And on the server version?" means
 * nothing alone, so the previous customer question is put in front of it. A cheap trick. A model that rewrites
 * the question is better, and costs one more call.
 */
public final class QueryBuilder {

    /** A question with fewer words than this is treated as a follow-up. */
    static final int SHORT_WORDS = 5;

    private QueryBuilder() {}

    public static String searchText(List<Turn> history, String question) {
        if (question.trim().split("\\s+").length >= SHORT_WORDS) {
            return question;
        }
        for (int i = history.size() - 1; i >= 0; i--) {
            if (history.get(i).role() == Role.USER) {
                return history.get(i).text() + " " + question;
            }
        }
        return question;
    }
}
