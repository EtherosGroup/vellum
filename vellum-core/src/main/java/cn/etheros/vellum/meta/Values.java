package cn.etheros.vellum.meta;

import cn.etheros.vellum.exception.MappingException;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

/** Java 值与 JDBC 参数/结果集转换 */
public final class Values {

    private Values() {
    }

    public static void bind(PreparedStatement statement, int index, FieldMeta field, Object value)
            throws SQLException {
        if (value == null) {
            statement.setNull(index, field.getJdbcType());
            return;
        }

        Class<?> type = field.getJavaType();
        if (type == String.class) {
            statement.setString(index, value.toString());
        } else if (type == Long.class) {
            statement.setLong(index, toNumber(value).longValue());
        } else if (type == Integer.class) {
            statement.setInt(index, toNumber(value).intValue());
        } else if (type == Boolean.class) {
            statement.setBoolean(index, toBoolean(value));
        } else if (type == Double.class) {
            statement.setDouble(index, toNumber(value).doubleValue());
        } else if (type == UUID.class) {
            statement.setString(index, value.toString());
        } else if (type == Instant.class) {
            statement.setLong(index, ((Instant) value).toEpochMilli());
        } else if (type.isEnum()) {
            statement.setString(index, ((Enum<?>) value).name());
        } else {
            throw new MappingException("不支持的字段类型: " + type.getName());
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Object read(ResultSet resultSet, int index, FieldMeta field) throws SQLException {
        Class<?> type = field.getJavaType();
        if (type == String.class) {
            return resultSet.getString(index);
        }
        if (type == Long.class) {
            long value = resultSet.getLong(index);
            return resultSet.wasNull() ? null : value;
        }
        if (type == Integer.class) {
            int value = resultSet.getInt(index);
            return resultSet.wasNull() ? null : value;
        }
        if (type == Boolean.class) {
            boolean value = resultSet.getBoolean(index);
            return resultSet.wasNull() ? null : value;
        }
        if (type == Double.class) {
            double value = resultSet.getDouble(index);
            return resultSet.wasNull() ? null : value;
        }
        if (type == UUID.class) {
            String value = resultSet.getString(index);
            return value == null ? null : UUID.fromString(value);
        }
        if (type == Instant.class) {
            long value = resultSet.getLong(index);
            return resultSet.wasNull() ? null : Instant.ofEpochMilli(value);
        }
        if (type.isEnum()) {
            String value = resultSet.getString(index);
            return value == null ? null : Enum.valueOf((Class<Enum>) type, value);
        }
        throw new MappingException("不支持的字段类型: " + type.getName());
    }

    private static Number toNumber(Object value) {
        if (value instanceof Number) {
            return (Number) value;
        }
        return Long.parseLong(value.toString());
    }

    private static boolean toBoolean(Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue() != 0L;
        }
        return Boolean.parseBoolean(value.toString());
    }
}
