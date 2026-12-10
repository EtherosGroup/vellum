package cn.etheros.vellum.repository;

import cn.etheros.vellum.meta.FieldMeta;

import java.lang.reflect.Method;

// 派生查询方法元数据
final class QueryMethod {

    enum Kind {
        FIND_ONE,
        FIND_MANY,
        EXISTS,
        COUNT,
        DELETE
    }

    private final Kind kind;
    private final String propertyName;
    private final FieldMeta field;
    private final Method method;

    QueryMethod(Kind kind, String propertyName, FieldMeta field, Method method) {
        this.kind = kind;
        this.propertyName = propertyName;
        this.field = field;
        this.method = method;
    }

    Kind getKind() {
        return kind;
    }

    String getPropertyName() {
        return propertyName;
    }

    FieldMeta getField() {
        return field;
    }

    Method getMethod() {
        return method;
    }
}
