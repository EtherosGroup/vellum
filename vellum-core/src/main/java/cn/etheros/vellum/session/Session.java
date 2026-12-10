package cn.etheros.vellum.session;

import cn.etheros.vellum.exception.QueryException;
import cn.etheros.vellum.exception.VellumException;
import cn.etheros.vellum.meta.EntityMeta;
import cn.etheros.vellum.meta.FieldMeta;
import cn.etheros.vellum.meta.Metamodel;
import cn.etheros.vellum.meta.Values;
import cn.etheros.vellum.sql.SqlGenerator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/*
 * 数据库会话
 *
 * 持有一个池化连接，负责 CRUD 与事务
 * 非线程安全；Repository 每次调用开关 Session，可跨线程
 */
public final class Session implements AutoCloseable {

    private final Connection connection;
    private final Metamodel metamodel;
    private final SqlGenerator sqlGenerator;

    private boolean closed;
    private int transactionDepth;

    Session(Connection connection, Metamodel metamodel, SqlGenerator sqlGenerator) {
        this.connection = connection;
        this.metamodel = metamodel;
        this.sqlGenerator = sqlGenerator;
    }

    /** id 为空或自增主键为 0 时插入，其余更新 */
    public <T> T save(T entity) {
        ensureOpen();
        if (entity == null) {
            throw new IllegalArgumentException("entity 为 null");
        }
        EntityMeta meta = metamodel.get(entity.getClass());
        Object id = meta.getIdValue(entity);
        boolean generated = meta.getId().isGenerated();
        boolean insert = id == null || (generated && isZero(id));

        if (insert && !generated && id == null) {
            throw new VellumException("非自增主键为空: " + meta.getEntityName()
                    + "#" + meta.getId().getPropertyName());
        }
        if (insert) {
            insert(meta, entity);
        } else {
            update(meta, entity);
        }
        return entity;
    }

    public <T> Optional<T> find(Class<T> entityClass, Object id) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        String sql = sqlGenerator.selectById(meta);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Values.bind(statement, 1, meta.getId(), id);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(map(resultSet, meta, entityClass));
            }
        } catch (SQLException e) {
            throw new VellumException("按主键查询失败: " + meta.getEntityName(), e);
        }
    }

    public <T> List<T> findAll(Class<T> entityClass) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        String sql = sqlGenerator.selectAll(meta);
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            List<T> result = new ArrayList<>();
            while (resultSet.next()) {
                result.add(map(resultSet, meta, entityClass));
            }
            return result;
        } catch (SQLException e) {
            throw new VellumException("全表查询失败: " + meta.getEntityName(), e);
        }
    }

    public boolean delete(Class<?> entityClass, Object id) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        String sql = sqlGenerator.deleteById(meta);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Values.bind(statement, 1, meta.getId(), id);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new VellumException("删除失败: " + meta.getEntityName(), e);
        }
    }

    public long count(Class<?> entityClass) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        String sql = sqlGenerator.countAll(meta);
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() ? resultSet.getLong(1) : 0L;
        } catch (SQLException e) {
            throw new VellumException("统计失败: " + meta.getEntityName(), e);
        }
    }

    public <T> Optional<T> findOneBy(Class<T> entityClass, String property, Object value) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        FieldMeta field = requireField(meta, property);
        String sql = sqlGenerator.findBy(meta, field, true);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Values.bind(statement, 1, field, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(map(resultSet, meta, entityClass));
            }
        } catch (SQLException e) {
            throw new VellumException("按 " + property + " 查询失败: " + meta.getEntityName(), e);
        }
    }

    public <T> List<T> findAllBy(Class<T> entityClass, String property, Object value) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        FieldMeta field = requireField(meta, property);
        String sql = sqlGenerator.findBy(meta, field, false);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Values.bind(statement, 1, field, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<T> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(map(resultSet, meta, entityClass));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new VellumException("按 " + property + " 查询失败: " + meta.getEntityName(), e);
        }
    }

    public boolean existsBy(Class<?> entityClass, String property, Object value) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        FieldMeta field = requireField(meta, property);
        String sql = sqlGenerator.existsBy(meta, field);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Values.bind(statement, 1, field, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException e) {
            throw new VellumException("exists 查询失败: " + meta.getEntityName(), e);
        }
    }

    public long countBy(Class<?> entityClass, String property, Object value) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        FieldMeta field = requireField(meta, property);
        String sql = sqlGenerator.countBy(meta, field);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Values.bind(statement, 1, field, value);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? resultSet.getLong(1) : 0L;
            }
        } catch (SQLException e) {
            throw new VellumException("count 查询失败: " + meta.getEntityName(), e);
        }
    }

    public long deleteBy(Class<?> entityClass, String property, Object value) {
        ensureOpen();
        EntityMeta meta = metamodel.get(entityClass);
        FieldMeta field = requireField(meta, property);
        String sql = sqlGenerator.deleteBy(meta, field);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            Values.bind(statement, 1, field, value);
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new VellumException("delete 查询失败: " + meta.getEntityName(), e);
        }
    }

    /** 事务执行，嵌套加入外层 */
    public void transaction(TransactionWork work) {
        ensureOpen();
        if (work == null) {
            throw new IllegalArgumentException("work 为 null");
        }
        if (transactionDepth > 0) {
            runWork(work);
            return;
        }

        boolean previousAutoCommit;
        try {
            previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
        } catch (SQLException e) {
            throw new VellumException("开启事务失败", e);
        }

        transactionDepth++;
        try {
            work.execute(this);
            connection.commit();
        } catch (Throwable t) {
            try {
                connection.rollback();
            } catch (SQLException rollbackError) {
                t.addSuppressed(rollbackError);
            }
            if (t instanceof RuntimeException) {
                throw (RuntimeException) t;
            }
            if (t instanceof Error) {
                throw (Error) t;
            }
            throw new VellumException("事务执行失败", t);
        } finally {
            transactionDepth--;
            try {
                connection.setAutoCommit(previousAutoCommit);
            } catch (SQLException ignored) {
                // 连接池归还时重置
            }
        }
    }

    private void runWork(TransactionWork work) {
        try {
            work.execute(this);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new VellumException("事务执行失败", e);
        }
    }

    private void insert(EntityMeta meta, Object entity) {
        String sql = sqlGenerator.insert(meta);
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            for (FieldMeta field : meta.getFields()) {
                if (field.isGenerated()) {
                    continue;
                }
                Values.bind(statement, index++, field, field.read(entity));
            }
            statement.executeUpdate();

            if (meta.getId().isGenerated()) {
                Object key = readGeneratedKey(statement, meta.getId().getJavaType());
                meta.getId().write(entity, key);
            }
        } catch (SQLException e) {
            throw new VellumException("插入失败: " + meta.getEntityName(), e);
        }
    }

    private void update(EntityMeta meta, Object entity) {
        String sql = sqlGenerator.update(meta);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            for (FieldMeta field : meta.getFields()) {
                if (field.isId()) {
                    continue;
                }
                Values.bind(statement, index++, field, field.read(entity));
            }
            Values.bind(statement, index, meta.getId(), meta.getIdValue(entity));

            if (statement.executeUpdate() == 0) {
                throw new VellumException("更新失败，记录不存在: " + meta.getEntityName()
                        + "#" + meta.getIdValue(entity));
            }
        } catch (SQLException e) {
            throw new VellumException("更新失败: " + meta.getEntityName(), e);
        }
    }

    private static Object readGeneratedKey(PreparedStatement statement, Class<?> idType) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new VellumException("插入成功但未获取到自增主键");
            }
            long value = keys.getLong(1);
            if (keys.wasNull()) {
                throw new VellumException("自增主键为 null");
            }
            if (idType == Long.class) {
                return value;
            }
            if (idType == Integer.class) {
                return (int) value;
            }
            throw new VellumException("不支持的自增主键类型: " + idType.getName());
        }
    }

    private <T> T map(ResultSet resultSet, EntityMeta meta, Class<T> entityClass) throws SQLException {
        Object instance = meta.newInstance();
        int index = 1;
        for (FieldMeta field : meta.getFields()) {
            Object value = Values.read(resultSet, index++, field);
            field.write(instance, value);
        }
        return entityClass.cast(instance);
    }

    private static FieldMeta requireField(EntityMeta meta, String property) {
        FieldMeta field = meta.getField(property);
        if (field == null) {
            throw new QueryException("实体 " + meta.getEntityName() + " 没有属性 " + property
                    + "，可用属性: " + meta.getPropertyNames());
        }
        return field;
    }

    private static boolean isZero(Object value) {
        return value instanceof Number && ((Number) value).longValue() == 0L;
    }

    private void ensureOpen() {
        if (closed) {
            throw new VellumException("Session 已关闭");
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            if (!connection.getAutoCommit()) {
                connection.rollback();
            }
        } catch (SQLException ignored) {
            // 关闭阶段忽略
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            // 失效连接由连接池销毁
        }
    }
}
