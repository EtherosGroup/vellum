package cn.etheros.vellum.session;

import cn.etheros.vellum.dialect.Dialect;
import cn.etheros.vellum.exception.VellumException;
import cn.etheros.vellum.meta.EntityMeta;
import cn.etheros.vellum.meta.Metamodel;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 建表语句生成与执行，仅 CREATE TABLE IF NOT EXISTS */
public final class SchemaCreator {

    private final Metamodel metamodel;
    private final Dialect dialect;
    private final DataSource dataSource;

    SchemaCreator(Metamodel metamodel, Dialect dialect, DataSource dataSource) {
        this.metamodel = metamodel;
        this.dialect = dialect;
        this.dataSource = dataSource;
    }

    public List<String> ddl() {
        List<String> statements = new ArrayList<>();
        for (EntityMeta entity : metamodel.getEntities()) {
            statements.add(dialect.createTable(entity));
        }
        return Collections.unmodifiableList(statements);
    }

    public void create() {
        List<String> statements = ddl();
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        } catch (SQLException e) {
            throw new VellumException("建表失败", e);
        }
    }
}
