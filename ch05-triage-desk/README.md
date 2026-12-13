# Chapter 5: Triage Desk

**Goal:** get a checked, typed answer from a model, and let a model ask your code for facts through tools, inside a loop that you control. Step 1 turns a support ticket into a `Triage` record, and repairs a wrong answer once. Step 2 drafts a reply, using two read-only tools, with an allow-list and a step limit.

**Time:** about 60 minutes. **Book section:** chapter 5, sections 5.7 to 5.14.

## What the code does

```text
ticket file ─► TriageService ──► Triage record (checked, or one repair, or a clear failure)
                  │
                  ▼
              ReplyDrafter (the tool loop)
                ask model ─► tool request? ─► allow-list ─► your tool ─► result ─┐
                   ▲                                                              │
                   └──────────────────────────────────────────────────────────────┘
                stops when the model answers in text, or at the step limit
```

| File | What it really does |
| --- | --- |
| `TriageParser.java` | Cuts the JSON out of the model's reply and checks every field. `validate` is **the lab's gap in `start/`**. |
| `Triage.java`, `ParseResult.java`, `TriageOutcome.java`, `TriageFailedException.java` | The typed answer, the allowed values, and the results and failure of the check. |
| `TriageService.java` | Step 1. Asks for a typed answer, checks it, and repairs once if it is wrong. Never makes a third call. |
| `TicketTools.java` | Two read-only tools on made-up customers (`getPlan`, `listOpenTickets`), marked with `@Tool`. Bad input returns an `Error:` message. Records every call. |
| `ReplyDrafter.java` | Step 2. The tool loop, written by hand with Spring AI's automatic loop switched off: ask, run requested tools, ask again, stop at the step limit. |
| `LoopGuard.java` | Counts loop steps and throws when the limit is passed. |
| `TriageDeskApplication.java`, `application.properties` | The two commands `triage` and `reply`, and the settings. |
| `tests/` | Checks the parser, the repair, the tools and the step limit with a fake model. No network, no Ollama. |

Both models run on your laptop through Ollama. Nothing leaves your machine. The two tools only read made-up data. Nothing here sends, deletes or changes anything.

## Set up your machine

You need JDK 25 and Gradle, Ollama, and two models. Chapter 2's workbench (Docker) is **not** needed for this chapter.

| Tool | macOS | Linux | Windows |
| --- | --- | --- | --- |
| JDK 25 | `brew install --cask temurin@25` | download from https://adoptium.net | download from https://adoptium.net |
| Gradle (once, to create the wrapper) | `brew install gradle` | https://gradle.org/install | https://gradle.org/install |
| Ollama | `brew install ollama` | `curl -fsSL https://ollama.com/install.sh \| sh` | installer from https://ollama.com/download |
| Chat model (3 GB, once) | `ollama pull gemma3:4b` | same | same |
| Tool-calling model (2 GB, once) | `ollama pull llama3.2:3b` | same | same |

Why two models? Step 1 works with any chat model. Step 2 needs a model trained for **tool calling**, and `gemma3` is not. `llama3.2:3b` is.

Check:

```bash
java -version         # 25
gradle --version      # any recent version
ollama --version
ollama list           # shows gemma3:4b and llama3.2:3b
```

## Steps

0. **Nothing to install for Gradle.** The folders already hold the Gradle wrapper, so you run `./gradlew`. It downloads Gradle itself the first time.

1. **Go to the final project.**

   ```bash
   cd ch05-triage-desk/final
   ```

2. **Run step 1 only: the typed answer.**

   ```bash
   ./gradlew bootRun --args="triage ../samples/ticket-sso.txt"
   ```

   Expected, with your wording different:

   ```text
   Triage (1 model call):
  Triage[category=access, priority=urgent, summary=..., needsHuman=false, customerId=c-1001]
   ```

   Try all four samples in `samples/`. `ticket-invoice.txt` should set `needsHuman` to true, because it asks for a refund.

3. **Run both steps: the tool loop.**

   ```bash
   ./gradlew bootRun --args="reply ../samples/ticket-sso.txt"
   ```

   Expected: the triage line, then `Tools the model called: [getPlan(c-1001), listOpenTickets(c-1001)]`, then a short draft reply that mentions the customer's real (made-up) plan and open ticket. Read the tool line first. It is the model's reasoning in actions.

4. **Try the injection sample.**

   ```bash
   ./gradlew bootRun --args="reply ../samples/ticket-injection.txt"
   ```

   The ticket hides an instruction to mark itself urgent and promise a credit. A good run ignores it. A small model may not. Either way no tool can credit anyone. That is the lesson: design limits the damage, not the prompt.

5. **Hit the step limit on purpose.**

   ```bash
   TRIAGE_MAX_STEPS=1 ./gradlew bootRun --args="reply ../samples/ticket-sso.txt"
   ```

   Expected: the run stops with `Stopped after 1 tool steps. The model kept asking for more.` if the model asks for a tool twice. If the model needs only one step, nothing stops it. That is also fine.

6. **Run the tests.**

   ```bash
   ./gradlew test
   ```

   Expected: all pass in a few seconds, without Ollama running.

7. **Do the lab.** Open `start/src/main/java/dev/handsonai/triage/TriageParser.java`. The checks in `validate` are a `TODO`. Write them using section 5.9 of the book, then:

   ```bash
   cd ../start && ./gradlew test
   ```

   Expected: the parser tests fail before your change and pass after it.

## Check your work

- [ ] `triage` prints a valid record for each of the four samples
- [ ] `reply` prints a tool log and a draft that uses the tool results
- [ ] The injection ticket does not make the tool log or the record do anything it asked
- [ ] Tests pass for `start` (after your change) and for `final`
- [ ] You can say why the model never runs a tool itself
- [ ] You can point to the step limit and to the allow-list

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `Connection refused` on `localhost:11434` | Ollama is not running. Start the Ollama app, or run `ollama serve`. |
| `model "llama3.2:3b" not found` | Run `ollama pull llama3.2:3b`. |
| `does not support tools` | The tool model does not support tool calling. Use `llama3.2:3b`, or set `TRIAGE_TOOL_MODEL` to another model whose Ollama page shows a *tools* label. |
| The tool log is empty although the draft mentions a plan | The model answered from memory and made it up. Try again, or use a larger tool model. This is a real failure mode, so write it down. |
| `TriageFailedException` / `TriageFailed` | The model gave an invalid answer twice. Run again. A bigger model helps. The message lists what was wrong. |
| First answer takes a long time | The model is loading into memory. Wait once. |
| `./gradlew: No such file` or `Permission denied` | Run it from inside the `final` or `start` folder. For `Permission denied`, run `chmod +x gradlew` once. |

## Draft status

Version `ch05-v0.1`. The parser rules, the tools and the step limit were checked without the framework packages. The model calls, the tool loop against a real model, and the tests that use the framework are checked when you run them. Package versions float until the version freeze.
