package cn.etheros.vellum.dialect;

import cn.etheros.vellum.exception.MappingException;
import cn.etheros.vellum.meta.EntityMeta;
import cn.etheros.vellum.meta.FieldMeta;

import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/** SQLite 方言 */
public final class SqliteDialect implements Dialect {

    @Override
    public String name() {
        return "SQLite";
    }

    private static final char QUOTE = '"';

    @Override
    public String quote(String identifier) {
        return QUOTE + identifier + QUOTE;
    }

    @Override
    public String columnType(int jdbcType, int length) {
        switch (jdbcType) {
            case Types.VARCHAR:
            case Types.CHAR:
            case Types.LONGVARCHAR:
                return "TEXT";
            case Types.BIGINT:
            case Types.INTEGER:
            case Types.SMALLINT:
            case Types.TINYINT:
            case Types.BOOLEAN:
            case Types.BIT:
                return "INTEGER";
            case Types.DOUBLE:
            case Types.FLOAT:
            case Types.REAL:
                return "REAL";
            case Types.BLOB:
            case Types.VARBINARY:
            case Types.LONGVARBINARY:
                return "BLOB";
            default:
                throw new MappingException("SQLite 不支持的 JDBC 类型: " + jdbcType);
        }
    }

    @Override
    public String createTable(EntityMeta entity) {
        List<String> definitions = new ArrayList<>();
        FieldMeta id = entity.getId();

        if (id.isGenerated()) {
            definitions.add(quote(id.getColumnName()) + " INTEGER PRIMARY KEY AUTOINCREMENT");
        } else {
            definitions.add(quote(id.getColumnName()) + " "
                    + columnType(id.getJdbcType(), id.getLength()) + " NOT NULL PRIMARY KEY");
        }

        for (FieldMeta field : entity.getFields()) {
            if (field.isId()) {
                continue;
            }
            StringBuilder definition = new StringBuilder();
            definition.append(quote(field.getColumnName()))
                    .append(' ')
                    .append(columnType(field.getJdbcType(), field.getLength()));
            if (!field.isNullable()) {
                definition.append(" NOT NULL");
            }
            if (field.isUnique()) {
                definition.append(" UNIQUE");
            }
            definitions.add(definition.toString());
        }

        return "CREATE TABLE IF NOT EXISTS " + table(entity)
                + " (" + String.join(", ", definitions) + ")";
    }

    @Override
    public String limitOne(String sql) {
        return sql + " LIMIT 1";
    }

    @Override
    public int defaultPoolSize() {
        return 1;
    }

    private String table(EntityMeta entity) {
        if (entity.getSchema().isEmpty()) {
            return quote(entity.getTableName());
        }
        return quote(entity.getSchema()) + "." + quote(entity.getTableName());
    }
}
