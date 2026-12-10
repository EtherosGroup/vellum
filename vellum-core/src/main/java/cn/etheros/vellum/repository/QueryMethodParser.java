package cn.etheros.vellum.repository;

import cn.etheros.vellum.exception.QueryException;
import cn.etheros.vellum.meta.EntityMeta;
import cn.etheros.vellum.meta.FieldMeta;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

// 派生查询方法名解析
// 单字段等值查询，And/Or 与比较后缀未实现
final class QueryMethodParser {

    private QueryMethodParser() {
    }

    static QueryMethod parse(Method method, EntityMeta entity) {
        String name = method.getName();
        QueryMethod.Kind kind;
        String remainder;

        if (name.startsWith("findAllBy")) {
            kind = QueryMethod.Kind.FIND_MANY;
            remainder = name.substring("findAllBy".length());
        } else if (name.startsWith("findBy")) {
            kind = null;
            remainder = name.substring("findBy".length());
        } else if (name.startsWith("getBy")) {
            kind = null;
            remainder = name.substring("getBy".length());
        } else if (name.startsWith("readBy")) {
            kind = null;
            remainder = name.substring("readBy".length());
        } else if (name.startsWith("queryBy")) {
            kind = null;
            remainder = name.substring("queryBy".length());
        } else if (name.startsWith("existsBy")) {
            kind = QueryMethod.Kind.EXISTS;
            remainder = name.substring("existsBy".length());
        } else if (name.startsWith("countBy")) {
            kind = QueryMethod.Kind.COUNT;
            remainder = name.substring("countBy".length());
        } else if (name.startsWith("deleteBy")) {
            kind = QueryMethod.Kind.DELETE;
            remainder = name.substring("deleteBy".length());
        } else {
            throw new QueryException("无法解析的 Repository 方法名: " + name);
        }

        if (remainder.isEmpty()) {
            throw new QueryException("方法名缺少属性名: " + name);
        }
        if (containsOperator(remainder)) {
            throw new QueryException("第一阶段只支持单字段等值查询: " + name);
        }

        String property = decapitalize(remainder);
        FieldMeta field = entity.getField(property);
        if (field == null) {
            throw new QueryException("实体 " + entity.getEntityName() + " 没有属性 " + property
                    + "（方法 " + name + "），可用属性: " + entity.getPropertyNames());
        }
        if (method.getParameterCount() != 1) {
            throw new QueryException("派生查询方法参数数量不为 1: " + name);
        }

        Class<?> returnType = method.getReturnType();
        if (kind == null) {
            if (returnType == Optional.class) {
                kind = QueryMethod.Kind.FIND_ONE;
            } else if (returnType == List.class) {
                kind = QueryMethod.Kind.FIND_MANY;
            } else if (returnType == entity.getEntityClass()) {
                kind = QueryMethod.Kind.FIND_ONE;
            } else {
                throw new QueryException("findBy 返回类型不支持: " + name);
            }
        }

        validateReturnType(kind, returnType, entity.getEntityClass(), name);
        return new QueryMethod(kind, property, field, method);
    }

    private static void validateReturnType(QueryMethod.Kind kind, Class<?> returnType,
                                           Class<?> entityClass, String methodName) {
        switch (kind) {
            case FIND_ONE:
                if (returnType != Optional.class && returnType != entityClass) {
                    throw new QueryException("查询方法返回类型不支持: " + methodName);
                }
                break;
            case FIND_MANY:
                if (returnType != List.class) {
                    throw new QueryException("findAllBy 返回类型非 List: " + methodName);
                }
                break;
            case EXISTS:
                if (returnType != boolean.class && returnType != Boolean.class) {
                    throw new QueryException("existsBy 返回类型非 boolean: " + methodName);
                }
                break;
            case COUNT:
                if (returnType != long.class && returnType != Long.class
                        && returnType != int.class && returnType != Integer.class) {
                    throw new QueryException("countBy 返回类型非 long/int: " + methodName);
                }
                break;
            case DELETE:
                if (returnType != void.class && returnType != int.class && returnType != Integer.class
                        && returnType != long.class && returnType != Long.class) {
                    throw new QueryException("deleteBy 返回类型不支持: " + methodName);
                }
                break;
            default:
                throw new QueryException("未知的查询类型: " + kind);
        }
    }

    // And/Or 后跟大写字母时视为操作符
    private static boolean containsOperator(String value) {
        return hasOperator(value, "And") || hasOperator(value, "Or");
    }

    private static boolean hasOperator(String value, String token) {
        int index = value.indexOf(token);
        while (index >= 0) {
            int next = index + token.length();
            if (next < value.length() && Character.isUpperCase(value.charAt(next))) {
                return true;
            }
            index = value.indexOf(token, index + 1);
        }
        return false;
    }

    private static String decapitalize(String value) {
        if (value.isEmpty()) {
            return value;
        }
        if (value.length() > 1
                && Character.isUpperCase(value.charAt(0))
                && Character.isUpperCase(value.charAt(1))) {
            return value;
        }
        return Character.toLowerCase(value.charAt(0)) + value.substring(1);
    }
}
