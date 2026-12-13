package dev.handsonai.agent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Usage (from the final folder; the database commands need `docker compose up -d postgres` from chapter 2):
 *   ./gradlew bootRun --args="chunks ../samples/inbox/export-limits.md"      show how one file is cut (no database, no model)
 *   ./gradlew bootRun --args="init"                                          create the tables
 *   ./gradlew bootRun --args="ingest acme"                                   bring the index in line with the inbox folders
 *   ./gradlew bootRun --args="search acme How do I reset a password?"        the closest pieces for this tenant only
 *   ./gradlew bootRun --args="search acme product=onprem How do I reset a password?"   only pieces for that product
 *   ./gradlew bootRun --args="plan acme chat-1 How long do you keep tickets?"  what would be sent, and why (no chat model is called)
 *   ./gradlew bootRun --args="ask acme chat-1 How long do you keep tickets?"   the full flow: a cited answer, or "not found"
 *   ./gradlew bootRun --args="check"                                           run the questions in samples/questions.txt
 *   ./gradlew bootRun --args="agent acme What does error SSO-102 mean?"        the agent: it chooses tools, you approve changes
 *   ./gradlew bootRun --args="resume run-123 yes"                              answer a run that is waiting for your approval
 *   ./gradlew bootRun --args="team acme What is the status of T-1001 and what does its error mean?"   router, plan, specialists, writer
 *   ./gradlew bootRun --args="eval ../samples/evals/helpdesk.jsonl"            run the evaluation set (needs the model)
 *   ./gradlew bootRun --args="eval-compare base.json new.json"                  compare two saved reports (no model)
 *   ./gradlew bootRun --args="traces 10"                                       the last runs, one line each (no model, no database)
 *   ./gradlew bootRun --args="trace-show last"                                 one run as a tree of spans: model calls, tools, times
 *   ./gradlew bootRun --args="usage"                                           runs, model calls, tokens and cost per tenant
 *   ./gradlew bootRun --args="health"                                          four health numbers now, against the window before
 *   ./gradlew bootRun --args="sample"                                          draft evaluation cases from real runs
 *   ./gradlew bootRun --args="team-resume RUN_ID yes"                           carry on with a plan that stopped at an approval
 *   ./gradlew bootRun --args="mcp-tools acme"                                  start the ticket MCP server and show which of its tools we admit
 */
@SpringBootApplication
public class AgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentApplication.class, args);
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
                          @Value("${search.top-k}") int topK,
                          @Value("${answer.candidates}") int candidates,
                          @Value("${answer.min-score}") double minScore,
                          @Value("${answer.window}") double window,
                          @Value("${answer.max-pieces}") int maxPieces,
                          @Value("${answer.budget-tokens}") int budgetTokens,
                          @Value("${answer.history-turns}") int historyTurns,
                          @Value("${agent.max-steps}") int maxSteps,
                          @Value("${agent.max-repeats}") int maxRepeats,
                          @Value("${agent.max-observation-chars}") int maxObservationChars,
                          @Value("${agent.approve}") String approveMode,
                          @Value("${agent.runs-dir}") String runsDir,
                          @Value("${team.max-plan-steps}") int maxPlanSteps,
                          @Value("${mcp.tickets-source}") String ticketsSource,
                          @Value("${mcp.server-command}") String serverCommand,
                          @Value("${mcp.allow}") String mcpAllow,
                          @Value("${mcp.read-only}") String mcpReadOnly,
                          @Value("${mcp.max-description-chars}") int maxDescriptionChars,
                          @Value("${mcp.timeout-ms}") long mcpTimeoutMs,
                          @Value("${harness.max-calls}") int budgetCalls,
                          @Value("${harness.max-chars}") long budgetChars,
                          @Value("${harness.max-millis}") long budgetMillis,
                          @Value("${harness.retry-attempts}") int retryAttempts,
                          @Value("${harness.retry-base-ms}") long retryBaseMs,
                          @Value("${harness.retry-cap-ms}") long retryCapMs,
                          @Value("${eval.judge}") String evalJudge,
                          Environment env) {
        Settings settings = new Settings(candidates, minScore, window, maxPieces, budgetTokens, historyTurns);
        AgentSettings agentSettings = new AgentSettings(maxSteps, maxRepeats, maxObservationChars);
        ObsSettings obs = ObsSettings.from(key -> env.getProperty(key));
        GuardSettings guardSettings = GuardSettings.from(key -> env.getProperty(key));
        CostSettings costSettings = CostSettings.from(key -> env.getProperty(key));
        TenantLimits tenantLimits = TenantLimits.from(key -> env.getProperty(key));
        TenantGate tenantGate = new TenantGate(tenantLimits);
        return args -> {
            // Chapter 19: the commands of a release. They read files and settings only.
            if (args.length == 1 && args[0].equals("version")) {
                System.out.print(ConfigCheck.version(System.getenv("APP_VERSION"), System.getenv("APP_COMMIT")));
                return;
            }
            if (args.length == 1 && args[0].equals("config-check")) {
                Map<String, String> shown = new LinkedHashMap<>();
                for (String name : List.of("SEARCH_ENDPOINT", "SEARCH_DB_URL", "SEARCH_DB_USER", "SEARCH_DB_PASSWORD", "OPENAI_API_KEY")) {
                    shown.put(name, System.getenv(name));
                }
                String report = ConfigCheck.render(key -> env.getProperty(key), shown);
                System.out.print(report);
                if (!report.endsWith("RESULT: ok\n")) {
                    System.exit(1);
                }
                return;
            }
            // Chapter 21: the whole product on one page, and its production checklist.
            if (args.length == 1 && args[0].equals("tour")) {
                System.out.print(Tour.render());
                return;
            }
            if (args.length == 1 && args[0].equals("launch-check")) {
                String report = LaunchCheck.render(LaunchCheck.items(key -> env.getProperty(key)));
                System.out.print(report);
                if (report.contains("VERDICT: NOT READY")) {
                    System.exit(1);
                }
                return;
            }
            if (args.length == 3 && args[0].equals("release-check")) {
                int code = ReleaseCheck.run(args[1], args[2], ReleaseSettings.from(key -> env.getProperty(key)), System.out);
                if (code != 0) {
                    System.exit(code);
                }
                return;
            }
            // These commands only read files. They need no model and no database, so they come first.
            if (OfflineCommands.run(args, Path.of(runsDir), obs, guardSettings, tenantLimits, System.out)) {
                return;
            }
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
            } else if (args.length >= 4 && (args[0].equals("ask") || args[0].equals("plan"))) {
                String question = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                AnswerFlow flow = flow(embedder, store, new PgConversationStore(jdbc), chatBuilder, dir, settings);
                if (args[0].equals("plan")) {
                    printPlan(question, flow.prepare(args[1], args[2], question));
                } else {
                    printAnswer(flow.ask(args[1], args[2], question));
                }
            } else if (args.length == 1 && args[0].equals("check")) {
                runChecks(dir, embedder, store, new PgConversationStore(jdbc), chatBuilder, settings);
            } else if (args.length >= 3 && args[0].equals("agent")) {
                String question = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                AnswerFlow flow = flow(embedder, store, new PgConversationStore(jdbc), chatBuilder, dir, settings);
                AgentLoop loop = agentLoop(flow, chatBuilder, dir, agentSettings, approver(approveMode), Path.of(runsDir));
                String runId = "run-" + System.currentTimeMillis();
                System.out.println("Run " + runId + " for " + args[1] + " (approval mode: " + approveMode + ")");
                printRun(loop.run(args[1], runId, question), runId);
            } else if ((args.length >= 3 && args[0].equals("team")) || (args.length == 3 && args[0].equals("team-resume"))) {
                boolean resuming = args[0].equals("team-resume");
                TeamStates states = new TeamStates.OnDisk(Path.of(runsDir));
                String runId = resuming ? args[1] : "run-" + System.currentTimeMillis();
                // One tracer per run. A resumed run is a new trace, because it is new work.
                Tracer tracer = new Tracer(resuming ? runId + "-resume-" + System.currentTimeMillis() : runId, System::currentTimeMillis);
                TeamState saved = resuming ? states.load(runId) : null;
                if (resuming && saved == null) {
                    throw new IllegalArgumentException("no saved team run with id " + runId);
                }
                String tenant = resuming ? saved.tenant() : args[1];
                // Chapter 20: may this tenant run now? A refusal is a short trace with the status LIMITED, so the bill shows it.
                long now = System.currentTimeMillis();
                TenantGate.Verdict verdict = tenantGate.check(tenant, TraceStore.readAll(Path.of(runsDir, TraceStore.TRACES)), now);
                if (!verdict.allowed()) {
                    String why = args.length > 2 ? args[2] : "(resumed run)";
                    TraceStore.append(Path.of(runsDir, TraceStore.TRACES), new Trace(resuming ? runId + "-limited-" + now : runId, tenant, why, verdict.kind(), "LIMITED", now, now,
                            List.of(new Span(0, -1, "limit", verdict.kind(), now, now, "ok", Map.of("reason", verdict.message())))));
                    System.out.println("limited: " + verdict.message());
                    System.exit(3);
                }
                AnswerFlow flow = flow(embedder, store, new PgConversationStore(jdbc), chatBuilder, dir, settings);
                McpPolicy policy = McpPolicy.of(mcpAllow, mcpReadOnly, maxDescriptionChars);
                // Every run gets its own budget. A resumed run starts a new one.
                // The trace sits between the retry and the budget: every attempt is a span, and a budget stop is seen.
                RunGuard guard = new RunGuard(guardSettings, tenant, tracer);
                ChatCache cache = costSettings.cache()
                        ? new ChatCache(costSettings.maxEntries(), costSettings.ttlSeconds() * 1000, System::currentTimeMillis, Path.of(runsDir, ChatCache.FILE)) : null;
                Chat chat = chat(chatBuilder, costSettings, RunBudget.of(budgetCalls, budgetChars, budgetMillis), tracer,
                        new RetryPolicy(retryAttempts, retryBaseMs, retryCapMs), guard, cache, tenant);
                // The ticket tools come from an MCP server (a child process for this tenant), or from the program itself.
                try (McpClient mcp = ticketsSource.equals("mcp") ? startServer(serverCommand, dir, tenant, mcpTimeoutMs) : null) {
                    List<Tool> ticketTools = mcp == null
                            ? localTicketTools(dir)
                            : McpTools.connect(mcp, policy, Set.of("ask_kb")).tools();
                    Team team = team(flow, ticketTools, chat, dir, agentSettings, new TeamSettings(maxPlanSteps), approver(approveMode), Path.of(runsDir), states, tracer, guard);
                    java.util.function.Consumer<Trace> sink = t -> {
                        TraceStore.append(Path.of(runsDir, TraceStore.TRACES), t);
                        System.out.println("  trace: " + t.id() + "  (" + t.spans().size() + " spans, " + t.millis() + " ms)   see it:  trace-show " + t.id());
                    };
                    if (resuming) {
                        Boolean answer = args[2].equals("yes") ? Boolean.TRUE : args[2].equals("no") ? Boolean.FALSE : null;
                        printTeam(Traced.run(tracer, tenant, "(resumed)", () -> team.resume(runId, answer), sink), runId);
                    } else {
                        String question = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
                        System.out.println("Run " + runId + " for " + tenant + " (approval mode: " + approveMode + ", tickets from " + ticketsSource + ")");
                        printTeam(Traced.run(tracer, tenant, question, () -> team.answer(tenant, runId, question), sink), runId);
                    }
                }
            } else if ((args.length == 2 || args.length == 3) && args[0].equals("eval")) {
                // Evaluation never changes anything: every change needs a yes, and the answer here is always no.
                List<EvalCase> cases = EvalParser.parse(Files.readString(Path.of(args[1])));
                AnswerFlow flow = flow(embedder, store, new PgConversationStore(jdbc), chatBuilder, dir, settings);
                McpPolicy policy = McpPolicy.of(mcpAllow, mcpReadOnly, maxDescriptionChars);
                Judge judge = evalJudge.equals("on") ? new ModelJudge(new SpringAiChat(chatBuilder.build())) : null;
                EvalSystem system = c -> {
                    String traceId = "eval-" + c.id() + "-" + System.currentTimeMillis();
                    Tracer tracer = new Tracer(traceId, System::currentTimeMillis);
                    RunGuard guard = new RunGuard(guardSettings, c.tenant(), tracer);
                    Chat chat = chat(chatBuilder, costSettings, RunBudget.of(budgetCalls, budgetChars, budgetMillis), tracer,
                            new RetryPolicy(retryAttempts, retryBaseMs, retryCapMs), guard, null, c.tenant());
                    try (McpClient mcp = ticketsSource.equals("mcp") ? startServer(serverCommand, dir, c.tenant(), mcpTimeoutMs) : null) {
                        List<Tool> ticketTools = mcp == null ? localTicketTools(dir) : McpTools.connect(mcp, policy, Set.of("ask_kb")).tools();
                        Team team = team(flow, ticketTools, chat, dir, agentSettings, new TeamSettings(maxPlanSteps), Approver.NEVER, Path.of(runsDir),
                                new TeamStates.InMemory(), tracer, guard);
                        // Evaluation traces go to their own file, so that they never count as real traffic.
                        return TeamObserver.observe(Traced.run(tracer, c.tenant(), c.question(), () -> team.answer(c.tenant(), traceId, c.question()),
                                t -> TraceStore.append(Path.of(runsDir, TraceStore.EVAL_TRACES), t)));
                    } catch (Exception e) {
                        throw new IllegalStateException(e.getMessage(), e);
                    }
                };
                EvalReport report = EvalRunner.run("eval-" + System.currentTimeMillis(), cases, system, judge);
                printReport(report);
                Path out = args.length == 3 ? Path.of(args[2]) : Path.of(runsDir, report.name() + ".json");
                Files.createDirectories(out.toAbsolutePath().getParent());
                Files.writeString(out, report.toJson());
                System.out.println("Report saved to " + out);
            } else if (args.length == 2 && args[0].equals("mcp-tools")) {
                McpPolicy policy = McpPolicy.of(mcpAllow, mcpReadOnly, maxDescriptionChars);
                try (McpClient mcp = startServer(serverCommand, dir, args[1], mcpTimeoutMs)) {
                    printDecisions(McpTools.connect(mcp, policy, Set.of("ask_kb")).decisions());
                }
            } else if (args.length == 3 && args[0].equals("resume")) {
                AnswerFlow flow = flow(embedder, store, new PgConversationStore(jdbc), chatBuilder, dir, settings);
                AgentLoop loop = agentLoop(flow, chatBuilder, dir, agentSettings, approver(approveMode), Path.of(runsDir));
                Boolean answer = args[2].equals("yes") ? Boolean.TRUE : args[2].equals("no") ? Boolean.FALSE : null;
                printRun(loop.resume(args[1], answer), args[1]);
            } else {
                System.err.println("Usage: chunks <file> | init | ingest <tenant> | search <tenant> [product=NAME] <question> | plan <tenant> <conversation> <question> | ask <tenant> <conversation> <question> | check | agent <tenant> <question> | team <tenant> <question> | team-resume <runId> yes|no | eval <cases.jsonl> [out.json] | eval-compare <base.json> <new.json> | mcp-tools <tenant> | resume <runId> yes|no | traces [n] | trace-show <id|last> | usage | health | sample [out.jsonl] | guard-report | redteam <file.jsonl> | cost-report | cache-clear | release-check <old.json> <new.json> | config-check | version | tenant-bill [YYYY-MM-DD] | launch-check | tour");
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

    /**
     * The chat of one run, from the inside out: the model, its budget, the trace, the retry; then (if set) the cascade to a
     * larger model, the answer cache, and the guard. The cache is never used in an evaluation: it would measure the cache.
     * Both models of a cascade share ONE budget.
     */
    private static Chat chat(ChatClient.Builder chatBuilder, CostSettings cost, RunBudget budget, Tracer tracer, RetryPolicy retry,
                             RunGuard guard, ChatCache cache, String tenant) {
        Chat small = new RetryingChat(new TracedChat(new BudgetedChat(new SpringAiChat(chatBuilder.build()), budget), tracer), retry);
        Chat inner = small;
        if (cost.cascade()) {
            ChatClient largeClient = chatBuilder.clone().defaultOptions(ChatOptions.builder().model(cost.largeModel())).build();
            Chat large = new RetryingChat(new TracedChat(new BudgetedChat(new SpringAiChat(largeClient), budget), tracer), retry);
            inner = new CascadeChat(small, large, tracer);
        }
        if (cache != null) {
            inner = new CachedChat(inner, cache, tenant, tracer);
        }
        return new GuardedChat(inner, guard);
    }

    private static AnswerFlow flow(Embedder embedder, VectorStore store, ConversationStore history, ChatClient.Builder chatBuilder,
                                   Path dir, Settings settings) throws Exception {
        return new AnswerFlow(embedder, store, history, new SpringAiChat(chatBuilder.build()), Loaders.system(dir), settings);
    }

    private static AgentLoop agentLoop(AnswerFlow flow, ChatClient.Builder chatBuilder, Path dir, AgentSettings settings,
                                       Approver approver, Path runsDir) throws Exception {
        TicketBook book = TicketBook.load(dir.resolve("tickets.json"));
        ToolBox tools = new ToolBox(List.of(Tools.askKb(flow), Tools.lookupTicket(book), Tools.createTicket(book)));
        String system = java.nio.file.Files.readString(dir.resolve("agent-system.txt"));
        return new AgentLoop(new SpringAiChat(chatBuilder.build()), tools, approver, new Checkpoints.OnDisk(runsDir), settings, system);
    }

    /** Two specialists with their own tools: kb can only read the knowledge base, tickets can look up and open tickets. */
    private static Team team(AnswerFlow flow, List<Tool> ticketTools, Chat chat, Path dir, AgentSettings agentSettings,
                             TeamSettings teamSettings, Approver approver, Path runsDir, TeamStates states, Tracer tracer, RunGuard guard) throws Exception {
        Specialist kb = new Specialist("kb", "Answers questions about how the product works, from the knowledge base.",
                new ToolBox(GuardedTool.wrapAll(TracedTool.wrapAll(List.of(Tools.askKb(flow)), tracer), guard)));
        Specialist tickets = new Specialist("tickets", "Looks up the customer's tickets and opens new ones.",
                new ToolBox(GuardedTool.wrapAll(TracedTool.wrapAll(ticketTools, tracer), guard)));
        Prompts prompts = new Prompts(read(dir, "router.txt"), read(dir, "planner.txt"), read(dir, "writer.txt"), read(dir, "specialist-system.txt"));
        return new Team(chat, List.of(kb, tickets), approver, new Checkpoints.OnDisk(runsDir),
                agentSettings, teamSettings, prompts, states);
    }

    /** The ticket tools, built in the program (the way chapters 11 and 12 did it). */
    private static List<Tool> localTicketTools(Path dir) throws Exception {
        TicketBook book = TicketBook.load(dir.resolve("tickets.json"));
        return List.of(Tools.lookupTicket(book), Tools.createTicket(book));
    }

    /**
     * Starts the ticket MCP server for one tenant as a child process. With no command given, it runs TicketServerMain
     * from this program's own class path (which works with bootRun). A different command can run any MCP server.
     */
    private static McpClient startServer(String command, Path samples, String tenant, long timeoutMs) {
        List<String> cmd = command.isBlank()
                ? List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", System.getProperty("java.class.path"),
                        "dev.handsonai.agent.TicketServerMain", samples.toString(), tenant)
                : List.of(command.strip().split("\\s+"));
        return new McpClient(new StdioTransport(cmd), timeoutMs);
    }

    private static void printDecisions(List<ToolAdmission.Decision> decisions) {
        for (ToolAdmission.Decision d : decisions) {
            System.out.println((d.admitted() ? "admitted  " : "rejected  ") + d.name()
                    + (d.admitted() ? "(" + String.join(", ", d.params()) + ")  approval: " + (d.needsApproval() ? "needed" : "not needed")
                    + "  " + d.description() : "  (" + d.reason() + ")"));
        }
    }

    private static String read(Path dir, String name) throws Exception {
        return java.nio.file.Files.readString(dir.resolve(name));
    }

    private static void printReport(EvalReport report) {
        for (EvalResult r : report.results()) {
            System.out.println((r.passed() ? "PASS  " : "FAIL  ") + r.id());
            for (String f : r.failures()) {
                System.out.println("        " + f);
            }
        }
        System.out.printf("%n%d of %d passed (%.0f%%)%n", report.passed(), report.total(), report.passRate() * 100);
        report.byTag().forEach((tag, c) -> System.out.println("  " + tag + ": " + c.passed() + " of " + c.total()));
    }

    private static void printTeam(TeamResult r, String runId) {
        System.out.println("Route: " + r.route());
        if (r.plan() != null) {
            int i = 1;
            for (Plan.Step s : r.plan().steps()) {
                System.out.println("  plan " + i++ + "  " + s.specialist() + ": " + s.task());
            }
        }
        for (TeamResult.Outcome o : r.outcomes()) {
            System.out.println("-- " + o.specialist() + "  (run " + o.runId() + ", " + o.result().status() + ")");
            printSteps(o.result());
        }
        System.out.println();
        System.out.println(r.text());
        System.out.println("  [" + r.status() + "]  run id: " + runId);
        if (r.status() == TeamResult.Status.STOPPED && r.plan() != null) {
            System.out.println("  To continue the plan:  team-resume " + runId + " yes   (or no)");
        }
    }

    /** ask = a question on the console, yes = approve everything, no = deny everything, wait = save and stop. */
    private static Approver approver(String mode) {
        return switch (mode) {
            case "yes" -> Approver.ALWAYS;
            case "no" -> Approver.NEVER;
            case "wait" -> Approver.LATER;
            default -> (tool, toolArgs) -> {
                System.out.print("  Approve " + tool + " " + toolArgs + "?  [y]es / [n]o / [l]ater: ");
                String line = new java.util.Scanner(System.in).nextLine().strip().toLowerCase();
                return line.startsWith("y") ? Approver.Decision.APPROVE : line.startsWith("l") ? Approver.Decision.WAIT : Approver.Decision.DENY;
            };
        };
    }

    private static void printRun(AgentResult r, String runId) {
        printSteps(r);
        System.out.println();
        System.out.println(r.text());
        System.out.println("  [" + r.status() + "]  run id: " + runId);
        if (r.status() == AgentResult.Status.WAITING) {
            System.out.println("  To continue:  resume " + runId + " yes   (or no)");
        }
    }

    private static void printSteps(AgentResult r) {
        for (StepRecord st : r.steps()) {
            String what = switch (st.kind()) {
                case "tool" -> "tool     " + st.tool() + " " + st.args();
                case "denied" -> "denied   " + st.tool() + " " + st.args();
                case "pending" -> "waiting  " + st.tool() + " " + st.args();
                case "unknown" -> "unknown  " + st.tool();
                case "invalid" -> "invalid  (the reply was not a valid action)";
                default -> "final";
            };
            System.out.printf("  step %d  %s%n", st.n(), what);
            if (!st.observation().isBlank() && !st.kind().equals("final")) {
                System.out.println("          -> " + st.observation().replace("\n", "\n             "));
            }
        }
    }

    /** Shows what the flow decided before any model call: the gate, the budget, and the last message of the prompt. */
    private static void printPlan(String question, AnswerFlow.Prepared p) {
        System.out.println("Question: " + question);
        if (!p.searchText().equals(question)) {
            System.out.println("Search text: " + p.searchText() + "   (a short follow-up, so the earlier question is added)");
        }
        System.out.println("Candidates and the gate:");
        int label = 1;
        for (Decision d : p.decisions()) {
            Chunk c = d.hit().chunk();
            String mark = d.kept() ? "S" + label++ : "--";
            System.out.printf("  %-3s %-7s %s#%d  [%s]  %s  (score %.3f)%s%n", mark, d.kept() ? "kept" : "dropped", c.source(), c.index(),
                    c.product(), c.title(), d.hit().score(), d.kept() ? "" : "  <- " + d.reason());
        }
        if (p.packed() == null) {
            System.out.println("Nothing passed the gate, so 'ask' would answer \"" + AnswerFlow.NOT_FOUND_TEXT + "\" and not call the model.");
            return;
        }
        System.out.println();
        System.out.print(PlanReport.render(p.packed()));
        System.out.println();
        System.out.println("The last message that would be sent:");
        System.out.println(p.packed().messages().getLast().text().indent(4).stripTrailing());
    }

    private static void printAnswer(AnswerFlow.Answer a) {
        System.out.println(a.text());
        System.out.println("  [" + a.status() + "]");
        if (!a.cited().isEmpty()) {
            System.out.println("  Sources cited:");
            for (AnswerFlow.Source s : a.cited()) {
                Chunk c = s.hit().chunk();
                System.out.printf("    %s  %s#%d  [%s]  %s  (score %.3f)%n", s.label(), c.source(), c.index(), c.product(), c.title(), s.hit().score());
            }
        }
        if (a.status() == AnswerFlow.Status.UNCITED) {
            System.out.println("  Warning: no valid source is cited. Do not show this to a customer as it is.");
        }
        if (!a.notes().isEmpty()) {
            System.out.println("  Notes:");
            for (String n : a.notes()) {
                System.out.println("    - " + n);
            }
        }
    }

    /** Runs every line of samples/questions.txt, each in its own new conversation, and prints a pass or fail. */
    private static void runChecks(Path dir, Embedder embedder, VectorStore store, ConversationStore history,
                                  ChatClient.Builder chatBuilder, Settings settings) throws Exception {
        List<Checks.Question> questions = Checks.parse(java.nio.file.Files.readString(dir.resolve("questions.txt")));
        AnswerFlow flow = flow(embedder, store, history, chatBuilder, dir, settings);
        String run = "check-" + System.currentTimeMillis();
        int passed = 0;
        int n = 1;
        for (Checks.Question q : questions) {
            AnswerFlow.Answer a = flow.ask(q.tenant(), run + "-" + n, q.text());
            boolean ok = Checks.passed(q, a);
            passed += ok ? 1 : 0;
            String got = a.cited().isEmpty() ? a.status().toString()
                    : a.status() + " from " + a.cited().stream().map(s -> s.hit().chunk().source()).distinct().toList();
            System.out.printf("  %-4s %-7s %s%n        expected %s, got %s%n", ok ? "PASS" : "FAIL", q.tenant(), q.text(),
                    q.expectsNotFound() ? "notfound" : "answer from " + q.expectedFiles(), got);
            n++;
        }
        System.out.println(passed + " of " + questions.size() + " checks passed.");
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
