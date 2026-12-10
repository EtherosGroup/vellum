package cn.etheros.vellum.session;

import cn.etheros.vellum.fixture.Account;
import cn.etheros.vellum.fixture.TestVellum;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionTest {

    @TempDir
    Path tempDir;

    private Vellum vellum;

    @BeforeEach
    void setUp() {
        vellum = TestVellum.create(tempDir.resolve("auth.db"), Account.class);
        vellum.schema().create();
    }

    @AfterEach
    void tearDown() {
        if (vellum != null) {
            vellum.close();
        }
    }

    @Test
    void insertsFindsUpdatesAndDeletes() {
        Account account = account("Steve");

        try (Session session = vellum.openSession()) {
            session.save(account);
        }
        assertNotNull(account.getId(), "自增主键未回填");

        try (Session session = vellum.openSession()) {
            Optional<Account> found = session.find(Account.class, account.getId());
            assertTrue(found.isPresent());
            assertEquals("Steve", found.get().getPlayerName());
            assertEquals(account.getPlayerUuid(), found.get().getPlayerUuid());
            assertEquals(account.getLastLoginAt(), found.get().getLastLoginAt());
            assertEquals(Account.Status.ACTIVE, found.get().getStatus());
            assertEquals(3, found.get().getLoginCount());
            assertFalse(found.get().isLocked());
            assertNull(found.get().getPlainPassword());
        }

        account.setPasswordHash("new-hash");
        account.setLoginCount(4);
        try (Session session = vellum.openSession()) {
            session.save(account);
        }

        try (Session session = vellum.openSession()) {
            Account updated = session.find(Account.class, account.getId()).orElseThrow(AssertionError::new);
            assertEquals("new-hash", updated.getPasswordHash());
            assertEquals(4, updated.getLoginCount());
            assertEquals(1L, session.count(Account.class));
            List<Account> all = session.findAll(Account.class);
            assertEquals(1, all.size());
        }

        try (Session session = vellum.openSession()) {
            assertTrue(session.delete(Account.class, account.getId()));
            assertFalse(session.delete(Account.class, account.getId()));
        }
        try (Session session = vellum.openSession()) {
            assertFalse(session.find(Account.class, account.getId()).isPresent());
            assertEquals(0L, session.count(Account.class));
        }
    }

    @Test
    void commitsTransaction() {
        try (Session session = vellum.openSession()) {
            session.transaction(transaction -> transaction.save(account("Committed")));
        }
        assertEquals(1L, count());
    }

    @Test
    void rollsBackTransactionOnException() {
        assertThrows(IllegalStateException.class, () -> {
            try (Session session = vellum.openSession()) {
                session.transaction(transaction -> {
                    transaction.save(account("Rollback"));
                    throw new IllegalStateException("boom");
                });
            }
        });
        assertEquals(0L, count());
    }

    private long count() {
        try (Session session = vellum.openSession()) {
            return session.count(Account.class);
        }
    }

    private static Account account(String playerName) {
        Account account = new Account();
        account.setPlayerName(playerName);
        account.setPlayerUuid(UUID.randomUUID());
        account.setPasswordHash("hash-" + playerName);
        account.setLastLoginAt(Instant.ofEpochMilli(1_700_000_000_000L));
        account.setStatus(Account.Status.ACTIVE);
        account.setLoginCount(3);
        account.setPlainPassword("not-persisted");
        return account;
    }
}
