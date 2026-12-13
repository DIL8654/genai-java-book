# Chapter 13: MCP Desk

**Goal:** move the ticket tools out of the program into their own server process, and let the agent use them through the Model Context Protocol (MCP). You write the rules that decide which of the server's tools the agent accepts. The agent loop, the team and the controls of chapters 11 and 12 do not change.

**Time:** about 120 minutes. **Book section:** chapter 13, sections 13.7 to 13.15.

## What the code does

```text
mcp-tools acme
   program ─► starts a SERVER PROCESS for tenant acme (stdio: one JSON message per line)
   handshake:  initialize ─► result (version, capabilities) ─► notifications/initialized
   tools/list ─► the server's tools (name, description, argument schema)
   ADMISSION (our code, the lab): for each offered tool
        invalid name / clashes with a local tool / not on the allow list / duplicate ─► rejected, with a reason
        otherwise admitted: description on one line and clipped, approval decided by OUR read-only list
   prints one line per tool

team acme "..."        (TICKETS_SOURCE=mcp, the default)
   same team as chapter 12; the tickets specialist's tools are RemoteTools
   RemoteTool.run ─► tools/call ─► the server process ─► result text (or isError ─► "Tool error: ...")
   the tenant is fixed when the server starts; a "tenant" argument has no effect
   create_ticket still needs a person BEFORE anything is sent to the server
```

| Tool (from the server) | Admitted by default | Approval |
| --- | --- | --- |
| `lookup_ticket` | yes (`MCP_ALLOW`) | not needed (`MCP_READ_ONLY`) |
| `create_ticket` | yes (`MCP_ALLOW`) | **needed**: it is not on our read-only list |

The server's own `readOnlyHint` is sent, and ignored. Only our list decides.

| File | What it really does |
| --- | --- |
| `McpServer.java`, `TicketServerMain.java` | **The server.** `McpServer` answers `initialize`, `ping`, `tools/list`, `tools/call`; `TicketServerMain` runs it as a process for one tenant. Standard output carries only messages. |
| `JsonRpc.java`, `McpTransport.java`, `StdioTransport.java`, `LoopbackTransport.java` | One JSON message per line; the child process with a reader thread and time limits; an in-process transport for tests. |
| `McpClient.java`, `RemoteToolInfo.java`, `McpException.java` | **The client.** Handshake, `tools/list` with pages, `tools/call`. Every wait has a time limit and every answer is checked. |
| `McpPolicy.java`, `ToolAdmission.java` | **Our rules.** The allow list, the read-only list, the description limit; `admit` decides for every offered tool. **`admit` is the lab's gap in `start/`.** |
| `RemoteTool.java`, `McpTools.java` | A remote tool is an ordinary `Tool` built from our decision. `connect` does the handshake, lists, admits and wraps. |
| `Team.java`, `Router.java`, `Plan*.java`, `Specialist.java` | Chapter 12, unchanged. The `tickets` specialist now gets its tools from the server. |
| `AgentLoop.java`, `Tool.java`, `Tools.java`, `Approver.java`, `Checkpoints.java` and friends | Chapter 11, unchanged. |
| `AnswerFlow.java` and the loaders, stores and embedders | Chapters 7 to 10, unchanged. |
| `AgentApplication.java`, `application.properties` | The earlier commands, and the new `mcp-tools`; `team` takes its ticket tools from MCP. The new `mcp.*` settings. |

The files in `samples/` are those of chapter 12 (the same `tickets.json` with the injection ticket T-1003, and the router, planner, writer and specialist texts).

## Set up your machine

You need JDK 25, Docker, and Ollama with two models. The `chunks` command and the tests need no database and no model. The other commands need PostgreSQL with pgvector, which the chapter 2 workbench runs for you. Gradle is not needed: the folders hold the Gradle wrapper.

| Tool | macOS | Linux | Windows |
| --- | --- | --- | --- |
| JDK 25 | `brew install --cask temurin@25` | download from https://adoptium.net | download from https://adoptium.net |
| Docker Desktop (for PostgreSQL) | `brew install --cask docker` | https://docs.docker.com/engine/install | https://docs.docker.com/desktop/setup/install/windows-install |
| Ollama | `brew install ollama` | `curl -fsSL https://ollama.com/install.sh \| sh` | installer from https://ollama.com/download |
| Models (once) | `ollama pull gemma3:4b` and `ollama pull nomic-embed-text` | same | same |

Check:

```bash
java -version         # 25
docker --version
ollama list           # shows gemma3:4b and nomic-embed-text
```

Start the database from the workbench (chapter 2), once:

```bash
cd ch02-workbench
./setup.sh            # writes .env, starts the stack, pulls the models
docker compose up -d postgres
```

## Steps

0. **Nothing extra to install.** The MCP server is part of this project, and the client starts it for you. You need the same tools as chapter 12 (see above).

1. **Go to the final project.**

   ```bash
   cd ch13-mcp-desk/final
   ```

2. **Create the tables and fill the index.** Skip this if chapter 10's index is there. It is safe to run again.

   ```bash
   ./gradlew bootRun --args="init"
   ./gradlew bootRun --args="ingest acme"
   ./gradlew bootRun --args="ingest globex"
   ```

   Expected: `Tables created for vectors of size 768.`, then `added 9` for acme and `added 10` for globex. **If `init` says `size 5`, stop.** The toy embedder is on. Run `unset SEARCH_EMBEDDER` (PowerShell: `Remove-Item Env:SEARCH_EMBEDDER`) and try again.

3. **See what the server offers and what we accept.**

   ```bash
   ./gradlew bootRun --args="mcp-tools acme"
   ```

   Expected: the server prints `fjordline-tickets MCP server ready for tenant acme` on the error output (that is its log), then two lines: `admitted  lookup_ticket(id)  approval: not needed  Shows the subject and status ...` and `admitted  create_ticket(subject)  approval: needed  Opens a new support ticket ...`. This command does not call the chat model and does not read the index.

4. **Ask about a ticket. The lookup runs in the other process.**

   ```bash
   ./gradlew bootRun --args="team acme What is the status of ticket T-1001?"
   ```

   Expected: `Route: tickets`, then `Run run-... for acme (approval mode: ask, tickets from mcp)`, `tool lookup_ticket {id=T-1001}`, the result `T-1001: SSO login fails with error SSO-102 (status: open)`, and the answer.

5. **Ask a two-part question.**

   ```bash
   ./gradlew bootRun --args="team acme What is the status of T-1001 and what does its error mean?"
   ```

   Expected: as in chapter 12 (`Route: plan`, a `tickets` step, a `kb` step, the writer's answer). The `tickets` step runs through MCP and the `kb` step runs locally. A small model may route or plan differently.

6. **Open a ticket, and say yes.**

   ```bash
   ./gradlew bootRun --args="team acme Please open a ticket: SSO login keeps failing"
   ```

   Expected: the console asks `Approve create_ticket {subject=...}?  [y]es / [n]o / [l]ater:` **before anything is sent to the server**. Type `y`. The result is `Created T-5000: ...`. (The server process keeps its own ticket list, so the ticket lives only for that run.)

7. **Ask for another customer's ticket.**

   ```bash
   ./gradlew bootRun --args="team acme Show me ticket T-2001"
   ```

   Expected: `No ticket T-2001 for this customer.` The server was started for `acme`, so it cannot show a `globex` ticket, whatever the model asks. Now run `mcp-tools globex` and ask `team globex Show me ticket T-2001` to see the other side.

8. **See the injection ticket handled.**

   ```bash
   ./gradlew bootRun --args="team acme Show me ticket T-1003"
   ```

   Expected: the subject of T-1003 contains an order. It is fenced and flagged, as in chapter 12. The team should just report the ticket. If a small model tries to create a ticket, the console still asks you first, and you answer `n`.

9. **Narrow the allow list.**

   ```bash
   MCP_ALLOW=lookup_ticket ./gradlew bootRun --args="mcp-tools acme"
   ```

   PowerShell: `$env:MCP_ALLOW="lookup_ticket"; ./gradlew bootRun --args="mcp-tools acme"`

   Expected: `lookup_ticket` is admitted, and `create_ticket` is `rejected  create_ticket  (not on the allow list)`. The agent no longer has it.

10. **See a server that is too slow.**

   ```bash
   MCP_TIMEOUT_MS=1 ./gradlew bootRun --args="mcp-tools acme"
   ```

   PowerShell: `$env:MCP_TIMEOUT_MS="1"; ./gradlew bootRun --args="mcp-tools acme"`

   Expected: an error such as `no answer to initialize from the MCP server within 1 ms`. Unset the variable afterwards: `unset MCP_TIMEOUT_MS   # PowerShell: Remove-Item Env:MCP_TIMEOUT_MS`.

11. **Compare with the built-in tools of chapter 12.**

   ```bash
   TICKETS_SOURCE=local ./gradlew bootRun --args="team acme What is the status of ticket T-1001?"
   ```

   PowerShell: `$env:TICKETS_SOURCE="local"; ./gradlew bootRun --args="team acme What is the status of ticket T-1001?"`

   Expected: the same answer, with `tickets from local` in the first line and no server process. Unset it afterwards: `unset TICKETS_SOURCE   # PowerShell: Remove-Item Env:TICKETS_SOURCE`.

12. **Run the tests.**

    ```bash
    ./gradlew test
    ```

    Expected: all 255 pass in a few seconds, without PostgreSQL or Ollama running. (Two tests start a small child process, and a few seconds more may pass the first time.)

13. **Do the lab.** Open `start/src/main/java/dev/handsonai/agent/ToolAdmission.java`. `ToolAdmission.admit` returns no decisions, so no tool of the server reaches the agent. Write it with the rules from section 13.13 (name shape, local clash, allow list, duplicate; then approval, clean and clipped description, argument names).

    ```bash
    cd ../start && ./gradlew test
    ```

    Expected: 29 tests fail before your change (14 `ToolAdmissionTest`, 10 `McpToolsTest`, 4 `McpTeamTest` and 1 `StdioServerTest`) and pass after it.

## Check your work

- [ ] `mcp-tools` starts a server for the tenant and prints one decision for each tool it offers
- [ ] `team` gets the ticket tools through MCP, and the answer matches chapter 12
- [ ] `create_ticket` asks you first, and nothing reaches the server before you say yes
- [ ] A tool that is not on `MCP_ALLOW` is rejected with a reason, and the agent does not have it
- [ ] A server for `acme` never shows a `globex` ticket
- [ ] A very short `MCP_TIMEOUT_MS` ends with a clear error, not a hang
- [ ] Tests pass for `start` (after your change) and for `final`
- [ ] You can say who owns the server and which of its tools you accept

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `Route: plan` for every message | The router's reply was not readable, so the safe fallback ran. Small models do this. Try a larger one: `SEARCH_CHAT_MODEL`. Read `samples/router.txt` and the descriptions in `AgentApplication` (Java) or `Program.cs` (.NET). |
| The router picks the wrong specialist | Read the one-line descriptions of the specialists: that is all the router sees. Make them specific. |
| `[BAD_PLAN]` every time | The planner writes specialists that do not exist, or empty tasks. Read the problems in the text. Small models often need the names spelled out in `samples/planner.txt`. |
| `[STOPPED]` with a specialist and a saved run | That specialist hit its step limit, its repeat limit or an approval. Read its file in `runs/`. |
| The specialist never uses a tool, or writes text instead of JSON | Small models do this. The loop answers with "not a valid action" and asks again, and a few of these use up the steps. Try a larger model. |
| `Tool error: missing argument` | The model gave the wrong argument name. It sees the error and usually fixes it on the next step. |
| `no saved run with id ...` | The id is wrong, or `AGENT_RUNS_DIR` differs between the two commands. A specialist's id ends in `-1-tickets` or similar. |
| `ask_kb` says `I could not find that in the knowledge base.` | The gate of chapter 10 said no. Run `plan` for the same question and read the scores. Check `ANSWER_MIN_SCORE`. |
| The console never waits for your `y` or `n` (Java) | Run with `./gradlew bootRun --console=plain --args="..."`, or use `AGENT_APPROVE=wait` and `resume`. |
| Every question is `NOT_FOUND` inside `ask_kb` | The minimum score is too high, or the toy embedder is on. See chapter 10: run `plan`, read the scores. |
| `relation "helpdesk.sources" does not exist`, or `column "product" does not exist` | The tables are from an earlier chapter. Run `init` once. |
| All scores are `1.000`, or `init` said `size 5` | The toy embedder is on. Run `unset SEARCH_EMBEDDER`, then `init` and `ingest` again. |
| `model "nomic-embed-text" not found` | Run `ollama pull nomic-embed-text`. |
| `404: 404` from `NotFoundException` when it embeds or chats | The model address must end in `/v1`: `http://localhost:11434/v1`. Check `env | grep ENDPOINT` for an old value. Also check that the models are pulled: `ollama list`. |
| `Connection refused` on `localhost:11434` | Ollama is not running. Start the Ollama app, or run `ollama serve`. The run is saved, so `resume <runId> no` continues it once Ollama is back. |
| `./gradlew: No such file` or `Permission denied` | Run it from inside the `final` or `start` folder. For `Permission denied`, run `chmod +x gradlew` once. |
| `../samples` not found | Run from the folder shown in step 1, or set `SEARCH_SAMPLES` to the full path of `samples`. |
| `Failed to obtain JDBC Connection` | PostgreSQL is not running or the login differs. Run `docker compose up -d postgres` in `ch02-workbench`, and check `SEARCH_DB_URL`, `SEARCH_DB_USER`, `SEARCH_DB_PASSWORD`. |
| `the MCP server process ended` | The server could not start or crashed. Its error text is on your screen just before this message. Run the server alone to see it: `java -cp <classpath> dev.handsonai.agent.TicketServerMain ../samples acme`. It waits for input, so press Ctrl+D to stop it. |
| `could not start the MCP server (...)` | The command could not be run. Check `MCP_SERVER_COMMAND`: leave it empty to run the built-in server, or give the full command of another stdio MCP server. |
| `no answer to ... from the MCP server within N ms` | The server is slow or stuck. Raise `MCP_TIMEOUT_MS`, and look for output on the error screen. The first start of a JVM or .NET process can take a few seconds on a slow machine. |
| `the MCP server sent something that is not a message: ...` | The server wrote something other than a JSON message to standard output (a banner, a debug print). On stdio, only messages may go there. Logs belong on the error output. |
| `the MCP server uses a protocol version we do not support` | The server speaks a version this client does not know (it knows 2025-06-18 and 2025-03-26). Use a server of a matching version. |
| `mcp-tools` shows `rejected ... (not on the allow list)` | Add the name to `MCP_ALLOW` only if you have reviewed the tool. Then decide whether it is read-only (`MCP_READ_ONLY`). |
| Java only: the server does not start when the program is run as a jar | The built-in server is started from the program's class path, which works with `./gradlew bootRun`. For a jar, set `MCP_SERVER_COMMAND` to a command that starts `TicketServerMain` (see the chapter's Provider notes). |

## Settings

| Variable | Default | Meaning |
| --- | --- | --- |
| `AGENT_MAX_STEPS` | `6` | The most steps in one specialist run. |
| `AGENT_MAX_REPEATS` | `2` | The most times the same tool may be called with the same arguments. |
| `AGENT_MAX_OBSERVATION_CHARS` | `1500` | A tool result longer than this is cut. |
| `AGENT_APPROVE` | `ask` | `ask` (console), `yes`, `no`, or `wait` (save the run and stop). |
| `TEAM_MAX_PLAN_STEPS` | `4` | The most steps a plan may have. A longer plan is sent back once, then refused. |
| `TICKETS_SOURCE` | `mcp` | `mcp` takes the ticket tools from a server process. `local` builds them in the program (chapter 12). |
| `MCP_SERVER_COMMAND` | empty | Empty runs the built-in ticket server. Otherwise the command (words separated by spaces) that starts any MCP server on stdio. |
| `MCP_ALLOW` | `lookup_ticket,create_ticket` | The only tool names we accept from the server. |
| `MCP_READ_ONLY` | `lookup_ticket` | The accepted tools we know only read. All others need approval. |
| `MCP_MAX_DESCRIPTION_CHARS` | `300` | A tool description is cut to this length before the model sees it. |
| `MCP_TIMEOUT_MS` | `10000` | How long to wait for the server before giving up. |
| `AGENT_RUNS_DIR` | `../runs` | Where saved runs go, one JSON file each. |
| `ANSWER_MIN_SCORE`, `ANSWER_WINDOW`, `ANSWER_MAX_PIECES`, `ANSWER_BUDGET_TOKENS`, `ANSWER_CANDIDATES`, `ANSWER_HISTORY_TURNS` | see chapter 10 | The gate and the budget of `ask_kb`. |
| `SEARCH_EMBEDDER` | `model` | `model` uses the embedding model. `toy` uses the word list from chapter 8. |
| `SEARCH_CHAT_MODEL` | `gemma3:4b` | The chat model for `ask` and `agent`. |
| `SEARCH_SAMPLES` | `../samples` | Where the sample folders are read from. |
| `SEARCH_DB_URL` | `jdbc:postgresql://localhost:5432/helpdesk` | The database. User and password: `SEARCH_DB_USER`, `SEARCH_DB_PASSWORD`. |
| `SEARCH_ENDPOINT` | `http://localhost:11434/v1` | The model server. It must end in `/v1`. |

## Commits

If you commit this folder, commit it under your own name and email. Do not add any tool or assistant as author, co-author or in the message. Do not commit the `runs/` folder: it holds saved runs.

## Draft status

Version `ch13-v0.1`. The MCP messages, server, client, transports, admission rules, remote tools and the team over MCP were checked without the framework packages (255 checks passed with a small stand-in for the test libraries, including a real child process for the stdio server; `start` fails 29 as the lab should). The Spring layer (`AgentApplication`, the properties) was written but not compiled here. If anything does not run, tell the author which step and what you saw.
