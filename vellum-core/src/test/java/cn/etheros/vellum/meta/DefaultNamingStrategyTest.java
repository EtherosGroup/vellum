package cn.etheros.vellum.meta;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DefaultNamingStrategyTest {

    private final DefaultNamingStrategy naming = new DefaultNamingStrategy();

    @Test
    void convertsClassAndFieldNamesToSnakeCase() {
        assertEquals("auth_account", naming.toSnakeCase("AuthAccount"));
        assertEquals("player_name", naming.toSnakeCase("playerName"));
        assertEquals("last_login_at", naming.toSnakeCase("lastLoginAt"));
        assertEquals("player_uuid", naming.toSnakeCase("playerUUID"));
    }
}
