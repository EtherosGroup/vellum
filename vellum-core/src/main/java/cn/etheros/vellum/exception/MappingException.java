package cn.etheros.vellum.exception;

/** 实体映射错误 */
public class MappingException extends VellumException {

    public MappingException(String message) {
        super(message);
    }

    public MappingException(String message, Throwable cause) {
        super(message, cause);
    }
}
