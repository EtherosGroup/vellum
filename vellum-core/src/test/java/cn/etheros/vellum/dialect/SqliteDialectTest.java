package cn.etheros.vellum.dialect;

import cn.etheros.vellum.fixture.Account;
import cn.etheros.vellum.meta.EntityMeta;
import cn.etheros.vellum.meta.Metamodel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteDialectTest {

    @Test
    void createsTableWithAutoIncrementPrimaryKey() {
        EntityMeta meta = Metamodel.of(Account.class).get(Account.class);
        String ddl = new SqliteDialect().createTable(meta);

        assertTrue(ddl.startsWith("CREATE TABLE IF NOT EXISTS \"auth_account\""));
        assertTrue(ddl.contains("\"id\" INTEGER PRIMARY KEY AUTOINCREMENT"));
        assertTrue(ddl.contains("\"player_name\" TEXT NOT NULL UNIQUE"));
        assertTrue(ddl.contains("\"locked\" INTEGER NOT NULL"));
    }
}
