package dev.handsonai.search;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/** Vectors in PostgreSQL with the pgvector extension. */
public final class PgVectorStore implements VectorStore {

    private final JdbcTemplate jdbc;

    public PgVectorStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Creates the tables for vectors of the given size. This drops and recreates the chunks table. */
    public void createSchema(int dimension) {
        for (String statement : Sql.schema(dimension).split(";\\s*\\n")) {
            if (!statement.isBlank()) {
                jdbc.execute(statement);
            }
        }
    }

    @Override
    public void upsert(String tenant, Chunk c, float[] vector) {
        jdbc.update(Sql.UPSERT_CHUNK, tenant, c.source(), c.index(), c.title(), c.text(), Vectors.toLiteral(vector));
    }

    @Override
    public List<Hit> search(String tenant, float[] query, int k) {
        String literal = Vectors.toLiteral(query);
        return jdbc.query(Sql.SEARCH,
                (rs, i) -> new Hit(new Chunk(rs.getString("source"), rs.getInt("chunk_index"),
                        rs.getString("title"), rs.getString("body")), rs.getDouble("score")),
                literal, tenant, literal, k);
    }

    @Override
    public int count(String tenant) {
        Integer n = jdbc.queryForObject(Sql.COUNT_CHUNKS, Integer.class, tenant);
        return n == null ? 0 : n;
    }
}
