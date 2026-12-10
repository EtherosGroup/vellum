package cn.etheros.vellum.session;

/** 事务回调，异常回滚 */
@FunctionalInterface
public interface TransactionWork {

    void execute(Session session) throws Exception;
}
