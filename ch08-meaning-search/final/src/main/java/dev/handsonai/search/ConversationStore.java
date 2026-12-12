package dev.handsonai.search;

import java.util.List;

/** Saves a conversation, so it survives a restart and can be read by any server. Always scoped to a tenant. */
public interface ConversationStore {

    void append(String tenant, String conversationId, Role role, String text);

    /** The newest {@code limit} turns of one conversation, oldest first. */
    List<Turn> recent(String tenant, String conversationId, int limit);
}
