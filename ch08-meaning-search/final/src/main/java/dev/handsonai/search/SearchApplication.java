package dev.handsonai.search;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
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
 *   ./gradlew bootRun --args="compare I cannot log in to my account"          keyword ranking next to meaning ranking, in memory
 *   ./gradlew bootRun --args="init"                                           create the tables
 *   ./gradlew bootRun --args="index acme"                                     embed the articles for a tenant and store them
 *   ./gradlew bootRun --args="search acme How do I set up SSO?"               the closest pieces for this tenant only
 *   ./gradlew bootRun --args="ask acme chat-1 How do I set up SSO?"           answer, with saved history
 */
@SpringBootApplication
public class SearchApplication {

    public static void main(String[] args) {
        SpringApplication.run(SearchApplication.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder chatBuilder, EmbeddingModel embeddingModel, ObjectProvider<JdbcTemplate> jdbcProvider,
                          @Value("${search.embedder}") String embedderKind,
                          @Value("${search.dimensions}") int dimensions,
                          @Value("${search.document-prefix}") String documentPrefix,
                          @Value("${search.query-prefix}") String queryPrefix,
                          @Value("${search.samples}") String samples,
                          @Value("${search.chunk-chars}") int chunkChars,
                          @Value("${search.top-k}") int topK) {
        return args -> {
            Path dir = Path.of(samples);
            Embedder embedder = embedderKind.equals("toy")
                    ? new ToyEmbedder()
                    : new SpringAiEmbedder(embeddingModel, documentPrefix, queryPrefix, dimensions);

            if (args.length >= 2 && args[0].equals("compare")) {
                compare(String.join(" ", Arrays.copyOfRange(args, 1, args.length)), dir, chunkChars, topK, embedder);
                return;
            }
            JdbcTemplate jdbc = jdbcProvider.getObject();
            PgVectorStore store = new PgVectorStore(jdbc);

            if (args.length == 1 && args[0].equals("init")) {
                store.createSchema(embedder.dimension());
                System.out.println("Tables created for vectors of size " + embedder.dimension() + ".");
            } else if (args.length == 2 && args[0].equals("index")) {
                int n = Indexer.index(args[1], Samples.articles(dir, args[1]), chunkChars, embedder, store);
                System.out.println("Stored " + n + " pieces for " + args[1] + " (" + store.count(args[1]) + " in the database).");
            } else if (args.length >= 3 && args[0].equals("search")) {
                String question = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                printHits(store.search(args[1], embedder.embedQuery(question), topK), true);
            } else if (args.length >= 4 && args[0].equals("ask")) {
                String question = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                ask(args[1], args[2], question, dir, embedder, store, new PgConversationStore(jdbc),
                        new SpringAiChat(chatBuilder.build()), topK);
            } else {
                System.err.println("Usage: compare <question> | init | index <tenant> | search <tenant> <question> | ask <tenant> <conversation> <question>");
            }
        };
    }

    /** Index the shared articles in memory, then rank them two ways. Needs no database. */
    private static void compare(String question, Path dir, int chunkChars, int k, Embedder embedder) throws Exception {
        Map<String, String> articles = Samples.articles(dir, "none");
        InMemoryVectorStore store = new InMemoryVectorStore();
        List<Chunk> all = new ArrayList<>();
        for (var a : articles.entrySet()) {
            all.addAll(Chunker.split(a.getKey(), a.getValue(), chunkChars));
        }
        for (Chunk c : all) {
            store.upsert("none", c, embedder.embedDocument(c.embeddingInput()));
        }
        System.out.println("Question: " + question);
        System.out.println("Keyword ranking (counts shared words):");
        printHits(KeywordRank.rank(question, all, k), false);
        System.out.println("Meaning ranking (compares vectors):");
        printHits(store.search("none", embedder.embedQuery(question), k), true);
    }

    private static void ask(String tenant, String conversation, String question, Path dir, Embedder embedder,
                            VectorStore store, ConversationStore history, Chat chat, int k) throws Exception {
        List<Hit> hits = store.search(tenant, embedder.embedQuery(question), k);
        List<Turn> saved = history.recent(tenant, conversation, 6);
        String answer = chat.complete(PromptBuilder.build(Samples.system(dir), saved, hits, question));
        history.append(tenant, conversation, Role.USER, question);
        history.append(tenant, conversation, Role.ASSISTANT, answer);
        System.out.println(answer);
        System.out.println("  [history turns used: " + saved.size() + "]");
        System.out.println("  Sources:");
        printHits(hits, true);
    }

    private static void printHits(List<Hit> hits, boolean decimals) {
        if (hits.isEmpty()) {
            System.out.println("  (nothing found)");
        }
        int i = 1;
        for (Hit h : hits) {
            String score = decimals ? String.format("%.3f", h.score()) : String.valueOf((int) h.score());
            System.out.printf("  %d. %s#%d  %s  (score %s)%n", i++, h.chunk().source(), h.chunk().index(), h.chunk().title(), score);
        }
    }
}
