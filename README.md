# Vellum

Vellum 是 Etheros 生态里的轻量 JDBC 持久层：注解式实体、启动期元模型、方言、自研连接池、Session 和 Repository 派生查询。核心不依赖任何第三方运行时库，字节码目标 Java 8。

## 状态

- 版本：`0.1.0-SNAPSHOT`
- 第一阶段：SQLite + 单表 CRUD + 单字段派生查询
- 测试使用 `sqlite-jdbc` + JUnit 5

## 快速开始

实体：

```java
@Entity
@Table(name = "auth_account")
public class Account {

    @Id
    @GeneratedValue
    private Long id;

    @Column(name = "player_name", nullable = false, unique = true)
    private String playerName;

    private UUID playerUuid;
    private String passwordHash;
    private Instant lastLoginAt;

    public Account() {
    }
}
```

Repository：

```java
public interface AccountRepository extends Repository<Account, Long> {

    Optional<Account> findByPlayerName(String playerName);

    boolean existsByPlayerName(String playerName);

    long countByLocked(boolean locked);
}
```

启动与使用：

```java
Vellum vellum = Vellum.builder()
        .jdbcUrl("jdbc:sqlite:plugins/Etheros/EtherosAuth/auth-data.db")
        .driverClassName("org.sqlite.JDBC")
        .dialect(Dialect.sqlite())
        .maxPoolSize(1)
        .addEntity(Account.class)
        .build();

vellum.schema().create();

AccountRepository accounts = vellum.repository(AccountRepository.class);
accounts.save(account);
Optional<Account> found = accounts.findByPlayerName("Steve");
```

## 实体规则

- 必须有 `@Entity` 和无参构造器（可以是 private，框架会 setAccessible）
- 必须有且只有一个 `@Id`；自增主键支持 `Long` / `Integer` 加 `@GeneratedValue`
- 字段不能是 `final`；`@Transient` 字段不参与持久化
- 默认表名 / 列名是类名 / 字段名的 snake_case；`@Table` / `@Column` 可以覆盖
- 标识符只允许字母、数字、下划线，且不能以数字开头

支持的类型：

| Java | 存储 |
|---|---|
| `String` | VARCHAR / TEXT |
| `long` / `Long` | BIGINT |
| `int` / `Integer` | INTEGER |
| `boolean` / `Boolean` | BOOLEAN |
| `double` / `Double` | DOUBLE |
| `UUID` | VARCHAR(36) |
| `Instant` | BIGINT（epoch millis） |
| `enum` | VARCHAR（`name()`） |

## Repository

基础方法：

```java
T save(T entity);
Optional<T> findById(ID id);
List<T> findAll();
boolean deleteById(ID id);
long count();
```

派生查询（第一阶段只支持单字段等值）：

| 方法名 | 返回 |
|---|---|
| `findByXxx` | `Optional<T>` / `T` |
| `findAllByXxx` | `List<T>` |
| `existsByXxx` | `boolean` |
| `countByXxx` | `long` / `int` |
| `deleteByXxx` | `void` / `int` / `long` |

`And` / `Or`、比较后缀、`Like`、`In`、`OrderBy` 属于 P2。

## Session 与事务

```java
try (Session session = vellum.openSession()) {
    session.save(account);
    session.transaction(tx -> {
        tx.save(first);
        tx.save(second);
    });
}
```

- `Vellum` / 连接池线程安全；`Session` 不是，按操作开关
- Repository 每次调用自行开关 Session，可以跨线程使用
- 无脏检查：对象修改后显式 `save`

## 连接池

- 使用 `Semaphore` 控制可借出配额，归还时唤醒等待线程
- 支持最大连接数、借用超时、空闲回收、最大存活时间、校验语句
- 驱动通过 `Driver.connect` 直接加载，不经过 `DriverManager`，避免 Bukkit 插件类加载器看不到驱动
- SQLite 方言默认 `maxPoolSize(1)`，也可以显式覆盖

## 待实现

关联（`@ManyToOne` / `@OneToMany`）、懒加载、一级缓存、脏检查、JPQL / Criteria、迁移、乐观锁、复合主键、继承、`@Converter`、MySQL / MariaDB / PostgreSQL 方言、Bukkit 适配。方言 SPI 已留好。

## 构建

```bash
./gradlew build
```

## 目录

```
vellum-core/src/main/java/cn/etheros/vellum/
├── annotation/    @Entity @Table @Column @Id @GeneratedValue @Transient
├── meta/          元模型、命名策略、类型转换
├── dialect/       方言 SPI + SQLite
├── pool/          自研连接池
├── sql/           SQL 生成
├── session/       Vellum / Session / SchemaCreator
├── repository/    Repository 代理与派生查询解析
└── exception/
```

## 许可证

Apache License 2.0，见 [LICENSE](LICENSE) 与 [NOTICE](NOTICE)

