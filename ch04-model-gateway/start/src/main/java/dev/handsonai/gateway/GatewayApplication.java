package dev.handsonai.gateway;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Usage (from the final folder):
 * <pre>
 * ./gradlew bootRun --args="ask Why is my invoice wrong?"
 * ./gradlew bootRun --args="ask --chaos=2 Why is my invoice wrong?"
 * ./gradlew bootRun --args="chat --spring.profiles.active=claude"
 * </pre>
 */
@SpringBootApplication
public class GatewayApplication {

    private static final String USAGE = """
            Model Gateway
              ask  <question>   one question, streamed
              chat              a conversation (type 'exit' to stop)
            Options: --chaos=<n>                      fail the first n calls on purpose, to watch the retries
                     --spring.profiles.active=<name>  choose a provider: ollama, openai, claude, gemini
            """;

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    @Bean
    ApplicationRunner run(
            ChatClient.Builder chat,
            @Value("${spring.ai.openai.base-url}") String baseUrl,
            @Value("${spring.ai.openai.chat.options.model}") String model,
            @Value("${spring.ai.openai.api-key:}") String apiKey,
            @Value("${gateway.max-retries}") int maxRetries,
            @Value("${gateway.base-delay}") Duration baseDelay,
            @Value("${gateway.attempt-timeout}") Duration attemptTimeout,
            @Value("${gateway.first-token-timeout}") Duration firstTokenTimeout) {
        return args -> {
            List<String> words = args.getNonOptionArgs();
            if (words.isEmpty()) {
                System.err.println(USAGE);
                return;
            }
            ProviderCheck.validate(baseUrl, model, apiKey);

            ModelPort port = new SpringAiPort(chat.build());
            int chaos = chaosOption(args);
            if (chaos > 0) {
                port = new FlakyPort(port, chaos);
            }
            Gateway gateway = new Gateway(port, new Gateway.Options(
                    maxRetries, baseDelay, attemptTimeout, firstTokenTimeout,
                    message -> System.err.println("  [" + message + "]")));

            // Chat models remember nothing. We keep the history and send all of it every time.
            List<Turn> history = new ArrayList<>();
            history.add(Turn.system("You are a concise assistant for a help desk. Answer in at most three sentences."));

            System.out.println("[" + model + " at " + baseUrl + "]");
            switch (words.get(0)) {
                case "ask" -> {
                    if (words.size() < 2) {
                        System.err.println(USAGE);
                        return;
                    }
                    turn(gateway, history, String.join(" ", words.subList(1, words.size())));
                }
                case "chat" -> {
                    Scanner in = new Scanner(System.in);
                    while (true) {
                        System.out.print("\nyou> ");
                        if (!in.hasNextLine()) {
                            return;
                        }
                        String line = in.nextLine();
                        if (line.isBlank() || line.equalsIgnoreCase("exit")) {
                            return;
                        }
                        turn(gateway, history, line);
                        // This is the whole point of "stateless": the next call sends all of this again.
                        System.out.println("[next call sends " + history.size() + " messages, "
                                + history.stream().mapToInt(t -> t.text().length()).sum() + " characters]");
                    }
                }
                default -> System.err.println(USAGE);
            }
        };
    }

    private static void turn(Gateway gateway, List<Turn> history, String userText) {
        history.add(Turn.user(userText));
        StringBuilder reply = new StringBuilder();
        gateway.stream(history)
                .doOnNext(token -> {
                    System.out.print(token); // print each piece as soon as it arrives
                    reply.append(token);
                })
                .blockLast();
        System.out.println();
        history.add(Turn.assistant(reply.toString()));
    }

    private static int chaosOption(ApplicationArguments args) {
        List<String> values = args.getOptionValues("chaos");
        return values == null || values.isEmpty() ? 0 : Integer.parseInt(values.get(0));
    }
}
