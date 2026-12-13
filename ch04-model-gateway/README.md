# Chapter 4: Model Gateway

**Goal:** build the one place in your code that talks to models. It keeps conversation history (models remember nothing), streams answers, times out slow calls, retries the failures worth retrying, and switches provider by configuration only.

**Time:** about 75 minutes. **Book section:** chapter 4, sections 4.7 to 4.14.

## What the code does

```text
your code ─► Gateway ─────────────────────► provider adapter ─► Ollama / OpenAI / Claude / Gemini
             timeout per attempt              (chosen by config)
             retry with backoff + jitter      turns library errors
             streaming: retry only before     into one error type
             the first token
```

| File | What it really does |
| --- | --- |
| `GatewayApplication.java` | A Spring Boot command-line app. Reads the command and options, builds the gateway from `application.properties`, keeps the conversation history and streams the reply. |
| `Gateway.java` | The gateway. Wraps a `ModelPort` with a timeout per attempt and retries with backoff and jitter, using Reactor. Streaming retries only until the first token. |
| `TransientErrors.java` | Decides which failures are worth retrying. **This is the lab's gap in `start/`.** |
| `ModelPort.java`, `Turn.java` | The small interface and message type the gateway depends on. No framework types. |
| `SpringAiPort.java` | The adapter to Spring AI's `ChatClient`. Turns our messages into Spring messages and Spring's HTTP errors into one `ModelCallException`. |
| `FlakyPort.java` | Fails the first N calls on purpose (`--chaos=N`), so you can watch the retries. |
| `ProviderCheck.java` | Fails early, with a clear message, if the model, URL or key is missing. |
| `application.properties` and `application-<provider>.properties` | The default provider (Ollama) and one profile each for `openai`, `claude`, `gemini` and `ollama`. Retry and timeout settings. Spring AI's own retry is switched off. |
| `tests/` | Checks which errors are retried, when retrying stops, and how provider settings are validated. Uses a scripted fake model, so there is no network and no waiting. |

## Set up your machine

You need JDK 25 and Gradle, Ollama and the chat model. Cloud providers are optional.

| Tool | macOS | Linux | Windows |
| --- | --- | --- | --- |
| JDK 25 and Gradle | `brew install --cask temurin@25` | download from https://adoptium.net | download from https://adoptium.net |
| Gradle (once, to create the wrapper) | `brew install gradle` | https://gradle.org/install | https://gradle.org/install |
| Ollama | `brew install ollama` | `curl -fsSL https://ollama.com/install.sh \| sh` | installer from https://ollama.com/download |
| Chat model (3 GB, once) | `ollama pull gemma3:4b` | same | same |

Check:

```bash
java -version           # 25
gradle --version       # any recent version
ollama --version
ollama list            # shows gemma3:4b
```

**Optional: a cloud provider.** Create an API key in the provider's console, and put it in an environment variable in your terminal only. Never put a key in a file that you commit.

```bash
export ANTHROPIC_API_KEY=<your key>    # for claude
export OPENAI_API_KEY=<your key>       # for openai
export GEMINI_API_KEY=<your key>       # for gemini
```

Cloud calls cost money and send your text to another company. Everything in this chapter works with Ollama alone.

## Steps

0. **Nothing to install for Gradle.** The folders already hold the Gradle wrapper, so you run `./gradlew`. It downloads Gradle itself the first time.

1. **Ask a question.**

   ```bash
   ./gradlew bootRun --args="ask Why is my invoice wrong?"
   ```

   Expected: the line `[gemma3:4b at http://localhost:11434/v1]`, then an answer that appears a few words at a time.

2. **Watch the retries.** Make the first two calls fail on purpose:

   ```bash
   ./gradlew bootRun --args="ask --chaos=2 Why is my invoice wrong?"
   ```

   Expected: two lines like `[retry 1 after ModelCallException: 503 Service Unavailable (chaos)]`, then the answer. Now try `--chaos=5`: it gives up after 3 retries and shows the error.

3. **Have a conversation.**

   ```bash
   ./gradlew bootRun --args="chat" --console=plain
   ```

   Ask three questions in a row. After each answer, the line `[next call sends N messages, N characters]` grows. That is what "stateless" means. Type `exit` to stop.

4. **Switch provider by configuration (optional, needs a key).**

   ```bash
   ./gradlew bootRun --args="ask Why is my invoice wrong? --spring.profiles.active=claude"
   ```

   Nothing in the code changes. Only the active profile does.

5. **Run the tests.**

   ```bash
   ./gradlew test
   ```

   Expected: all pass in a few seconds, without Ollama running.

6. **Do the lab.** Open `start/src/main/java/dev/handsonai/gateway/TransientErrors.java`. `isTransient` is a `TODO`. Write it using section 4.8 of the book, then:

   ```bash
   cd ../start && ./gradlew test
   ```

   Expected: the retry tests fail before your change and pass after it.

## Check your work

- [ ] `ask` streams an answer from the local model
- [ ] With `--chaos=2` you see two retry lines on screen, then the answer
- [ ] With `--chaos=5` it gives up and shows the error
- [ ] In `chat`, the "next call sends N messages" line grows each turn
- [ ] Tests pass for `start` (after your change) and `final`
- [ ] You can say why a 400 error is not retried but a 503 is

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `Connection refused` on `localhost:11434` | Ollama is not running. Start the Ollama app, or run `ollama serve`. This is a transient error, so the gateway retries it first and then reports it. |
| First answer takes a long time | The model is loading into memory. The first-token timeout is 60 seconds; raise it if your laptop is slow. |
| `no model yet` / `No model is set` | A provider still has the placeholder `<set a current model name>`. Set a real model name from the provider's documentation. |
| `needs an API key` | Export the key variable named in the message, in the same terminal. |
| `401` or `404` from a cloud provider | Wrong key or model name. The gateway does not retry these, on purpose. |
| `./gradlew: No such file` or `Permission denied` | Run it from inside the `final` or `start` folder. For `Permission denied`, run `chmod +x gradlew` once. |
| `chat` does not wait for your typing | Use `--console=plain`, as in step 3. |

## Draft status

Version `ch04-v0.1`. The error-classification, provider-check and report logic was checked without the framework packages; the retry and streaming code and the provider calls are checked when you run it. Package versions float until the version freeze.
