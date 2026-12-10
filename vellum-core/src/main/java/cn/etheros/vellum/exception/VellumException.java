package cn.etheros.vellum.exception;

/** 运行时异常基类 */
public class VellumException extends RuntimeException {

    public VellumException(String message) {
        super(message);
    }

    public VellumException(String message, Throwable cause) {
        super(message, cause);
    }
}
