package cn.etheros.vellum.fixture;

import cn.etheros.vellum.annotation.Column;
import cn.etheros.vellum.annotation.Entity;
import cn.etheros.vellum.annotation.GeneratedValue;
import cn.etheros.vellum.annotation.Id;
import cn.etheros.vellum.annotation.Table;
import cn.etheros.vellum.annotation.Transient;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "auth_account")
public class Account {

    @Id
    @GeneratedValue
    private Long id;

    @Column(name = "player_name", nullable = false, unique = true)
    private String playerName;

    @Column(name = "player_uuid")
    private UUID playerUuid;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @Column(name = "locked", nullable = false)
    private boolean locked;

    @Column(name = "status")
    private Status status;

    @Column(name = "login_count", nullable = false)
    private int loginCount;

    @Transient
    private String plainPassword;

    public Account() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public void setPlayerUuid(UUID playerUuid) {
        this.playerUuid = playerUuid;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(Instant lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
    }

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public int getLoginCount() {
        return loginCount;
    }

    public void setLoginCount(int loginCount) {
        this.loginCount = loginCount;
    }

    public String getPlainPassword() {
        return plainPassword;
    }

    public void setPlainPassword(String plainPassword) {
        this.plainPassword = plainPassword;
    }

    public enum Status {
        ACTIVE,
        LOCKED
    }
}
