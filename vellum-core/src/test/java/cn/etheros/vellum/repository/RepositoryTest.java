package cn.etheros.vellum.repository;

import cn.etheros.vellum.fixture.Account;
import cn.etheros.vellum.fixture.TestVellum;
import cn.etheros.vellum.session.Vellum;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

class RepositoryTest {

    @TempDir
    Path tempDir;

    private Vellum vellum;
    private AccountRepository repository;

    @BeforeEach
    void setUp() {
        vellum = TestVellum.create(tempDir.resolve("repository.db"), Account.class);
        vellum.schema().create();
        repository = vellum.repository(AccountRepository.class);
    }

    @AfterEach
    void tearDown() {
        if (vellum != null) {
            vellum.close();
        }
    }

    @Test
    void supportsBaseCrudAndDerivedQueries() {
        Account account = account("Alex", false);
        Account saved = repository.save(account);
        assertNotNull(saved.getId());
        assertEquals(1L, repository.count());

        Optional<Account> byId = repository.findById(saved.getId());
        assertTrue(byId.isPresent());

        Optional<Account> byName = repository.findByPlayerName("Alex");
        assertTrue(byName.isPresent());
        assertEquals(saved.getId(), byName.get().getId());

        Account exact = repository.getByPlayerName("Alex");
        assertNotNull(exact);
        assertEquals(saved.getId(), exact.getId());
        assertNull(repository.getByPlayerName("Nobody"));

        assertTrue(repository.existsByPlayerName("Alex"));
        assertFalse(repository.existsByPlayerName("Nobody"));

        assertEquals(1L, repository.countByLocked(false));
        assertEquals(0L, repository.countByLocked(true));

        List<Account> active = repository.findAllByStatus(Account.Status.ACTIVE);
        assertEquals(1, active.size());

        assertEquals(1, repository.deleteByPlayerName("Alex"));
        assertEquals(0L, repository.count());
        assertFalse(repository.findByPlayerName("Alex").isPresent());
    }

    private static Account account(String playerName, boolean locked) {
        Account account = new Account();
        account.setPlayerName(playerName);
        account.setPlayerUuid(UUID.randomUUID());
        account.setPasswordHash("hash");
        account.setLastLoginAt(Instant.ofEpochMilli(1_700_000_000_000L));
        account.setStatus(locked ? Account.Status.LOCKED : Account.Status.ACTIVE);
        account.setLocked(locked);
        account.setLoginCount(1);
        return account;
    }
}
