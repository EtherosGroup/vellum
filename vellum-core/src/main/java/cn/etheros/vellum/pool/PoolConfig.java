package cn.etheros.vellum.pool;

/** 连接池配置 */
public final class PoolConfig {

    private final String jdbcUrl;
    private final String driverClassName;
    private final String username;
    private final String password;
    private final String validationQuery;
    private final String poolName;
    private final int maxSize;
    private final long borrowTimeoutMillis;
    private final long idleTimeoutMillis;
    private final long maxLifetimeMillis;
    private final int validationTimeoutSeconds;

    private PoolConfig(Builder builder) {
        this.jdbcUrl = builder.jdbcUrl;
        this.driverClassName = builder.driverClassName;
        this.username = builder.username;
        this.password = builder.password;
        this.validationQuery = builder.validationQuery;
        this.poolName = builder.poolName;
        this.maxSize = builder.maxSize;
        this.borrowTimeoutMillis = builder.borrowTimeoutMillis;
        this.idleTimeoutMillis = builder.idleTimeoutMillis;
        this.maxLifetimeMillis = builder.maxLifetimeMillis;
        this.validationTimeoutSeconds = builder.validationTimeoutSeconds;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public String getDriverClassName() {
        return driverClassName;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getValidationQuery() {
        return validationQuery;
    }

    public String getPoolName() {
        return poolName;
    }

    public int getMaxSize() {
        return maxSize;
    }

    public long getBorrowTimeoutMillis() {
        return borrowTimeoutMillis;
    }

    public long getIdleTimeoutMillis() {
        return idleTimeoutMillis;
    }

    public long getMaxLifetimeMillis() {
        return maxLifetimeMillis;
    }

    public int getValidationTimeoutSeconds() {
        return validationTimeoutSeconds;
    }

    public static final class Builder {

        private String jdbcUrl;
        private String driverClassName;
        private String username;
        private String password;
        private String validationQuery;
        private String poolName = "vellum";
        private int maxSize = 10;
        private long borrowTimeoutMillis = 5_000L;
        private long idleTimeoutMillis = 600_000L;
        private long maxLifetimeMillis = 1_800_000L;
        private int validationTimeoutSeconds = 2;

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

        public Builder maxSize(int maxSize) {
            this.maxSize = maxSize;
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

        public Builder validationTimeoutSeconds(int validationTimeoutSeconds) {
            this.validationTimeoutSeconds = validationTimeoutSeconds;
            return this;
        }

        public PoolConfig build() {
            requireText(jdbcUrl, "jdbcUrl");
            requireText(driverClassName, "driverClassName");
            requireText(poolName, "poolName");
            if (maxSize < 1) {
                throw new IllegalArgumentException("maxSize 小于 1");
            }
            if (borrowTimeoutMillis <= 0) {
                throw new IllegalArgumentException("borrowTimeoutMillis 小于等于 0");
            }
            if (idleTimeoutMillis <= 0) {
                throw new IllegalArgumentException("idleTimeoutMillis 小于等于 0");
            }
            if (maxLifetimeMillis <= 0) {
                throw new IllegalArgumentException("maxLifetimeMillis 小于等于 0");
            }
            if (validationTimeoutSeconds <= 0) {
                throw new IllegalArgumentException("validationTimeoutSeconds 小于等于 0");
            }
            return new PoolConfig(this);
        }

        private static void requireText(String value, String name) {
            if (value == null || value.trim().isEmpty()) {
                throw new IllegalArgumentException(name + " 为空");
            }
        }
    }
}
