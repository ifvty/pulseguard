package com.pulseguard.check;

import com.pulseguard.model.CheckResult;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** GETs a URL: status below 400 is healthy, slow answers are a warning. */
public final class HttpCheck implements Check {

    private final String name;
    private final URI uri;
    private final Duration timeout;
    private final long slowMs;
    private final HttpClient client;

    public HttpCheck(String name, String url, Duration timeout, long slowMs) {
        this.name = name;
        this.uri = URI.create(url);
        if (uri.getScheme() == null || !uri.getScheme().startsWith("http")) {
            throw new IllegalArgumentException("HTTP check '" + name + "' needs an http(s) URL, got: " + url);
        }
        this.timeout = timeout;
        this.slowMs = slowMs;
        this.client = HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public String id() {
        return "http:" + name;
    }

    @Override
    public CheckResult run() throws InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(timeout).GET().build();
        long start = System.nanoTime();
        try {
            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            long ms = (System.nanoTime() - start) / 1_000_000;
            int code = response.statusCode();
            if (code >= 400) {
                return CheckResult.critical(id(), name + " returned HTTP " + code + " (" + ms + " ms)");
            }
            if (ms > slowMs) {
                return CheckResult.warn(id(), name + " is slow: HTTP " + code + " in " + ms + " ms (limit " + slowMs + " ms)");
            }
            return CheckResult.ok(id(), name + " returned HTTP " + code + " in " + ms + " ms");
        } catch (IOException e) {
            return CheckResult.critical(id(), name + " is unreachable: " + e.getClass().getSimpleName()
                    + (e.getMessage() == null ? "" : " - " + e.getMessage()));
        }
    }
}
