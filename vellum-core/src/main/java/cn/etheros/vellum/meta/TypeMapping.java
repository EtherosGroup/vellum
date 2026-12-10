package cn.etheros.vellum.meta;

import cn.etheros.vellum.exception.MappingException;

import java.sql.Types;
import java.time.Instant;
import java.util.UUID;

// Java 类型到 JDBC 类型映射
final class TypeMapping {

    private TypeMapping() {
    }

    static Class<?> wrap(Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        }
        if (type == long.class) {
            return Long.class;
        }
        if (type == int.class) {
            return Integer.class;
        }
        if (type == boolean.class) {
            return Boolean.class;
        }
        if (type == double.class) {
            return Double.class;
        }
        throw new MappingException("不支持的原始类型: " + type.getName());
    }

    static int jdbcType(Class<?> type) {
        if (type == String.class) {
            return Types.VARCHAR;
        }
        if (type == Long.class) {
            return Types.BIGINT;
        }
        if (type == Integer.class) {
            return Types.INTEGER;
        }
        if (type == Boolean.class) {
            return Types.BOOLEAN;
        }
        if (type == Double.class) {
            return Types.DOUBLE;
        }
        if (type == UUID.class) {
            return Types.VARCHAR;
        }
        if (type == Instant.class) {
            return Types.BIGINT;
        }
        if (type.isEnum()) {
            return Types.VARCHAR;
        }
        throw new MappingException("不支持的字段类型: " + type.getName()
                + "（第一阶段支持 String/long/int/boolean/double/UUID/Instant/enum）");
    }

    static boolean isIntegral(Class<?> type) {
        return type == Long.class || type == Integer.class;
    }
}
