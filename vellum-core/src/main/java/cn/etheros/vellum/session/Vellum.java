package cn.etheros.vellum.session;

import cn.etheros.vellum.dialect.Dialect;
import cn.etheros.vellum.exception.VellumException;
import cn.etheros.vellum.meta.Metamodel;
import cn.etheros.vellum.pool.ConnectionPool;
import cn.etheros.vellum.pool.PoolConfig;
import cn.etheros.vellum.repository.RepositoryFactory;
import cn.etheros.vellum.sql.SqlGenerator;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** Vellum 入口，持有元模型、方言与连接池 */
public final class Vellum implements AutoCloseable {

    private final Metamodel metamodel;
    private final Dialect dialect;
    private final ConnectionPool pool;
    private final SqlGenerator sqlGenerator;

    private Vellum(Metamodel metamodel, Dialect dialect, ConnectionPool pool) {
        this.metamodel = metamodel;
        this.dialect = dialect;
        this.pool = pool;
        this.sqlGenerator = new SqlGenerator(dialect);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Session openSession() {
        try {
            return new Session(pool.getConnection(), metamodel, sqlGenerator);
        } catch (SQLException e) {
            throw new VellumException("获取数据库连接失败", e);
        }
    }

    public <T> T repository(Class<T> repositoryInterface) {
        return RepositoryFactory.create(repositoryInterface, this);
    }

    public SchemaCreator schema() {
        return new SchemaCreator(metamodel, dialect, pool);
    }

    public Metamodel metamodel() {
        return metamodel;
    }

    public Dialect dialect() {
        return dialect;
    }

    public DataSource dataSource() {
        return pool;
    }

    @Override
    public void close() {
        pool.close();
    }

    public static final class Builder {

        private String jdbcUrl;
        private String driverClassName;
        private String username;
        private String password;
        private String validationQuery;
        private String poolName = "vellum";
        private Dialect dialect;
        private final List<Class<?>> entities = new ArrayList<>();
        // -1 使用方言默认值
        private int maxPoolSize = -1;
        private long borrowTimeoutMillis = 5_000L;
        private long idleTimeoutMillis = 600_000L;
        private long maxLifetimeMillis = 1_800_000L;

        private Builder() {
        }

        public Builder jdbcUrl(String jdbcUrl) {
            this.jdbcUrl = jdbcUrl;
            return this;
        }

        public Builder driverClassName(String driverClassName) {
            this.driverClassName = driverClassName;
            return this;
        }

        public Builder username(String username) {
            this.username = username;
            return this;
        }

        public Builder password(String password) {
            this.password = password;
            return this;
        }

        public Builder validationQuery(String validationQuery) {
            this.validationQuery = validationQuery;
            return this;
        }

        public Builder poolName(String poolName) {
            this.poolName = poolName;
            return this;
        }

        public Builder dialect(Dialect dialect) {
            this.dialect = dialect;
            return this;
        }

        public Builder addEntity(Class<?>... entityClasses) {
            Collections.addAll(this.entities, entityClasses);
            return this;
        }

        public Builder addEntities(Collection<Class<?>> entityClasses) {
            this.entities.addAll(entityClasses);
            return this;
        }

        public Builder maxPoolSize(int maxPoolSize) {
            this.maxPoolSize = maxPoolSize;
            return this;
        }

        public Builder borrowTimeoutMillis(long borrowTimeoutMillis) {
            this.borrowTimeoutMillis = borrowTimeoutMillis;
            return this;
        }

        public Builder idleTimeoutMillis(long idleTimeoutMillis) {
            this.idleTimeoutMillis = idleTimeoutMillis;
            return this;
        }

        public Builder maxLifetimeMillis(long maxLifetimeMillis) {
            this.maxLifetimeMillis = maxLifetimeMillis;
            return this;
        }

        public Vellum build() {
            if (jdbcUrl == null || jdbcUrl.trim().isEmpty()) {
                throw new IllegalArgumentException("jdbcUrl 为空");
            }
            if (driverClassName == null || driverClassName.trim().isEmpty()) {
                throw new IllegalArgumentException("driverClassName 为空");
            }
            if (dialect == null) {
                throw new IllegalArgumentException("dialect 为空");
            }

            Metamodel metamodel = Metamodel.of(entities);
            int poolSize = maxPoolSize > 0 ? maxPoolSize : dialect.defaultPoolSize();
            String poolValidationQuery = validationQuery != null ? validationQuery : dialect.validationQuery();
            PoolConfig poolConfig = PoolConfig.builder()
                    .jdbcUrl(jdbcUrl)
                    .driverClassName(driverClassName)
                    .username(username)
                    .password(password)
                    .validationQuery(poolValidationQuery)
                    .poolName(poolName)
                    .maxSize(poolSize)
                    .borrowTimeoutMillis(borrowTimeoutMillis)
                    .idleTimeoutMillis(idleTimeoutMillis)
                    .maxLifetimeMillis(maxLifetimeMillis)
                    .build();
            ConnectionPool pool = new ConnectionPool(poolConfig);
            return new Vellum(metamodel, dialect, pool);
        }
    }
}
