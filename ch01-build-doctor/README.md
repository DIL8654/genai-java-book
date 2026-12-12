# Chapter 1: Build Doctor

**Goal:** build a small command-line tool that reads a failing build log and explains the cause and a likely fix, using a model that runs on your laptop.

**Time:** about 45 minutes. **Book section:** chapter 1, sections 1.4 to 1.6.

## What the code does

```text
failing build log ─► LogTrimmer ─► SecretMasker ─► Prompts ─► ChatClient ─► answer, streamed
                    keep last 200   hide tokens     instructions   local model
                    lines           and passwords   + the log      via Ollama
```

| File | What it really does |
| --- | --- |
| `BuildDoctorApplication.java` | A Spring Boot command-line app. Reads the log file named in `--args`, creates the `ChatClient`, prints the answer as it streams in. |
| `application.properties` | The endpoint, model, key, temperature (0.2) and length cap (600 tokens). Defaults point at Ollama on `localhost`, so nothing leaves your machine. |
| `LogTrimmer.java` | Keeps only the last 200 lines, because errors are near the end and a model can read only so much. Adds a note saying how many lines were removed. |
| `SecretMasker.java` | Replaces passwords, tokens, bearer headers, GitHub tokens and AWS key ids with `***` before anything is sent. |
| `Prompts.java` | The instructions (system prompt) and the user message. The log sits between `<build-log>` markers so it is treated as data. |
| `Diagnoser.java` | Ties it together: trim, mask, send the messages and stream the reply. |
| `tests/` | Checks trimming, masking and the model call, using `FakeChatModel` instead of a real model. Free, fast, same result every time. |

## Set up your machine

You need three tools: JDK 25, Ollama (runs the AI model on your laptop) and one model.

| Tool | macOS | Linux | Windows |
| --- | --- | --- | --- |
| JDK 25 | `brew install --cask temurin@25` | download from https://adoptium.net | download from https://adoptium.net |
| Ollama | `brew install ollama` | `curl -fsSL https://ollama.com/install.sh \| sh` | installer from https://ollama.com/download |
| Model (3 GB, once) | `ollama pull gemma3:4b` | same | same |

Check each one:

```bash
java -version   # `java -version` shows `25`
ollama --version             # prints a version
ollama list                  # shows gemma3:4b
```

If Ollama is not running, start the Ollama app, or run `ollama serve` in a second terminal.
No account, API key or credit card is needed for this chapter.

Chapter 2 sets up the full workbench with one script. For this chapter, these three are enough.

## Steps

1. **Run the finished version first**, so you know what "done" looks like:

   ```bash
   cd final
   ./gradlew bootRun --args="../samples/failing-build.log"
   ```

   Expected: three sections, `Cause`, `Fix` and `Confidence`, printed a few words at a time. The model should point at the missing `Pageable` import. The wording changes between runs; the shape should not.

2. **Look at what was sent.** Open `samples/failing-build.log`. Line 2 holds a password. Run the tests and see that it never reaches the model:

   ```bash
   ./gradlew test
   ```

   Expected: all tests pass.

3. **Build it yourself.** Open `start/src/main/java/dev/handsonai/builddoctor/Diagnoser.java`. Steps 2 and 3 are a `TODO`. Write them using section 1.6 of the book, then check your work:

   ```bash
   cd ../start
   ./gradlew test
   ```

   Expected: the two model tests fail before your change and pass after it.

4. **Try your own log.** Break one of your own builds on purpose, save the output and run Build Doctor on it.

## Check your work

- [ ] `./gradlew test` passes in both `start/` and `final/`
- [ ] Build Doctor explains the sample log and points at the missing import
- [ ] You can point to the line in the code where secrets are removed

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `Connection refused` on `localhost:11434` | Ollama is not running. Start the Ollama app, or run `ollama serve`. |
| `model "gemma3:4b" not found` | Run `ollama pull gemma3:4b`, or set `BUILD_DOCTOR_MODEL` to a model you have (`ollama list`). |
| The answer is slow | The first call loads the model into memory. Later calls are faster. |

## Use a different model (optional)

Any OpenAI-compatible endpoint works. Set three environment variables, for example for OpenAI:

```bash
export BUILD_DOCTOR_ENDPOINT=https://api.openai.com
export BUILD_DOCTOR_MODEL=<a current model name>
export BUILD_DOCTOR_API_KEY=<your key>
```

A cloud model receives your (masked) log. Check that your organisation allows that before you send real build output. Chapter 4 covers providers properly.

## Draft status

Version `ch01-v0.1`. The Gradle wrapper files are added when the repo is first built (`gradle wrapper`), and versions are pinned at the version freeze.
