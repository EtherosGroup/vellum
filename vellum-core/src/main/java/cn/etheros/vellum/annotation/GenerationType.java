package cn.etheros.vellum.annotation;

/** 主键生成策略，当前实现 AUTO / IDENTITY */
public enum GenerationType {
    AUTO,
    IDENTITY,
    SEQUENCE,
    TABLE
}
