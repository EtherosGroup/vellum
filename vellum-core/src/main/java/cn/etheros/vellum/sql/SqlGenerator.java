package cn.etheros.vellum.sql;

import cn.etheros.vellum.dialect.Dialect;
import cn.etheros.vellum.exception.MappingException;
import cn.etheros.vellum.meta.EntityMeta;
import cn.etheros.vellum.meta.FieldMeta;

import java.util.ArrayList;
import java.util.List;

/** CRUD SQL 生成，值走占位符 */
public final class SqlGenerator {

    private final Dialect dialect;

    public SqlGenerator(Dialect dialect) {
        this.dialect = dialect;
    }

    public String insert(EntityMeta entity) {
        List<String> columns = new ArrayList<>();
        List<String> placeholders = new ArrayList<>();
        for (FieldMeta field : entity.getFields()) {
            if (field.isGenerated()) {
                continue;
            }
            columns.add(dialect.quote(field.getColumnName()));
            placeholders.add("?");
        }
        if (columns.isEmpty()) {
            throw new MappingException("实体没有可插入的字段: " + entity.getEntityName());
        }
        return "INSERT INTO " + table(entity)
                + " (" + String.join(", ", columns) + ")"
                + " VALUES (" + String.join(", ", placeholders) + ")";
    }

    public String update(EntityMeta entity) {
        List<String> assignments = new ArrayList<>();
        for (FieldMeta field : entity.getFields()) {
            if (field.isId()) {
                continue;
            }
            assignments.add(dialect.quote(field.getColumnName()) + " = ?");
        }
        if (assignments.isEmpty()) {
            throw new MappingException("实体没有可更新的字段: " + entity.getEntityName());
        }
        return "UPDATE " + table(entity)
                + " SET " + String.join(", ", assignments)
                + " WHERE " + dialect.quote(entity.getId().getColumnName()) + " = ?";
    }

    public String selectById(EntityMeta entity) {
        return "SELECT " + columns(entity) + " FROM " + table(entity)
                + " WHERE " + dialect.quote(entity.getId().getColumnName()) + " = ?";
    }

    public String selectAll(EntityMeta entity) {
        return "SELECT " + columns(entity) + " FROM " + table(entity);
    }

    public String deleteById(EntityMeta entity) {
        return "DELETE FROM " + table(entity)
                + " WHERE " + dialect.quote(entity.getId().getColumnName()) + " = ?";
    }

    public String countAll(EntityMeta entity) {
        return "SELECT COUNT(*) FROM " + table(entity);
    }

    public String findBy(EntityMeta entity, FieldMeta field, boolean single) {
        String sql = "SELECT " + columns(entity) + " FROM " + table(entity)
                + " WHERE " + dialect.quote(field.getColumnName()) + " = ?";
        return single ? dialect.limitOne(sql) : sql;
    }

    public String existsBy(EntityMeta entity, FieldMeta field) {
        return dialect.limitOne("SELECT 1 FROM " + table(entity)
                + " WHERE " + dialect.quote(field.getColumnName()) + " = ?");
    }

    public String countBy(EntityMeta entity, FieldMeta field) {
        return "SELECT COUNT(*) FROM " + table(entity)
                + " WHERE " + dialect.quote(field.getColumnName()) + " = ?";
    }

    public String deleteBy(EntityMeta entity, FieldMeta field) {
        return "DELETE FROM " + table(entity)
                + " WHERE " + dialect.quote(field.getColumnName()) + " = ?";
    }

    private String columns(EntityMeta entity) {
        List<String> columns = new ArrayList<>();
        for (FieldMeta field : entity.getFields()) {
            columns.add(dialect.quote(field.getColumnName()));
        }
        return String.join(", ", columns);
    }

    private String table(EntityMeta entity) {
        if (entity.getSchema().isEmpty()) {
            return dialect.quote(entity.getTableName());
        }
        return dialect.quote(entity.getSchema()) + "." + dialect.quote(entity.getTableName());
    }
}
