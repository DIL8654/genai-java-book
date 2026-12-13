package dev.handsonai.answer;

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
                DROP TABLE IF EXISTS helpdesk.sources;
                CREATE TABLE helpdesk.sources (
                    tenant      text        NOT NULL,
                    source      text        NOT NULL,
                    hash        text        NOT NULL,
                    chunk_count int         NOT NULL,
                    updated_at  timestamptz NOT NULL DEFAULT now(),
                    PRIMARY KEY (tenant, source)
                );
                CREATE TABLE helpdesk.chunks (
                    id          bigserial PRIMARY KEY,
                    tenant      text    NOT NULL,
                    source      text    NOT NULL,
                    chunk_index int     NOT NULL,
                    title       text    NOT NULL,
                    body        text    NOT NULL,
                    product     text    NOT NULL DEFAULT 'general',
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

    public static final String SOURCE_HASH = "SELECT hash FROM helpdesk.sources WHERE tenant = ? AND source = ?";

    public static final String LIST_SOURCES = "SELECT source FROM helpdesk.sources WHERE tenant = ? ORDER BY source";

    public static final String DELETE_SOURCE_CHUNKS = "DELETE FROM helpdesk.chunks WHERE tenant = ? AND source = ?";

    public static final String DELETE_SOURCE = "DELETE FROM helpdesk.sources WHERE tenant = ? AND source = ?";

    /** A plain insert: the old pieces of the source were deleted just before, in the same transaction. */
    public static final String INSERT_CHUNK = """
            INSERT INTO helpdesk.chunks (tenant, source, chunk_index, title, body, product, embedding)
            VALUES (?, ?, ?, ?, ?, ?, ?::vector)
            """;

    public static final String UPSERT_SOURCE = """
            INSERT INTO helpdesk.sources (tenant, source, hash, chunk_count)
            VALUES (?, ?, ?, ?)
            ON CONFLICT (tenant, source)
            DO UPDATE SET hash = EXCLUDED.hash, chunk_count = EXCLUDED.chunk_count, updated_at = now()
            """;

    /**
     * The tenant filter is in the same query as the ranking. It is never applied afterwards.
     * The product filter is optional: a null product matches everything. "general" pieces match every product.
     */
    public static final String SEARCH = """
            SELECT source, chunk_index, title, body, product, 1 - (embedding <=> ?::vector) AS score
            FROM helpdesk.chunks
            WHERE tenant = ?
              AND (?::text IS NULL OR product IN (?, 'general'))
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
