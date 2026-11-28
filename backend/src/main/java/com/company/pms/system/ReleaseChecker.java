package com.company.pms.system;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 查询 GitHub 上的最新发布版本，用于前端提示升级。
 * 结果缓存，失败时降级为「无更新信息」，不影响任何业务功能。
 */
@Service
public class ReleaseChecker {

    private static final Logger log = LoggerFactory.getLogger(ReleaseChecker.class);
    private static final Duration SUCCESS_TTL = Duration.ofHours(6);
    private static final Duration FAILURE_TTL = Duration.ofMinutes(30);

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private final String repo;
    private final boolean enabled;
    private volatile Snapshot snapshot;

    public ReleaseChecker(
            @Value("${app.update.repo:cyren2019/Project-Management-System}") String repo,
            @Value("${app.update.enabled:true}") boolean enabled) {
        this.repo = repo;
        this.enabled = enabled;
    }

    public LatestRelease latest() {
        if (!enabled) {
            return LatestRelease.unavailable();
        }
        Snapshot current = snapshot;
        if (current != null && Instant.now().isBefore(current.expiresAt())) {
            return current.release();
        }
        synchronized (this) {
            if (snapshot != null && Instant.now().isBefore(snapshot.expiresAt())) {
                return snapshot.release();
            }
            snapshot = fetch();
            return snapshot.release();
        }
    }

    private Snapshot fetch() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.github.com/repos/" + repo + "/releases/latest"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "pms-backend")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.debug("release check returned {}", response.statusCode());
                return new Snapshot(LatestRelease.unavailable(),
                        Instant.now().plus(FAILURE_TTL));
            }
            JsonNode body = objectMapper.readTree(response.body());
            String tag = text(body, "tag_name");
            String url = text(body, "html_url");
            if (tag == null) {
                return new Snapshot(LatestRelease.unavailable(), Instant.now().plus(FAILURE_TTL));
            }
            return new Snapshot(new LatestRelease(stripPrefix(tag), url),
                    Instant.now().plus(SUCCESS_TTL));
        } catch (Exception ex) {
            log.debug("release check failed: {}", ex.getMessage());
            return new Snapshot(LatestRelease.unavailable(), Instant.now().plus(FAILURE_TTL));
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
    }

    private static String stripPrefix(String tag) {
        return tag.startsWith("v") || tag.startsWith("V") ? tag.substring(1) : tag;
    }

    public record LatestRelease(String version, String url) {
        static LatestRelease unavailable() {
            return new LatestRelease(null, null);
        }
    }

    private record Snapshot(LatestRelease release, Instant expiresAt) {
    }
}
