package com.griffenders.sora.discord;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.griffenders.sora.Sora;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal Discord webhook client. Everything goes through one background thread so
 * messages keep their order and the server thread never waits on Discord.
 */
public final class Webhook {
    private static final Pattern URL = Pattern.compile(
            "^https://(?:ptb\\.|canary\\.)?discord(?:app)?\\.com/api/webhooks/(\\d+)/[\\w-]+/?$");
    private static final int MAX_RETRIES = 3;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Sora Discord");
        thread.setDaemon(true);
        return thread;
    });

    private static String lastError = "";

    private Webhook() {
    }

    public static boolean isValid(String url) {
        return URL.matcher(url.trim()).matches();
    }

    /** The webhook's own id, used to notice when the URL in the config points somewhere else. */
    public static Optional<String> id(String url) {
        Matcher m = URL.matcher(url.trim());
        return m.matches() ? Optional.of(m.group(1)) : Optional.empty();
    }

    /** Posts a message. The future holds the new message's id, empty if it failed. */
    public static CompletableFuture<Optional<String>> send(String url, JsonObject payload) {
        if (!isValid(url)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        HttpRequest request = request(base(url) + "?wait=true")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();
        return CompletableFuture.supplyAsync(() -> execute(request)
                .filter(r -> r.statusCode() / 100 == 2)
                .map(r -> JsonParser.parseString(r.body()).getAsJsonObject().get("id").getAsString()), QUEUE);
    }

    /** Edits one of our earlier messages. False when it is gone (deleted by someone, wrong webhook...). */
    public static CompletableFuture<Boolean> edit(String url, String messageId, JsonObject payload) {
        if (!isValid(url)) {
            return CompletableFuture.completedFuture(false);
        }
        HttpRequest request = request(base(url) + "/messages/" + messageId)
                .method("PATCH", HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build();
        return CompletableFuture.supplyAsync(() -> execute(request)
                .map(r -> r.statusCode() / 100 == 2)
                .orElse(false), QUEUE);
    }

    /** Waits for queued messages, used when the server stops. */
    public static void flush(long timeoutMs) {
        try {
            QUEUE.submit(() -> { }).get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            Sora.LOGGER.debug("Discord queue not flushed in time", e);
        }
    }

    private static String base(String url) {
        String trimmed = url.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private static HttpRequest.Builder request(String url) {
        return HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("User-Agent", "Sora (Minecraft server mod)");
    }

    private static Optional<HttpResponse<String>> execute(HttpRequest request) {
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() == 429) {
                    Thread.sleep(retryAfter(response));
                    continue;
                }
                if (response.statusCode() / 100 != 2 && response.statusCode() != 404) {
                    warn("Discord answered " + response.statusCode() + ": " + response.body());
                }
                return Optional.of(response);
            } catch (IOException e) {
                warn("Discord unreachable: " + e.getMessage());
                return Optional.empty();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private static long retryAfter(HttpResponse<String> response) {
        try {
            double seconds = JsonParser.parseString(response.body()).getAsJsonObject().get("retry_after").getAsDouble();
            return (long) Math.ceil(seconds * 1000);
        } catch (RuntimeException e) {
            return 1000;
        }
    }

    // the same error every few seconds (wrong URL, Discord down) would flood the log
    private static void warn(String message) {
        if (!message.equals(lastError)) {
            lastError = message;
            Sora.LOGGER.warn(message);
        }
    }
}
