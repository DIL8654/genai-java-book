package dev.handsonai.ingest;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Usage (from the final folder; the database commands need `docker compose up -d postgres` from chapter 2):
 *   ./gradlew bootRun --args="chunks ../samples/inbox/export-limits.md"      show how one file is cut (no database, no model)
 *   ./gradlew bootRun --args="init"                                          create the tables
 *   ./gradlew bootRun --args="ingest acme"                                   bring the index in line with the inbox folders
 *   ./gradlew bootRun --args="search acme How do I reset a password?"        the closest pieces for this tenant only
 *   ./gradlew bootRun --args="search acme product=onprem How do I reset a password?"   only pieces for that product
 *   ./gradlew bootRun --args="ask acme chat-1 How long do you keep tickets?" answer, with saved history
 */
@SpringBootApplication
public class IngestApplication {

    public static void main(String[] args) {
        SpringApplication.run(IngestApplication.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder chatBuilder, EmbeddingModel embeddingModel, ObjectProvider<JdbcTemplate> jdbcProvider,
                          @Value("${search.embedder}") String embedderKind,
                          @Value("${spring.ai.openai.embedding.options.model}") String embedModel,
                          @Value("${search.dimensions}") int dimensions,
                          @Value("${search.document-prefix}") String documentPrefix,
                          @Value("${search.query-prefix}") String queryPrefix,
                          @Value("${search.samples}") String samples,
                          @Value("${search.chunk-chars}") int chunkChars,
                          @Value("${search.overlap-chars}") int overlapChars,
                          @Value("${search.top-k}") int topK) {
        return args -> {
            Path dir = Path.of(samples);
            if (args.length == 2 && args[0].equals("chunks")) {
                showChunks(Path.of(args[1]), chunkChars, overlapChars);
                return;
            }
            Embedder embedder = embedderKind.equals("toy")
                    ? new ToyEmbedder()
                    : new SpringAiEmbedder(embeddingModel, documentPrefix, queryPrefix, dimensions);
            JdbcTemplate jdbc = jdbcProvider.getObject();
            PgVectorStore store = new PgVectorStore(jdbc);

            if (args.length == 1 && args[0].equals("init")) {
                store.createSchema(embedder.dimension());
                System.out.println("Tables created for vectors of size " + embedder.dimension() + ".");
            } else if (args.length == 2 && args[0].equals("ingest")) {
                String recipe = embedderKind + ":" + embedModel + ";chars=" + chunkChars + ";overlap=" + overlapChars;
                List<Doc> docs = new java.util.ArrayList<>();
                for (Path file : Loaders.files(dir, args[1])) {
                    docs.add(Loaders.load(file));
                }
                printReport(args[1], Ingest.run(args[1], docs, recipe, chunkChars, overlapChars, embedder, store), store);
            } else if (args.length >= 3 && args[0].equals("search")) {
                String[] rest = Arrays.copyOfRange(args, 2, args.length);
                String product = null;
                if (rest[0].startsWith("product=")) {
                    product = rest[0].substring("product=".length());
                    rest = Arrays.copyOfRange(rest, 1, rest.length);
                }
                printHits(store.search(args[1], embedder.embedQuery(String.join(" ", rest)), topK, product));
            } else if (args.length >= 4 && args[0].equals("ask")) {
                String question = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                ask(args[1], args[2], question, dir, embedder, store, new PgConversationStore(jdbc),
                        new SpringAiChat(chatBuilder.build()), topK);
            } else {
                System.err.println("Usage: chunks <file> | init | ingest <tenant> | search <tenant> [product=NAME] <question> | ask <tenant> <conversation> <question>");
            }
        };
    }

    /** Load one file and print its pieces. Needs no database and no model. */
    private static void showChunks(Path file, int chunkChars, int overlapChars) throws Exception {
        Doc doc = Loaders.load(file);
        List<Chunk> chunks = Chunker.split(doc.source(), doc.sections(), chunkChars, overlapChars);
        System.out.println(doc.source() + ": " + doc.sections().size() + " sections, " + chunks.size() + " pieces (up to "
                + chunkChars + " characters, overlap " + overlapChars + ")");
        for (Chunk c : chunks) {
            String flat = c.text().replaceAll("\\s+", " ");
            System.out.printf("  #%d  [%s]  %s  (%d chars)%n      %s%s%n", c.index(), c.product(), c.title(), c.text().length(),
                    flat.length() > 70 ? flat.substring(0, 70) : flat, flat.length() > 70 ? "..." : "");
        }
    }

    private static void printReport(String tenant, Ingest.Report r, VectorStore store) {
        System.out.println("Ingest for " + tenant + ":");
        System.out.println("  added     " + r.added().size() + "  " + r.added());
        System.out.println("  updated   " + r.updated().size() + "  " + r.updated());
        System.out.println("  unchanged " + r.unchanged().size());
        System.out.println("  removed   " + r.removed().size() + "  " + r.removed());
        System.out.println("  " + store.count(tenant) + " pieces in the database for " + tenant + ".");
    }

    private static void ask(String tenant, String conversation, String question, Path dir, Embedder embedder,
                            VectorStore store, ConversationStore history, Chat chat, int k) throws Exception {
        List<Hit> hits = store.search(tenant, embedder.embedQuery(question), k, null);
        List<Turn> saved = history.recent(tenant, conversation, 6);
        String answer = chat.complete(PromptBuilder.build(Loaders.system(dir), saved, hits, question));
        history.append(tenant, conversation, Role.USER, question);
        history.append(tenant, conversation, Role.ASSISTANT, answer);
        System.out.println(answer);
        System.out.println("  [history turns used: " + saved.size() + "]");
        System.out.println("  Sources:");
        printHits(hits);
    }

    private static void printHits(List<Hit> hits) {
        if (hits.isEmpty()) {
            System.out.println("  (nothing found)");
        }
        int i = 1;
        for (Hit h : hits) {
            System.out.printf("  %d. %s#%d  [%s]  %s  (score %.3f)%n", i++, h.chunk().source(), h.chunk().index(),
                    h.chunk().product(), h.chunk().title(), h.score());
        }
    }
}
