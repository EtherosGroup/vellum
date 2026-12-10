package cn.etheros.vellum.exception;

/** Repository 方法解析与查询错误 */
public class QueryException extends VellumException {

    public QueryException(String message) {
        super(message);
    }

    public QueryException(String message, Throwable cause) {
        super(message, cause);
    }
}
