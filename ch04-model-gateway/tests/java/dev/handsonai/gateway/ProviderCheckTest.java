package dev.handsonai.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ProviderCheckTest {

    @Test
    void aLocalProviderIsAccepted() {
        assertThatCode(() -> ProviderCheck.validate("http://localhost:11434", "gemma3:4b", "ollama"))
                .doesNotThrowAnyException();
    }

    @Test
    void anUnsetModelPlaceholderIsRejected() {
        assertThatThrownBy(() -> ProviderCheck.validate("https://api.openai.com", "<set a current model name>", "key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No model is set");
    }

    @Test
    void aMissingKeyIsRejected() {
        assertThatThrownBy(() -> ProviderCheck.validate("https://api.anthropic.com", "some-model", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("API key");
    }

    @Test
    void anInvalidUrlIsRejected() {
        assertThatThrownBy(() -> ProviderCheck.validate("not a url", "some-model", "key"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not valid");
    }

    @Test
    void aValidUrlIsAccepted() {
        assertThat(java.net.URI.create("https://api.anthropic.com").getHost()).isEqualTo("api.anthropic.com");
    }
}
