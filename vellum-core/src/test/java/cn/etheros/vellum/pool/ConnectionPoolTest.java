package cn.etheros.vellum.pool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionPoolTest {

    @Test
    void borrowsAndReturnsConnection(@TempDir Path tempDir) throws Exception {
        try (ConnectionPool pool = new ConnectionPool(config(tempDir, 2, 1_000L))) {
            Connection first = pool.getConnection();
            assertEquals(1, pool.getActiveCount());
            assertEquals(0, pool.getIdleCount());

            first.close();
            assertEquals(0, pool.getActiveCount());
            assertEquals(1, pool.getIdleCount());

            try (Connection second = pool.getConnection()) {
                assertFalse(second.isClosed());
            }
            assertEquals(0, pool.getActiveCount());
            assertEquals(1, pool.getIdleCount());
        }
    }

    @Test
    void timesOutWhenPoolIsExhausted(@TempDir Path tempDir) throws Exception {
        try (ConnectionPool pool = new ConnectionPool(config(tempDir, 1, 150L))) {
            Connection held = pool.getConnection();

            long startedAt = System.nanoTime();
            assertThrows(PoolTimeoutException.class, pool::getConnection);
            long elapsedMillis = (System.nanoTime() - startedAt) / 1_000_000L;
            assertTrue(elapsedMillis >= 100L, "实际等待 " + elapsedMillis + " ms");

            held.close();
        }
    }

    @Test
    void returningConnectionWakesWaiter(@TempDir Path tempDir) throws Exception {
        try (ConnectionPool pool = new ConnectionPool(config(tempDir, 1, 2_000L))) {
            Connection held = pool.getConnection();
            ExecutorService executor = Executors.newSingleThreadExecutor();
            try {
                Future<Connection> waiting = executor.submit(() -> pool.getConnection());
                Thread.sleep(100L);
                assertFalse(waiting.isDone(), "连接提前借出");

                held.close();

                try (Connection borrowed = waiting.get(2, TimeUnit.SECONDS)) {
                    assertFalse(borrowed.isClosed());
                }
            } finally {
                executor.shutdownNow();
            }
        }
    }

    @Test
    void rejectsAfterCloseAndCloseIsIdempotent(@TempDir Path tempDir) throws Exception {
        ConnectionPool pool = new ConnectionPool(config(tempDir, 1, 100L));
        pool.close();

        assertTrue(pool.isClosed());
        assertThrows(SQLException.class, pool::getConnection);
        pool.close();
    }

    private static PoolConfig config(Path directory, int maxSize, long borrowTimeoutMillis) {
        return PoolConfig.builder()
                .jdbcUrl("jdbc:sqlite:" + directory.resolve("pool.db").toAbsolutePath())
                .driverClassName("org.sqlite.JDBC")
                .maxSize(maxSize)
                .borrowTimeoutMillis(borrowTimeoutMillis)
                .idleTimeoutMillis(60_000L)
                .maxLifetimeMillis(120_000L)
                .validationQuery("SELECT 1")
                .build();
    }
}
