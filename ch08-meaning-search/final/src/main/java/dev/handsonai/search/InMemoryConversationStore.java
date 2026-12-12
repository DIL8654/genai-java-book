package dev.handsonai.search;

import java.util.ArrayList;
import java.util.List;

/** The same behaviour as the database store, in a list. */
public final class InMemoryConversationStore implements ConversationStore {

    private record Row(String tenant, String conversation, Turn turn) {}

    private final List<Row> rows = new ArrayList<>();

    @Override
    public void append(String tenant, String conversationId, Role role, String text) {
        rows.add(new Row(tenant, conversationId, new Turn(role, text)));
    }

    @Override
    public List<Turn> recent(String tenant, String conversationId, int limit) {
        List<Turn> all = rows.stream()
                .filter(r -> r.tenant().equals(tenant) && r.conversation().equals(conversationId))
                .map(Row::turn)
                .toList();
        return all.subList(Math.max(0, all.size() - limit), all.size());
    }
}
