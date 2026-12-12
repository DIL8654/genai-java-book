// Model Gateway: one place that calls models, with timeouts, retries and a provider chosen by config.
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
    // ChatClient plus the OpenAI-compatible client, which also talks to Ollama, Claude and Gemini.
    implementation("org.springframework.ai:spring-ai-starter-model-openai")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Chapter tests live in ../tests, so the start/ and final/ folders share them.
sourceSets {
    test { java.srcDir("../tests/java") }
}

tasks.test { useJUnitPlatform() }
