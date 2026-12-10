package cn.etheros.vellum.pool;

import java.sql.SQLException;

/** 获取连接超时 */
public class PoolTimeoutException extends SQLException {

    public PoolTimeoutException(String reason) {
        super(reason);
    }
}
