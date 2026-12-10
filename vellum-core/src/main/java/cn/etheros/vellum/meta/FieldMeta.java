package cn.etheros.vellum.meta;

import cn.etheros.vellum.exception.MappingException;

import java.lang.reflect.Field;

/** 持久化字段元数据 */
public final class FieldMeta {

    private final Field field;
    private final String propertyName;
    private final String columnName;
    private final Class<?> javaType;
    private final boolean primitive;
    private final int jdbcType;
    private final int length;
    private final boolean nullable;
    private final boolean unique;
    private final boolean id;
    private final boolean generated;

    FieldMeta(
            Field field,
            String propertyName,
            String columnName,
            Class<?> javaType,
            boolean primitive,
            int jdbcType,
            int length,
            boolean nullable,
            boolean unique,
            boolean id,
            boolean generated
    ) {
        this.field = field;
        this.propertyName = propertyName;
        this.columnName = columnName;
        this.javaType = javaType;
        this.primitive = primitive;
        this.jdbcType = jdbcType;
        this.length = length;
        this.nullable = nullable;
        this.unique = unique;
        this.id = id;
        this.generated = generated;
        try {
            field.setAccessible(true);
        } catch (RuntimeException e) {
            throw new MappingException("无法访问字段 " + field.getDeclaringClass().getName()
                    + "#" + field.getName(), e);
        }
    }

    public Object read(Object entity) {
        try {
            return field.get(entity);
        } catch (IllegalAccessException e) {
            throw new MappingException("读取字段失败: " + field.getName(), e);
        }
    }

    public void write(Object entity, Object value) {
        if (value == null && primitive) {
            // 基本类型忽略 null
            return;
        }
        try {
            field.set(entity, value);
        } catch (IllegalAccessException | IllegalArgumentException e) {
            throw new MappingException("写入字段失败: " + field.getName()
                    + "，值类型: " + (value == null ? "null" : value.getClass().getName()), e);
        }
    }

    public String getPropertyName() {
        return propertyName;
    }

    public String getColumnName() {
        return columnName;
    }

    public Class<?> getJavaType() {
        return javaType;
    }

    public boolean isPrimitive() {
        return primitive;
    }

    public int getJdbcType() {
        return jdbcType;
    }

    public int getLength() {
        return length;
    }

    public boolean isNullable() {
        return nullable;
    }

    public boolean isUnique() {
        return unique;
    }

    public boolean isId() {
        return id;
    }

    public boolean isGenerated() {
        return generated;
    }
}
