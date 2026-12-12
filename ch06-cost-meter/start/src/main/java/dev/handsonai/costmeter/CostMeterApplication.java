package dev.handsonai.costmeter;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * Usage (from the final folder):
 *   ./gradlew bootRun --args="ask acme Why is my invoice wrong?"   one real call, priced and written to the ledger
 *   ./gradlew bootRun --args="simulate acme 20"                    20 pretend calls, to watch the budget stop
 *   ./gradlew bootRun --args="report"                              the table. Add a model name to re-price it.
 */
@SpringBootApplication
public class CostMeterApplication {

    static final String SYSTEM = "You are a concise support assistant. Answer in at most four sentences.";

    public static void main(String[] args) {
        SpringApplication.run(CostMeterApplication.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder builder,
                          @Value("${costmeter.model}") String model,
                          @Value("${costmeter.prices-file}") String pricesFile,
                          @Value("${costmeter.ledger-file}") String ledgerFile,
                          @Value("${costmeter.daily-budget}") BigDecimal dailyBudget,
                          @Value("${costmeter.max-output-tokens}") int maxOutputTokens) {
        return args -> {
            PriceTable prices = PriceTable.load(Path.of(pricesFile));
            Path file = Path.of(ledgerFile);
            Ledger ledger = new Ledger(LedgerFile.load(file));
            Clock clock = Clock.systemUTC();
            BudgetGuard guard = new BudgetGuard(ledger, dailyBudget, clock);

            if (args.length >= 3 && args[0].equals("ask")) {
                String question = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                var chat = new MeteredChat(new SpringAiCompletion(builder.build()), model, prices.priceFor(model),
                        maxOutputTokens, ledger, guard, clock);
                call(chat, ledger, file, args[1], question);
            } else if (args.length == 3 && args[0].equals("simulate")) {
                // A pretend model: 800 tokens in, 300 out, priced like "example-small".
                var chat = new MeteredChat(new SimulatedCompletion(800, 300), "example-small",
                        prices.priceFor("example-small"), maxOutputTokens, ledger, guard, clock);
                for (int i = 1; i <= Integer.parseInt(args[2]); i++) {
                    System.out.print("call " + i + ": ");
                    if (!call(chat, ledger, file, args[1], "Simulated question " + i)) {
                        break;
                    }
                }
            } else if (args.length >= 1 && args[0].equals("report")) {
                System.out.print(Report.render(ledger.entries(), prices, args.length > 1 ? args[1] : null));
            } else {
                System.err.println("Usage: ask <tenant> <question> | simulate <tenant> <calls> | report [price-model]");
            }
        };
    }

    /** One metered call. Returns false if the budget stopped it. */
    private static boolean call(MeteredChat chat, Ledger ledger, Path file, String tenant, String question) throws Exception {
        try {
            MeteredChat.Answer a = chat.ask(tenant, SYSTEM, question);
            LedgerFile.append(file, ledger.entries().getLast());
            System.out.println(a.text());
            System.out.printf("  [%s tokens: %d in, %d out, cost %s USD]%n", a.source(), a.usage().inputTokens(),
                    a.usage().outputTokens(), Report.money(a.cost()));
            return true;
        } catch (BudgetExceededException e) {
            System.out.println(e.getMessage());
            return false;
        }
    }
}
