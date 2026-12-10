package cn.etheros.vellum.dialect;

import cn.etheros.vellum.meta.EntityMeta;

/** 数据库方言 */
public interface Dialect {

    String name();

    String quote(String identifier);

    String columnType(int jdbcType, int length);

    String createTable(EntityMeta entity);

    String limitOne(String sql);

    /** 连接池校验语句 */
    default String validationQuery() {
        return "SELECT 1";
    }

    /** 默认连接池大小 */
    default int defaultPoolSize() {
        return 10;
    }

    static Dialect sqlite() {
        return new SqliteDialect();
    }
}
