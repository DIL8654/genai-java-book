# Versions used in this repository (frozen)

Everything that Gradle downloads is pinned by the build files. The wrapper pins Gradle itself.

| Part | Version | Where it is pinned |
| --- | --- | --- |
| Java | 25 (toolchain) | `build.gradle.kts`, `languageVersion = JavaLanguageVersion.of(25)` |
| Gradle | 9.9.4 | `gradle/wrapper/gradle-wrapper.properties` in each project |
| Spring Boot | 4.1.0 | plugin `org.springframework.boot` |
| Spring dependency management plugin | 1.1.7 | plugin `io.spring.dependency-management` |
| Spring AI | 2.0.1 | `spring-ai-bom` in `dependencyManagement` |
| Apache PDFBox | 3.0.5 | `org.apache.pdfbox:pdfbox` |
| JUnit 5, AssertJ | managed by the Spring Boot version | `spring-boot-starter-test` |
| PostgreSQL JDBC driver | managed by the Spring Boot version | `spring-boot-starter-jdbc` and the driver |
| Container images | `eclipse-temurin:25-jdk` and `eclipse-temurin:25-jre` | `deploy/Dockerfile` |
| Database | `pgvector/pgvector:pg17` | compose files |
| Ollama models | `gemma3:4b` (chat), `nomic-embed-text` (embeddings) | the README of each chapter |

To see the exact version of every library that Gradle used, run `./gradlew dependencies --configuration runtimeClasspath` in a `final` folder.

## Floating on purpose

- The container image tags follow a major version (`25`, `pg17`). For a reproducible release, pin the digest with `docker buildx imagetools inspect <image>` and write it as `image@sha256:...`.
- The Ollama model names have no version. Record the digest that `ollama show <model>` prints when you run the evaluation for a release.
