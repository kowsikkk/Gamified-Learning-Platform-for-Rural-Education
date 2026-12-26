package org.gamifiedplatform.service;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Performs bounded, cached, deduplicated database readiness checks using the existing DataSource.
 * Never exposes credentials, JDBC URLs, internal exceptions, or stack traces.
 */
@Service
@Slf4j
public class DatabaseReadinessService {

    private final DataSource dataSource;
    private final long cacheUpMs;
    private final long cacheDownMs;
    private final int queryTimeoutSeconds;
    private final long probeDeadlineMs;

    private final AtomicBoolean applicationReady = new AtomicBoolean(false);
    private final AtomicReference<CachedStatus> cachedStatus = new AtomicReference<>();
    private final AtomicReference<CompletableFuture<Boolean>> inFlightProbe = new AtomicReference<>();
    private final ExecutorService probeExecutor;

    @Autowired
    public DatabaseReadinessService(
            DataSource dataSource,
            @Value("${app.health.readiness.cache-up-ms:5000}") long cacheUpMs,
            @Value("${app.health.readiness.cache-down-ms:2000}") long cacheDownMs,
            @Value("${app.health.readiness.query-timeout-seconds:3}") int queryTimeoutSeconds,
            @Value("${app.health.readiness.probe-deadline-ms:4000}") long probeDeadlineMs) {
        this.dataSource = dataSource;
        this.cacheUpMs = Math.max(0L, cacheUpMs);
        this.cacheDownMs = Math.max(0L, cacheDownMs);
        this.queryTimeoutSeconds = Math.max(1, queryTimeoutSeconds);
        this.probeDeadlineMs = Math.max(200L, probeDeadlineMs);
        this.probeExecutor = Executors.newFixedThreadPool(2, runnable -> {
            Thread thread = new Thread(runnable, "eduquest-readiness-probe");
            thread.setDaemon(true);
            return thread;
        });
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        applicationReady.set(true);
    }

    /**
     * Marks application initialization state explicitly (used primarily by tests).
     */
    public void setApplicationReady(boolean ready) {
        applicationReady.set(ready);
        if (!ready) {
            cachedStatus.set(null);
        }
    }

    public boolean isApplicationReady() {
        return applicationReady.get();
    }

    public boolean isReady() {
        if (!applicationReady.get()) {
            return false;
        }

        long now = System.currentTimeMillis();
        CachedStatus cached = cachedStatus.get();
        if (cached != null && now < cached.expiresAtMs()) {
            return cached.up();
        }

        CompletableFuture<Boolean> probeFuture = acquireProbeFuture();
        try {
            return probeFuture.get(probeDeadlineMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            log.warn("Database readiness probe exceeded deadline of {} ms", probeDeadlineMs);
            cacheResult(false);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            log.warn("Database readiness probe failed ({})", e.getClass().getSimpleName());
            cacheResult(false);
            return false;
        }
    }

    private CompletableFuture<Boolean> acquireProbeFuture() {
        while (true) {
            CompletableFuture<Boolean> existing = inFlightProbe.get();
            if (existing != null) {
                return existing;
            }

            CompletableFuture<Boolean> created = new CompletableFuture<>();
            if (inFlightProbe.compareAndSet(null, created)) {
                try {
                    probeExecutor.execute(() -> {
                        boolean up = false;
                        try {
                            up = checkDatabaseConnectivity();
                        } finally {
                            cacheResult(up);
                            created.complete(up);
                            inFlightProbe.compareAndSet(created, null);
                        }
                    });
                } catch (Exception e) {
                    log.warn("Unable to schedule database readiness probe ({})", e.getClass().getSimpleName());
                    cacheResult(false);
                    created.complete(false);
                    inFlightProbe.compareAndSet(created, null);
                }
                return created;
            }
        }
    }

    private boolean checkDatabaseConnectivity() {
        if (dataSource == null) {
            return false;
        }
        try (Connection conn = dataSource.getConnection()) {
            if (conn == null || conn.isClosed()) {
                return false;
            }
            // Note: Connection login/acquisition timeout is governed by HikariCP and bounded by probeDeadlineMs.
            try (PreparedStatement stmt = conn.prepareStatement("SELECT 1")) {
                stmt.setQueryTimeout(queryTimeoutSeconds);
                try (ResultSet rs = stmt.executeQuery()) {
                    return rs.next();
                }
            }
        } catch (Exception e) {
            log.warn("Database connectivity check failed ({})", e.getClass().getSimpleName());
            return false;
        }
    }

    private void cacheResult(boolean up) {
        long ttl = up ? cacheUpMs : cacheDownMs;
        cachedStatus.set(new CachedStatus(up, System.currentTimeMillis() + ttl));
    }

    @PreDestroy
    public void shutdown() {
        probeExecutor.shutdownNow();
    }

    private record CachedStatus(boolean up, long expiresAtMs) {
    }
}
