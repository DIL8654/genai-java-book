package dev.handsonai.tokenlab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Usage (from the final folder):
 * <pre>
 * ./gradlew bootRun --args="tokens ../samples/languages.txt"
 * ./gradlew bootRun --args="similar ../samples/tickets.txt I cannot log in"
 * ./gradlew bootRun --args="usage Why is my invoice wrong?"
 * </pre>
 */
@SpringBootApplication
public class TokenLabApplication {

    private static final String USAGE = """
            Token Lab
              tokens  <text | file>          show how text is split into tokens
              similar <corpus-file> <query>  rank the lines of a file by closeness in meaning
              usage   <text>                 compare our token estimate with the model's own count
            """;

    public static void main(String[] args) {
        SpringApplication.run(TokenLabApplication.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder chat, EmbeddingModel embeddings) {
        return args -> {
            if (args.length < 2) {
                System.err.println(USAGE);
                return;
            }
            String command = args[0];
            String[] rest = Arrays.copyOfRange(args, 1, args.length);

            switch (command) {
                case "tokens" -> {
                    // One line per input line, so you can compare English, Norwegian, code and JSON.
                    for (String line : inputLines(rest)) {
                        List<String> pieces = Tokens.pieces(line);
                        System.out.println(TokenReport.pieces(pieces));
                        System.out.println("  " + TokenReport.summary(line, pieces.size()) + "\n");
                    }
                }
                case "similar" -> {
                    if (rest.length < 2 || !Files.exists(Path.of(rest[0]))) {
                        System.err.println(USAGE);
                        return;
                    }
                    List<String> corpus = readLines(Path.of(rest[0]));
                    String query = String.join(" ", Arrays.copyOfRange(rest, 1, rest.length));

                    // One call embeds the query and every line. Each result is a list of numbers.
                    List<String> all = new ArrayList<>();
                    all.add(query);
                    all.addAll(corpus);
                    List<float[]> vectors = embeddings.embed(all);

                    List<Candidate> candidates = new ArrayList<>();
                    for (int i = 0; i < corpus.size(); i++) {
                        candidates.add(new Candidate(corpus.get(i), vectors.get(i + 1)));
                    }
                    System.out.printf("Query: %s   (%d numbers per vector)%n%n", query, vectors.get(0).length);
                    for (Match m : Similarity.rank(vectors.get(0), candidates, 5)) {
                        System.out.printf("  %.3f  %s%n", m.score(), m.text());
                    }
                }
                case "usage" -> {
                    String text = String.join(" ", rest);
                    // Ask for one reply. We only want the numbers the model reports.
                    ChatResponse response = chat.build().prompt().user(text).call().chatResponse();
                    var usage = response.getMetadata().getUsage();
                    System.out.println(TokenReport.compare(Tokens.pieces(text).size(), usage.getPromptTokens()));
                    System.out.println("output tokens reported: " + usage.getCompletionTokens());
                }
                default -> System.err.println(USAGE);
            }
        };
    }

    /** If the only argument is a file, use its non-empty lines. Otherwise treat the arguments as one line. */
    private static List<String> inputLines(String[] input) throws IOException {
        if (input.length == 1 && Files.exists(Path.of(input[0]))) {
            return readLines(Path.of(input[0]));
        }
        return List.of(String.join(" ", input));
    }

    private static List<String> readLines(Path file) throws IOException {
        return Files.readAllLines(file).stream().filter(l -> !l.isBlank()).toList();
    }
}
