package cn.etheros.vellum.repository;

import cn.etheros.vellum.fixture.Account;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends Repository<Account, Long> {

    Optional<Account> findByPlayerName(String playerName);

    Account getByPlayerName(String playerName);

    List<Account> findAllByStatus(Account.Status status);

    boolean existsByPlayerName(String playerName);

    long countByLocked(boolean locked);

    int deleteByPlayerName(String playerName);
}
