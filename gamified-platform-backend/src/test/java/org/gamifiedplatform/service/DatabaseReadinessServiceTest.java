package org.gamifiedplatform.service;

import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DatabaseReadinessServiceTest {

    @Test
    void returnsDownBeforeApplicationReadyEvent() throws Exception {
        DataSource ds = mock(DataSource.class);
        DatabaseReadinessService service = new DatabaseReadinessService(ds, 5000, 2000, 2, 1000);
        try {
            assertFalse(service.isReady());
            verifyNoInteractions(ds);
        } finally {
            service.shutdown();
        }
    }

    @Test
    void returnsUpAndClosesResourcesWhenSelectOneSucceeds() throws Exception {
        DataSource ds = mock(DataSource.class);
        Connection conn = mock(Connection.class);
        PreparedStatement stmt = mock(PreparedStatement.class);
        ResultSet rs = mock(ResultSet.class);

        when(ds.getConnection()).thenReturn(conn);
        when(conn.isClosed()).thenReturn(false);
        when(conn.prepareStatement("SELECT 1")).thenReturn(stmt);
        when(stmt.executeQuery()).thenReturn(rs);
        when(rs.next()).thenReturn(true);

        DatabaseReadinessService service = new DatabaseReadinessService(ds, 5000, 2000, 3, 2000);
        service.setApplicationReady(true);
        try {
            assertTrue(service.isReady());
            verify(stmt).setQueryTimeout(3);
            verify(rs).close();
            verify(stmt).close();
            verify(conn).close();

            // Subsequent call within cache window should reuse cached UP result
            assertTrue(service.isReady());
            verify(ds, times(1)).getConnection();
        } finally {
            service.shutdown();
        }
    }

    @Test
    void returnsDownAndCachesFailureWhenDatabaseThrows() throws Exception {
        DataSource ds = mock(DataSource.class);
        when(ds.getConnection()).thenThrow(new SQLException("jdbc:mysql://secret-host:4000/db failed"));

        DatabaseReadinessService service = new DatabaseReadinessService(ds, 5000, 5000, 2, 2000);
        service.setApplicationReady(true);
        try {
            assertFalse(service.isReady());
            assertFalse(service.isReady());
            verify(ds, times(1)).getConnection();
        } finally {
            service.shutdown();
        }
    }

    @Test
    void returnsDownPromptlyWhenProbeExceedsDeadline() throws Exception {
        DataSource ds = mock(DataSource.class);
        CountDownLatch release = new CountDownLatch(1);
        when(ds.getConnection()).thenAnswer(inv -> {
            release.await(5, TimeUnit.SECONDS);
            return null;
        });

        DatabaseReadinessService service = new DatabaseReadinessService(ds, 5000, 2000, 2, 300);
        service.setApplicationReady(true);
        try {
            long start = System.currentTimeMillis();
            boolean ready = service.isReady();
            long elapsed = System.currentTimeMillis() - start;

            assertFalse(ready);
            assertTrue(elapsed < 1500, "Expected bounded timeout, took " + elapsed + "ms");
        } finally {
            release.countDown();
            service.shutdown();
        }
    }

    @Test
    void deduplicatesConcurrentDatabaseProbes() throws Exception {
        DataSource ds = mock(DataSource.class);
        Connection conn = mock(Connection.class);
        PreparedStatement stmt = mock(PreparedStatement.class);
        ResultSet rs = mock(ResultSet.class);
        AtomicInteger connectionCalls = new AtomicInteger();

        when(ds.getConnection()).thenAnswer(inv -> {
            connectionCalls.incrementAndGet();
            Thread.sleep(150);
            return conn;
        });
        when(conn.isClosed()).thenReturn(false);
        when(conn.prepareStatement("SELECT 1")).thenReturn(stmt);
        when(stmt.executeQuery()).thenReturn(rs);
        when(rs.next()).thenReturn(true);

        DatabaseReadinessService service = new DatabaseReadinessService(ds, 5000, 2000, 3, 2000);
        service.setApplicationReady(true);

        ExecutorService pool = Executors.newFixedThreadPool(5);
        try {
            List<Future<Boolean>> futures = pool.invokeAll(List.of(
                    service::isReady,
                    service::isReady,
                    service::isReady,
                    service::isReady,
                    service::isReady
            ));
            for (Future<Boolean> f : futures) {
                assertTrue(f.get(3, TimeUnit.SECONDS));
            }
            assertEquals(1, connectionCalls.get(), "Concurrent readiness probes should share one DB check");
        } finally {
            pool.shutdownNow();
            service.shutdown();
        }
    }
}
