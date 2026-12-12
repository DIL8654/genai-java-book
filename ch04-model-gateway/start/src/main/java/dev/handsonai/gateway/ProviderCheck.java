package dev.handsonai.gateway;

import java.net.URI;

/** Fails early, with a message that says what to change, instead of a confusing error from the network. */
final class ProviderCheck {

    private ProviderCheck() {}

    static void validate(String baseUrl, String model, String apiKey) {
        if (model == null || model.isBlank() || model.trim().startsWith("<")) {
            throw new IllegalStateException(
                    "No model is set for this provider. Open its application-<name>.properties and set a real model name.");
        }
        try {
            URI uri = URI.create(baseUrl);
            if (uri.getScheme() == null || uri.getHost() == null) {
                throw new IllegalArgumentException("missing scheme or host");
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("The provider's base URL is not valid: " + baseUrl, e);
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "This provider needs an API key. Set its environment variable "
                            + "(for example ANTHROPIC_API_KEY) before you run.");
        }
    }
}
