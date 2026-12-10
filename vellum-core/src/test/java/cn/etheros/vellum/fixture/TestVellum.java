package cn.etheros.vellum.fixture;

import cn.etheros.vellum.dialect.Dialect;
import cn.etheros.vellum.session.Vellum;

import java.nio.file.Path;

/** 测试用 Vellum 实例 */
public final class TestVellum {

    private TestVellum() {
    }

    public static Vellum create(Path database, Class<?>... entities) {
        return Vellum.builder()
                .jdbcUrl("jdbc:sqlite:" + database.toAbsolutePath())
                .driverClassName("org.sqlite.JDBC")
                .dialect(Dialect.sqlite())
                .maxPoolSize(1)
                .validationQuery("SELECT 1")
                .addEntity(entities)
                .build();
    }
}
