package dev.handsonai.answer;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Vectors in PostgreSQL with the pgvector extension. */
public final class PgVectorStore implements VectorStore {

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public PgVectorStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(Objects.requireNonNull(jdbc.getDataSource())));
    }

    /** Creates the tables for vectors of the given size. This drops and recreates the chunks and sources tables. */
    public void createSchema(int dimension) {
        for (String statement : Sql.schema(dimension).split(";\\s*\\n")) {
            if (!statement.isBlank()) {
                jdbc.execute(statement);
            }
        }
    }

    @Override
    public Optional<String> hashOf(String tenant, String source) {
        return jdbc.query(Sql.SOURCE_HASH, (rs, i) -> rs.getString("hash"), tenant, source).stream().findFirst();
    }

    @Override
    public void replaceSource(String tenant, String source, String hash, List<Piece> pieces) {
        // One transaction: either the new pieces replace the old ones, or nothing changes.
        tx.executeWithoutResult(status -> {
            jdbc.update(Sql.DELETE_SOURCE_CHUNKS, tenant, source);
            for (Piece p : pieces) {
                Chunk c = p.chunk();
                jdbc.update(Sql.INSERT_CHUNK, tenant, source, c.index(), c.title(), c.text(), c.product(),
                        Vectors.toLiteral(p.vector()));
            }
            jdbc.update(Sql.UPSERT_SOURCE, tenant, source, hash, pieces.size());
        });
    }

    @Override
    public void deleteSource(String tenant, String source) {
        tx.executeWithoutResult(status -> {
            jdbc.update(Sql.DELETE_SOURCE_CHUNKS, tenant, source);
            jdbc.update(Sql.DELETE_SOURCE, tenant, source);
        });
    }

    @Override
    public List<String> sources(String tenant) {
        return jdbc.query(Sql.LIST_SOURCES, (rs, i) -> rs.getString("source"), tenant);
    }

    @Override
    public List<Hit> search(String tenant, float[] query, int k, String product) {
        String literal = Vectors.toLiteral(query);
        return jdbc.query(Sql.SEARCH,
                (rs, i) -> new Hit(new Chunk(rs.getString("source"), rs.getInt("chunk_index"),
                        rs.getString("title"), rs.getString("body"), rs.getString("product")), rs.getDouble("score")),
                literal, tenant, product, product, literal, k);
    }

    @Override
    public int count(String tenant) {
        Integer n = jdbc.queryForObject(Sql.COUNT_CHUNKS, Integer.class, tenant);
        return n == null ? 0 : n;
    }
}
