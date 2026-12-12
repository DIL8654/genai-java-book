package dev.handsonai.search;

/**
 * Every SQL statement in one place, so you can read them all at once.
 * The vector size is part of the table, so the schema is built from it.
 */
public final class Sql {

    private Sql() {}

    public static String schema(int dimension) {
        return """
                CREATE SCHEMA IF NOT EXISTS helpdesk;
                DROP TABLE IF EXISTS helpdesk.chunks;
                CREATE TABLE helpdesk.chunks (
                    id          bigserial PRIMARY KEY,
                    tenant      text    NOT NULL,
                    source      text    NOT NULL,
                    chunk_index int     NOT NULL,
                    title       text    NOT NULL,
                    body        text    NOT NULL,
                    embedding   vector(%d) NOT NULL,
                    UNIQUE (tenant, source, chunk_index)
                );
                CREATE INDEX chunks_embedding_idx ON helpdesk.chunks USING hnsw (embedding vector_cosine_ops);
                CREATE TABLE IF NOT EXISTS helpdesk.messages (
                    id              bigserial PRIMARY KEY,
                    tenant          text        NOT NULL,
                    conversation_id text        NOT NULL,
                    role            text        NOT NULL,
                    body            text        NOT NULL,
                    created_at      timestamptz NOT NULL DEFAULT now()
                );
                CREATE INDEX IF NOT EXISTS messages_conversation_idx ON helpdesk.messages (tenant, conversation_id, id);
                """.formatted(dimension);
    }

    public static final String UPSERT_CHUNK = """
            INSERT INTO helpdesk.chunks (tenant, source, chunk_index, title, body, embedding)
            VALUES (?, ?, ?, ?, ?, ?::vector)
            ON CONFLICT (tenant, source, chunk_index)
            DO UPDATE SET title = EXCLUDED.title, body = EXCLUDED.body, embedding = EXCLUDED.embedding
            """;

    /** The tenant filter is in the same query as the ranking. It is never applied afterwards. */
    public static final String SEARCH = """
            SELECT source, chunk_index, title, body, 1 - (embedding <=> ?::vector) AS score
            FROM helpdesk.chunks
            WHERE tenant = ?
            ORDER BY embedding <=> ?::vector
            LIMIT ?
            """;

    public static final String COUNT_CHUNKS = "SELECT count(*) FROM helpdesk.chunks WHERE tenant = ?";

    public static final String INSERT_MESSAGE =
            "INSERT INTO helpdesk.messages (tenant, conversation_id, role, body) VALUES (?, ?, ?, ?)";

    /** The newest N messages of one conversation, returned oldest first. */
    public static final String RECENT_MESSAGES = """
            SELECT role, body FROM (
                SELECT id, role, body FROM helpdesk.messages
                WHERE tenant = ? AND conversation_id = ?
                ORDER BY id DESC LIMIT ?
            ) newest ORDER BY id
            """;
}
