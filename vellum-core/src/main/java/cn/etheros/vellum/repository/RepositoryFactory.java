package cn.etheros.vellum.repository;

import cn.etheros.vellum.exception.QueryException;
import cn.etheros.vellum.meta.EntityMeta;
import cn.etheros.vellum.session.Session;
import cn.etheros.vellum.session.Vellum;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Proxy;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Map;

/** Repository 子接口动态代理 */
public final class RepositoryFactory {

    private RepositoryFactory() {
    }

    public static <T> T create(Class<T> repositoryInterface, Vellum vellum) {
        if (repositoryInterface == null) {
            throw new IllegalArgumentException("repositoryInterface 为 null");
        }
        if (!repositoryInterface.isInterface()) {
            throw new QueryException("Repository 类型非接口: " + repositoryInterface.getName());
        }

        Class<?> entityClass = resolveEntityClass(repositoryInterface);
        EntityMeta entityMeta = vellum.metamodel().get(entityClass);

        Map<Method, QueryMethod> queryMethods = new LinkedHashMap<>();
        for (Method method : repositoryInterface.getMethods()) {
            if (method.getDeclaringClass() == Object.class
                    || method.isDefault()
                    || method.isBridge()
                    || method.isSynthetic()
                    || Modifier.isStatic(method.getModifiers())
                    || isBaseMethod(method)) {
                continue;
            }
            queryMethods.put(method, QueryMethodParser.parse(method, entityMeta));
        }

        InvocationHandler handler = new RepositoryInvocationHandler(vellum, entityClass, queryMethods);
        ClassLoader classLoader = repositoryInterface.getClassLoader();
        if (classLoader == null) {
            classLoader = RepositoryFactory.class.getClassLoader();
        }
        return repositoryInterface.cast(Proxy.newProxyInstance(
                classLoader,
                new Class<?>[]{repositoryInterface},
                handler
        ));
    }

    private static Class<?> resolveEntityClass(Class<?> repositoryInterface) {
        for (Type type : repositoryInterface.getGenericInterfaces()) {
            Class<?> raw = rawClass(type);
            if (raw == Repository.class) {
                if (!(type instanceof ParameterizedType)) {
                    throw new QueryException("Repository 缺少泛型实体类型: "
                            + repositoryInterface.getName());
                }
                Type argument = ((ParameterizedType) type).getActualTypeArguments()[0];
                Class<?> entityClass = rawClass(argument);
                if (entityClass == null) {
                    throw new QueryException("无法解析 Repository 的实体类型: "
                            + repositoryInterface.getName());
                }
                return entityClass;
            }
        }
        for (Type type : repositoryInterface.getGenericInterfaces()) {
            Class<?> raw = rawClass(type);
            if (raw != null && raw != Repository.class && raw.isInterface()) {
                try {
                    return resolveEntityClass(raw);
                } catch (QueryException ignored) {
                    // 尝试父接口
                }
            }
        }
        throw new QueryException("接口未继承 Repository<T, ID>: "
                + repositoryInterface.getName());
    }

    private static Class<?> rawClass(Type type) {
        if (type instanceof Class) {
            return (Class<?>) type;
        }
        if (type instanceof ParameterizedType) {
            return rawClass(((ParameterizedType) type).getRawType());
        }
        return null;
    }

    static boolean isBaseMethod(Method method) {
        String name = method.getName();
        int parameters = method.getParameterCount();
        if ("save".equals(name)) {
            return parameters == 1;
        }
        if ("findById".equals(name) || "deleteById".equals(name)) {
            return parameters == 1;
        }
        if ("findAll".equals(name) || "count".equals(name)) {
            return parameters == 0;
        }
        return false;
    }

    private static final class RepositoryInvocationHandler implements InvocationHandler {

        private final Vellum vellum;
        private final Class<?> entityClass;
        private final Map<Method, QueryMethod> queryMethods;

        private RepositoryInvocationHandler(Vellum vellum, Class<?> entityClass,
                                            Map<Method, QueryMethod> queryMethods) {
            this.vellum = vellum;
            this.entityClass = entityClass;
            this.queryMethods = queryMethods;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (method.getDeclaringClass() == Object.class) {
                String name = method.getName();
                if ("equals".equals(name)) {
                    return proxy == args[0];
                }
                if ("hashCode".equals(name)) {
                    return System.identityHashCode(proxy);
                }
                if ("toString".equals(name)) {
                    return "VellumRepository[" + entityClass.getName() + "]";
                }
            }

            if (isBaseMethod(method)) {
                return invokeBase(method, args);
            }

            QueryMethod queryMethod = queryMethods.get(method);
            if (queryMethod == null) {
                throw new QueryException("未实现的 Repository 方法: " + method);
            }
            return invokeDerived(queryMethod, method, args);
        }

        private Object invokeBase(Method method, Object[] args) {
            String name = method.getName();
            try (Session session = vellum.openSession()) {
                if ("save".equals(name)) {
                    return session.save(args[0]);
                }
                if ("findById".equals(name)) {
                    return session.find(entityClass, args[0]);
                }
                if ("findAll".equals(name)) {
                    return session.findAll(entityClass);
                }
                if ("deleteById".equals(name)) {
                    return session.delete(entityClass, args[0]);
                }
                if ("count".equals(name)) {
                    return session.count(entityClass);
                }
            }
            throw new QueryException("未实现的 Repository 基础方法: " + method);
        }

        private Object invokeDerived(QueryMethod queryMethod, Method method, Object[] args) {
            String property = queryMethod.getPropertyName();
            Object value = args[0];
            try (Session session = vellum.openSession()) {
                switch (queryMethod.getKind()) {
                    case FIND_ONE:
                        java.util.Optional<?> found = session.findOneBy(entityClass, property, value);
                        if (method.getReturnType() == java.util.Optional.class) {
                            return found;
                        }
                        return found.orElse(null);
                    case FIND_MANY:
                        return session.findAllBy(entityClass, property, value);
                    case EXISTS:
                        return session.existsBy(entityClass, property, value);
                    case COUNT:
                        return normalizeCount(session.countBy(entityClass, property, value),
                                method.getReturnType());
                    case DELETE:
                        return normalizeDelete(session.deleteBy(entityClass, property, value),
                                method.getReturnType());
                    default:
                        throw new QueryException("未知的查询类型: " + queryMethod.getKind());
                }
            }
        }

        private static Object normalizeCount(long value, Class<?> returnType) {
            if (returnType == int.class || returnType == Integer.class) {
                return (int) value;
            }
            return value;
        }

        private static Object normalizeDelete(long value, Class<?> returnType) {
            if (returnType == void.class) {
                return null;
            }
            if (returnType == int.class || returnType == Integer.class) {
                return (int) value;
            }
            return value;
        }
    }
}
