package cn.etheros.vellum.meta;

import java.lang.reflect.Field;

/** 表名与列名命名策略 */
public interface NamingStrategy {

    String tableName(Class<?> entityClass);

    String columnName(Field field);
}
