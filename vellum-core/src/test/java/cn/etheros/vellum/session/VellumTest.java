package cn.etheros.vellum.session;

import cn.etheros.vellum.dialect.Dialect;
import cn.etheros.vellum.fixture.Account;
import cn.etheros.vellum.pool.ConnectionPool;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VellumTest {

    @Test
    void sqliteDialectDefaultsToOneConnection(@TempDir Path tempDir) {
        try (Vellum vellum = Vellum.builder()
                .jdbcUrl("jdbc:sqlite:" + tempDir.resolve("defaults.db").toAbsolutePath())
                .driverClassName("org.sqlite.JDBC")
                .dialect(Dialect.sqlite())
                .addEntity(Account.class)
                .build()) {

            assertEquals(1, ((ConnectionPool) vellum.dataSource()).getMaxSize());
            assertEquals("SQLite", vellum.dialect().name());
            assertEquals(1, vellum.schema().ddl().size());
        }
    }
}
