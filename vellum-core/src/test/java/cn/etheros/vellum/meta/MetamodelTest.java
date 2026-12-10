package cn.etheros.vellum.meta;

import cn.etheros.vellum.annotation.Column;
import cn.etheros.vellum.annotation.Entity;
import cn.etheros.vellum.annotation.Id;
import cn.etheros.vellum.exception.MappingException;
import cn.etheros.vellum.fixture.Account;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetamodelTest {

    @Test
    void buildsAccountMetadata() {
        Metamodel metamodel = Metamodel.of(Account.class);
        EntityMeta meta = metamodel.get(Account.class);

        assertEquals("auth_account", meta.getTableName());
        assertEquals("Account", meta.getEntityName());
        assertTrue(meta.getId().isGenerated());
        assertEquals("player_name", meta.getField("playerName").getColumnName());
        assertEquals("last_login_at", meta.getField("lastLoginAt").getColumnName());
        assertTrue(meta.getField("playerName").isUnique());
        assertNotNull(meta.newInstance());
    }

    @Test
    void rejectsEntityWithoutId() {
        assertThrows(MappingException.class, () -> Metamodel.of(NoIdEntity.class));
    }

    @Test
    void rejectsUnsupportedFieldType() {
        assertThrows(MappingException.class, () -> Metamodel.of(UnsupportedTypeEntity.class));
    }

    @Test
    void rejectsFinalField() {
        assertThrows(MappingException.class, () -> Metamodel.of(FinalFieldEntity.class));
    }

    @Test
    void rejectsDuplicateColumnName() {
        assertThrows(MappingException.class, () -> Metamodel.of(DuplicateColumnEntity.class));
    }

    @Test
    void rejectsMissingNoArgConstructor() {
        assertThrows(MappingException.class, () -> Metamodel.of(NoConstructorEntity.class));
    }

    @Entity
    static class NoIdEntity {
        private String name;
    }

    @Entity
    static class UnsupportedTypeEntity {
        @Id
        private Long id;
        private BigDecimal amount;
    }

    @Entity
    static class FinalFieldEntity {
        @Id
        private Long id;
        private final String name = "fixed";
    }

    @Entity
    static class DuplicateColumnEntity {
        @Id
        private Long id;
        @Column(name = "same_column")
        private String first;
        @Column(name = "same_column")
        private String second;
    }

    @Entity
    static class NoConstructorEntity {
        @Id
        private Long id;

        NoConstructorEntity(String value) {
        }
    }
}
