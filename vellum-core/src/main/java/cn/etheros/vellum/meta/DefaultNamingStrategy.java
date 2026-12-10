package cn.etheros.vellum.meta;

import java.lang.reflect.Field;

/** 类名与字段名 snake_case 策略 */
public final class DefaultNamingStrategy implements NamingStrategy {

    @Override
    public String tableName(Class<?> entityClass) {
        return toSnakeCase(entityClass.getSimpleName());
    }

    @Override
    public String columnName(Field field) {
        return toSnakeCase(field.getName());
    }

    // PlayerName -> player_name
    // lastLoginAt -> last_login_at
    // playerUUID -> player_uuid
    public String toSnakeCase(String name) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        StringBuilder result = new StringBuilder(name.length() + 8);
        for (int i = 0; i < name.length(); i++) {
            char current = name.charAt(i);
            if (Character.isUpperCase(current)) {
                boolean previousLowerCaseOrDigit = i > 0
                        && (Character.isLowerCase(name.charAt(i - 1)) || Character.isDigit(name.charAt(i - 1)));
                boolean previousUpperCase = i > 0 && Character.isUpperCase(name.charAt(i - 1));
                boolean nextLowerCase = i + 1 < name.length() && Character.isLowerCase(name.charAt(i + 1));
                if (i > 0 && (previousLowerCaseOrDigit || (previousUpperCase && nextLowerCase))) {
                    result.append('_');
                }
                result.append(Character.toLowerCase(current));
            } else {
                result.append(current);
            }
        }
        return result.toString();
    }
}
