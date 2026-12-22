package com.cafematch.ai;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "cafematch.ai")
public record AiProperties(
        String geminiApiKey,
        @DefaultValue("gemini-3.5-flash-lite") String geminiModel,
        /** Tried in order when the primary model is overloaded (HTTP 429/5xx). */
        @DefaultValue({"gemini-3.6-flash", "gemini-flash-lite-latest"}) List<String> geminiFallbackModels,
        @DefaultValue("https://generativelanguage.googleapis.com") String geminiBaseUrl,
        @DefaultValue("20s") Duration timeout) {

    public boolean hasApiKey() {
        return geminiApiKey != null && !geminiApiKey.isBlank();
    }

    public List<String> modelsInOrder() {
        return Stream.concat(Stream.of(geminiModel), geminiFallbackModels.stream())
                .filter(m -> m != null && !m.isBlank())
                .distinct()
                .toList();
    }
}
