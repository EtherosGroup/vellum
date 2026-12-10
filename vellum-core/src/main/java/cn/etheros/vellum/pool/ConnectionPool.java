package cn.etheros.vellum.pool;

import cn.etheros.vellum.exception.VellumException;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.Statement;
import java.util.Properties;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/*
 * 固定上限连接池
 *
 * permits 为可借出配额，借用前获取，归还时释放
 * 物理连接只在空闲队列为空时创建，已借出与空闲总数不超过上限
 * 归还释放配额，唤醒等待线程
 * 驱动经 Driver.connect 加载，不经过 DriverManager
 * Bukkit 插件类加载器通常不在 TCCL 上
 */
public final class ConnectionPool implements DataSource, AutoCloseable {

    private static final Logger LOGGER = Logger.getLogger("Vellum");

    private final PoolConfig config;
    private final Driver driver;
    private final Semaphore permits;
    private final Queue<PooledResource> idle = new ConcurrentLinkedQueue<>();
    private final ScheduledExecutorService housekeeper;

    private volatile boolean closed;
    private volatile PrintWriter logWriter;
    private volatile int loginTimeout;

    public ConnectionPool(PoolConfig config) {
        this.config = config;
        this.driver = loadDriver(config.getDriverClassName());
        this.permits = new Semaphore(config.getMaxSize(), true);
        this.housekeeper = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, config.getPoolName() + "-housekeeper");
            thread.setDaemon(true);
            return thread;
        });
        long period = Math.min(30_000L, Math.max(1_000L, config.getIdleTimeoutMillis() / 2));
        this.housekeeper.scheduleWithFixedDelay(this::evictIdle, period, period, TimeUnit.MILLISECONDS);
    }

    @Override
    public Connection getConnection() throws SQLException {
        return borrow();
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return borrow();
    }

    private Connection borrow() throws SQLException {
        ensureOpen();
        long remaining = TimeUnit.MILLISECONDS.toNanos(config.getBorrowTimeoutMillis());
        boolean acquired;
        try {
            acquired = permits.tryAcquire(remaining, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("等待连接时线程被中断", e);
        }
        if (!acquired) {
            throw new PoolTimeoutException("获取连接超时（" + config.getBorrowTimeoutMillis()
                    + " ms，池上限 " + config.getMaxSize() + "）");
        }
        if (closed) {
            permits.release();
            throw new SQLException("连接池已关闭");
        }

        try {
            while (true) {
                PooledResource resource = idle.poll();
                if (resource != null && closed) {
                    closePhysical(resource);
                    permits.release();
                    throw new SQLException("连接池已关闭");
                }
                if (resource == null) {
                    Connection connection = openConnection();
                    if (closed) {
                        try {
                            connection.close();
                        } catch (SQLException ignored) {
                            // 关闭阶段忽略
                        }
                        permits.release();
                        throw new SQLException("连接池已关闭");
                    }
                    return wrap(new PooledResource(connection));
                }
                if (resource.destroyed.get() || isExpired(resource) || !safeIsValid(resource)) {
                    closePhysical(resource);
                    continue;
                }
                resource.lastUsedAt = System.currentTimeMillis();
                return wrap(resource);
            }
        } catch (SQLException e) {
            permits.release();
            throw e;
        } catch (RuntimeException e) {
            permits.release();
            throw e;
        } catch (Error e) {
            permits.release();
            throw e;
        }
    }

    private Connection openConnection() throws SQLException {
        Properties properties = new Properties();
        if (config.getUsername() != null) {
            properties.setProperty("user", config.getUsername());
        }
        if (config.getPassword() != null) {
            properties.setProperty("password", config.getPassword());
        }
        Connection connection = driver.connect(config.getJdbcUrl(), properties);
        if (connection == null) {
            throw new SQLException("JDBC 驱动不接受该 URL: " + config.getJdbcUrl());
        }
        try {
            connection.setAutoCommit(true);
        } catch (SQLException e) {
            try {
                connection.close();
            } catch (SQLException ignored) {
                // 初始化失败时关闭
            }
            throw e;
        }
        return connection;
    }

    private boolean isValid(PooledResource resource) {
        Connection connection = resource.connection;
        try {
            if (connection.isValid(config.getValidationTimeoutSeconds())) {
                return true;
            }
            // isValid 返回 false 时回退校验语句
        } catch (SQLException | AbstractMethodError ignored) {
            // 驱动未实现 isValid 时回退校验语句
        }

        String validationQuery = config.getValidationQuery();
        if (validationQuery != null && !validationQuery.trim().isEmpty()) {
            try (Statement statement = connection.createStatement();
                 ResultSet resultSet = statement.executeQuery(validationQuery)) {
                return true;
            } catch (SQLException e) {
                LOGGER.log(Level.FINE, "连接校验失败", e);
                return false;
            }
        }

        try {
            return !connection.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

    private boolean safeIsValid(PooledResource resource) {
        try {
            return isValid(resource);
        } catch (RuntimeException e) {
            LOGGER.log(Level.FINE, "连接校验异常", e);
            return false;
        }
    }

    private boolean isExpired(PooledResource resource) {
        return System.currentTimeMillis() - resource.createdAt > config.getMaxLifetimeMillis();
    }

    private void returnToPool(PooledResource resource) {
        if (resource.destroyed.get()) {
            return;
        }
        if (closed) {
            closePhysical(resource);
            permits.release();
            return;
        }
        try {
            reset(resource.connection);
        } catch (SQLException e) {
            closePhysical(resource);
            permits.release();
            return;
        }
        resource.lastUsedAt = System.currentTimeMillis();
        idle.offer(resource);
        permits.release();
        // close 后补查 idle
        if (closed && idle.remove(resource)) {
            closePhysical(resource);
        }
    }

    private void reset(Connection connection) throws SQLException {
        if (!connection.getAutoCommit()) {
            connection.rollback();
            connection.setAutoCommit(true);
        }
        try {
            if (connection.isReadOnly()) {
                connection.setReadOnly(false);
            }
        } catch (SQLException ignored) {
            // 驱动不支持 readOnly 切换
        }
    }

    // 关闭物理连接，配额由调用方释放
    private void closePhysical(PooledResource resource) {
        if (!resource.destroyed.compareAndSet(false, true)) {
            return;
        }
        try {
            resource.connection.close();
        } catch (SQLException e) {
            LOGGER.log(Level.FINE, "关闭物理连接失败", e);
        }
    }

    private Connection wrap(PooledResource resource) {
        return (Connection) Proxy.newProxyInstance(
                ConnectionPool.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                new PooledConnectionHandler(resource)
        );
    }

    private void evictIdle() {
        long now = System.currentTimeMillis();
        for (PooledResource resource : idle) {
            if (resource.destroyed.get()) {
                idle.remove(resource);
                continue;
            }
            boolean idleTooLong = now - resource.lastUsedAt > config.getIdleTimeoutMillis();
            boolean tooOld = now - resource.createdAt > config.getMaxLifetimeMillis();
            if ((idleTooLong || tooOld) && idle.remove(resource)) {
                closePhysical(resource);
            }
        }
    }

    private void ensureOpen() throws SQLException {
        if (closed) {
            throw new SQLException("连接池已关闭");
        }
    }

    private static Driver loadDriver(String driverClassName) {
        try {
            Class<?> type = Class.forName(driverClassName, true, ConnectionPool.class.getClassLoader());
            return (Driver) type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException | ClassCastException e) {
            throw new VellumException("加载 JDBC 驱动失败: " + driverClassName, e);
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        housekeeper.shutdownNow();
        PooledResource resource;
        while ((resource = idle.poll()) != null) {
            closePhysical(resource);
        }
    }

    public int getMaxSize() {
        return config.getMaxSize();
    }

    public int getIdleCount() {
        return idle.size();
    }

    /** 已借出连接数 */
    public int getActiveCount() {
        return config.getMaxSize() - permits.availablePermits();
    }

    public int getTotalCount() {
        return getActiveCount() + getIdleCount();
    }

    public boolean isClosed() {
        return closed;
    }

    @Override
    public PrintWriter getLogWriter() {
        return logWriter;
    }

    @Override
    public void setLogWriter(PrintWriter out) {
        this.logWriter = out;
    }

    @Override
    public void setLoginTimeout(int seconds) {
        this.loginTimeout = seconds;
    }

    @Override
    public int getLoginTimeout() {
        return loginTimeout;
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        throw new SQLFeatureNotSupportedException("Vellum 连接池没有父 Logger");
    }

    @Override
    public <T> T unwrap(Class<T> iface) throws SQLException {
        if (iface.isInstance(this)) {
            return iface.cast(this);
        }
        throw new SQLException("无法 unwrap 到 " + iface.getName());
    }

    @Override
    public boolean isWrapperFor(Class<?> iface) {
        return iface.isInstance(this);
    }

    private static final class PooledResource {

        private final Connection connection;
        private final long createdAt;
        private final AtomicBoolean destroyed = new AtomicBoolean();
        private volatile long lastUsedAt;

        private PooledResource(Connection connection) {
            this.connection = connection;
            this.createdAt = System.currentTimeMillis();
            this.lastUsedAt = this.createdAt;
        }
    }

    private final class PooledConnectionHandler implements InvocationHandler {

        private final PooledResource resource;
        private volatile boolean connectionClosed;

        private PooledConnectionHandler(PooledResource resource) {
            this.resource = resource;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if ("close".equals(name)) {
                close();
                return null;
            }
            if ("isClosed".equals(name)) {
                return connectionClosed || resource.destroyed.get();
            }
            if ("equals".equals(name)) {
                return proxy == args[0];
            }
            if ("hashCode".equals(name)) {
                return System.identityHashCode(proxy);
            }
            if ("toString".equals(name)) {
                return "VellumPooledConnection[" + config.getPoolName() + "]";
            }
            if (connectionClosed) {
                throw new SQLException("连接已关闭");
            }
            try {
                return method.invoke(resource.connection, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }

        private void close() {
            if (connectionClosed) {
                return;
            }
            connectionClosed = true;
            returnToPool(resource);
        }
    }
}
