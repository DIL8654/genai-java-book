// Agent Desk: an agent that chooses tools, with step limits, approval for changes, and saved runs.
plugins {
    java
    id("org.springframework.boot") version "4.1.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "dev.handsonai"
version = "0.1.0"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(25) }
}

repositories { mavenCentral() }

dependencyManagement {
    // One version for every Spring AI module.
    imports { mavenBom("org.springframework.ai:spring-ai-bom:2.0.1") }
}

dependencies {
    // ChatClient, ChatModel, tool calling, and the OpenAI-compatible client (also talks to Ollama, Claude and Gemini).
    implementation("org.springframework.ai:spring-ai-starter-model-openai")

    // Talks to PostgreSQL (with the pgvector extension). JdbcTemplate sends the SQL.
    implementation("org.springframework.boot:spring-boot-starter-jdbc")

    // Reads the text of PDF files.
    implementation("org.apache.pdfbox:pdfbox:3.0.5")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Chapter tests live in ../tests, so the start/ and final/ folders share them.
sourceSets {
    test { java.srcDir("../tests/java") }
}

tasks.test { useJUnitPlatform() }

// bootRun needs the keyboard, so the "ask" approval mode can read your yes or no.
tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") { standardInput = System.`in` }
