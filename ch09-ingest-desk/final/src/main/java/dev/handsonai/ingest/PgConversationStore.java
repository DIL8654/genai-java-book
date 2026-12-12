package dev.handsonai.ingest;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/** The conversation in a PostgreSQL table. */
public final class PgConversationStore implements ConversationStore {

    private final JdbcTemplate jdbc;

    public PgConversationStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(String tenant, String conversationId, Role role, String text) {
        jdbc.update(Sql.INSERT_MESSAGE, tenant, conversationId, role.name(), text);
    }

    @Override
    public List<Turn> recent(String tenant, String conversationId, int limit) {
        return jdbc.query(Sql.RECENT_MESSAGES,
                (rs, i) -> new Turn(Role.valueOf(rs.getString("role")), rs.getString("body")),
                tenant, conversationId, limit);
    }
}
