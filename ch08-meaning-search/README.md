# Chapter 8: Meaning Search

**Goal:** search help articles by *meaning*, not by shared words. You turn text into vectors with an embedding model, store them in PostgreSQL with pgvector, search them for one tenant at a time, and save the conversation in the same database.

**Time:** about 90 minutes. **Book section:** chapter 8, sections 8.8 to 8.15.

## What the code does

```text
index time:   articles ─► Chunker (pieces) ─► embedding model ─► helpdesk.chunks (tenant, text, vector)

query time:   question ─► same embedding model ─► SELECT ... WHERE tenant = ? ORDER BY embedding <=> query LIMIT k
                                                         │
ask:          history (helpdesk.messages) + fenced top pieces + question ─► chat model ─► answer
                                                                                         └─► save question and answer
```

| File | What it really does |
| --- | --- |
| `InMemoryVectorStore.java` | The store in a list: search only this tenant's rows, score by cosine, best first, at most `k`. **`search` is the lab's gap in `start/`.** |
| `Vectors.java` | Cosine similarity, and the text form of a vector that pgvector reads. |
| `Embedder.java`, `SpringAiEmbedder.java`, `ToyEmbedder.java` | Text in, vector out. The real one calls the embedding model (with the prefixes `nomic-embed-text` expects). The toy fakes meaning with a small word list, so you can run everything offline. |
| `Chunk.java`, `Chunker.java` | A piece of an article, and the cutting at paragraph breaks. Every piece keeps its article's title. |
| `Indexer.java` | Cut, embed and store the articles of one tenant. Safe to run again. |
| `Sql.java`, `PgVectorStore.java` | All the SQL in one file, and the PostgreSQL store. The tenant filter is part of the search query. |
| `ConversationStore.java`, `InMemoryConversationStore.java`, `PgConversationStore.java` | The saved conversation, per tenant and conversation id. |
| `KeywordRank.java` | Chapter 7's word counting, so `compare` can show it next to meaning search. |
| `PromptBuilder.java`, `Fence.java` | Instructions, saved history, then fenced pieces and the question last (the simple form of chapter 7's packer). |
| `Samples.java`, `Chat.java`, `SpringAiChat.java`, `SearchApplication.java`, `application.properties` | The sample reader, the chat adapter, and the commands `compare`, `init`, `index`, `search` and `ask`. |
| `tests/` | Checks the maths, chunking, stores, SQL text, prompt and samples. No network, no database, no Ollama. |

The files in `samples/` are made up for the book: seven help articles in `kb/` (for everyone), one article in `kb-globex/` (for the tenant `globex` only), and the instructions in `system.txt`.

## Set up your machine

You need JDK 25, Gradle, Docker, and Ollama with two models. `compare` and the tests need no database. The `init`, `index`, `search` and `ask` commands need PostgreSQL with pgvector, which the chapter 2 workbench runs for you.

| Tool | macOS | Linux | Windows |
| --- | --- | --- | --- |
| JDK 25 | `brew install --cask temurin@25` | download from https://adoptium.net | download from https://adoptium.net |
| Gradle (once, to create the wrapper) | `brew install gradle` | https://gradle.org/install | https://gradle.org/install |
| Docker Desktop (for PostgreSQL) | `brew install --cask docker` | https://docs.docker.com/engine/install | https://docs.docker.com/desktop/setup/install/windows-install |
| Ollama | `brew install ollama` | `curl -fsSL https://ollama.com/install.sh \| sh` | installer from https://ollama.com/download |
| Models (once) | `ollama pull gemma3:4b` and `ollama pull nomic-embed-text` | same | same |

Check:

```bash
java -version         # 25
gradle --version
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

0. **Nothing to install for Gradle.** The folders already hold the Gradle wrapper, so you run `./gradlew`. It downloads Gradle itself the first time.

1. **Go to the final project.**

   ```bash
   cd ch08-meaning-search/final
   ```

2. **See meaning beat keywords, with no database and no model.** The toy embedder is a small word list. It lets you see the idea offline.

   ```bash
   SEARCH_EMBEDDER=toy ./gradlew bootRun --args="compare Why was I charged twice?"
   ```

   Expected:

   ```text
   Question: Why was I charged twice?
   Keyword ranking (counts shared words):
     (nothing found)
   Meaning ranking (compares vectors):
     1. invoice-errors#0  Fix an incorrect invoice  (score 0.964)
     2. export-limits#1  Export your data and its limits  (score 0.255)
     3. export-limits#2  Export your data and its limits  (score 0.223)
   ```

   No article contains the word "charged", so counting words finds nothing. The toy knows that "charged" and "invoice" mean about the same thing. Try `I cannot log in to my account` too.

   On Windows PowerShell, set the variable first: `$env:SEARCH_EMBEDDER="toy"`.

3. **Do it with a real embedding model.** Ollama must be running with `nomic-embed-text`.

   ```bash
   ./gradlew bootRun --args="compare Why was I charged twice?"
   ```

   Expected: the keyword ranking is empty again, and `invoice-errors#0` is first in the meaning ranking. The scores are different from the toy's, and a real model gives non-zero scores to everything. Look at how far apart the first and the last are.

4. **Create the tables.**

   ```bash
   ./gradlew bootRun --args="init"
   ```

   Expected: `Tables created for vectors of size 768.` This **drops and recreates** the `helpdesk.chunks` table. Run it again whenever you change the embedding model.

5. **Index two tenants.**

   ```bash
   ./gradlew bootRun --args="index acme"
   ./gradlew bootRun --args="index globex"
   ```

   Expected: `Stored 12 pieces for acme (12 in the database).` and `Stored 13 pieces for globex (13 in the database).` Globex has one extra article that only it can see. Run `index acme` again: the count stays at 12, because pieces are replaced, not added.

6. **Search for one tenant.**

   ```bash
   ./gradlew bootRun --args="search acme How do I set up SSO?"
   ```

   Expected: three lines, with `sso-setup#0` at or near the top. Each line shows the piece, its title and the similarity.

7. **Check that tenants are kept apart.**

   ```bash
   ./gradlew bootRun --args="search globex Can we use our own domain name?"
   ./gradlew bootRun --args="search acme Can we use our own domain name?"
   ```

   Expected: the first lists `globex-custom-domain#0`. The second never does, even though it would be the best match: acme's search does not look at globex's rows.

8. **Ask, and keep the conversation.**

   ```bash
   ./gradlew bootRun --args="ask acme chat-1 How do I set up SSO?"
   ./gradlew bootRun --args="ask acme chat-1 And what if the test fails?"
   ```

   Expected: an answer, then `[history turns used: 0]` for the first and `[history turns used: 2]` for the second, and a list of sources. Look at what was saved:

   ```bash
   docker compose -f ../../ch02-workbench/compose.yaml exec postgres psql -U helpdesk -d helpdesk -c "select tenant, conversation_id, role, left(body, 50) from helpdesk.messages order by id;"
   ```

   Expected: four rows: two questions and two answers, for `acme` and `chat-1`. Only the question and the answer are saved, not the articles.

9. **Run the tests.**

   ```bash
   ./gradlew test
   ```

   Expected: all pass in a few seconds, without PostgreSQL or Ollama running.

10. **Do the lab.** Open `start/src/main/java/dev/handsonai/search/InMemoryVectorStore.java`. `search` is a `TODO`. Write it using section 8.10 of the book, then:

   ```bash
   cd ../start && ./gradlew test
   ```

   Expected: the store tests and the sample test fail before your change and pass after it.

## Check your work

- [ ] `compare` with the toy: keyword ranking finds nothing, meaning ranking finds `invoice-errors`
- [ ] `index acme` stores 12 pieces, and running it again does not add more
- [ ] A search for `acme` never returns `globex-custom-domain`
- [ ] `ask` twice in one conversation shows `history turns used: 0`, then `2`
- [ ] `helpdesk.messages` holds your questions and the answers
- [ ] Tests pass for `start` (after your change) and for `final`
- [ ] You can say why the tenant filter is part of the SQL query, and why you must re-index after changing the embedding model

## Troubleshooting

| Problem | Fix |
| --- | --- |
| `extension "vector" is not available` or `type "vector" does not exist` | The database is not the pgvector image. Use the workbench: `docker compose up -d postgres` in `ch02-workbench`. After an upgrade you may need `docker compose down -v` first (this deletes data). |
| `expected 768 dimensions, not 5` (or the reverse) | The table was made for a different embedding size. Run `init` again with the same `SEARCH_EMBEDDER` you will use for `index`. |
| `model "nomic-embed-text" not found` | Run `ollama pull nomic-embed-text`. |
| Search returns nothing | You have not run `index <tenant>` for that tenant, or the tenant name is spelled differently. |
| Scores look strange or all similar | Check that the same model made the documents and the question. After changing the model, run `init` and `index` again. |
| `404: 404` from `NotFoundException` when it embeds or chats | The model address must end in `/v1`: `http://localhost:11434/v1`. Check `env | grep ENDPOINT` for an old value. Also check that the models are pulled: `ollama list`. |
| `Connection refused` on `localhost:11434` | Ollama is not running. Start the Ollama app, or run `ollama serve`. |
| `./gradlew: No such file` or `Permission denied` | Run it from inside the `final` or `start` folder. For `Permission denied`, run `chmod +x gradlew` once. |
| `../samples` not found | Run from the `final` folder, or set `SEARCH_SAMPLES` to the full path of `samples`. |
| `Failed to obtain JDBC Connection` | PostgreSQL is not running or the login differs. Run `docker compose up -d postgres` in `ch02-workbench`, and check `SEARCH_DB_URL`, `SEARCH_DB_USER`, `SEARCH_DB_PASSWORD`. |

## Settings

| Variable | Default | Meaning |
| --- | --- | --- |
| `SEARCH_EMBEDDER` | `model` | `model` uses the embedding model. `toy` uses the word list. |
| `SEARCH_EMBED_MODEL` | `nomic-embed-text` | The embedding model. |
| `SEARCH_DIMENSIONS` | `768` | Numbers per vector. Must match the model. |
| `SEARCH_DOC_PREFIX`, `SEARCH_QUERY_PREFIX` | `search_document: `, `search_query: ` | Prefixes that `nomic-embed-text` expects. Set both to empty for models that need none. |
| `SEARCH_CHAT_MODEL` | `gemma3:4b` | The chat model for `ask`. |
| `SEARCH_CHUNK_CHARS` | `600` | The most characters in a piece, when paragraphs can be joined. |
| `SEARCH_TOP_K` | `3` | How many pieces a search returns. |
| `SEARCH_SAMPLES` | the `samples` folder | Where the articles are read from. |
| `SEARCH_DB_URL` | `jdbc:postgresql://localhost:5432/helpdesk` | The database. User and password: `SEARCH_DB_USER`, `SEARCH_DB_PASSWORD` (the local-only defaults from the workbench `.env`). |
| `SEARCH_ENDPOINT` | `http://localhost:11434/v1` | The model server. It must end in `/v1`. |

## Draft status

Version `ch08-v0.1`. The maths, chunking, in-memory stores, SQL text, prompt builder and samples were checked without the framework packages (23 checks passed with a small stand-in for the test libraries). The SQL itself, the JDBC calls, the Spring AI calls and the tests that use the framework are checked when you run them against PostgreSQL and Ollama. Package versions float until the version freeze.
