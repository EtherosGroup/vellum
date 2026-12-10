package cn.etheros.vellum.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 列映射 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Column {

    /** 列名，默认字段名 snake_case */
    String name() default "";

    boolean nullable() default true;

    /** 字符串长度 */
    int length() default 255;

    boolean unique() default false;
}
