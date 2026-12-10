package cn.etheros.vellum.meta;

import cn.etheros.vellum.annotation.Column;
import cn.etheros.vellum.annotation.Entity;
import cn.etheros.vellum.annotation.GeneratedValue;
import cn.etheros.vellum.annotation.GenerationType;
import cn.etheros.vellum.annotation.Id;
import cn.etheros.vellum.annotation.Table;
import cn.etheros.vellum.annotation.Transient;
import cn.etheros.vellum.exception.MappingException;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 实体元模型，启动期构建，只读 */
public final class Metamodel {

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");

    private final Map<Class<?>, EntityMeta> entities;
    private final NamingStrategy namingStrategy;

    private Metamodel(Map<Class<?>, EntityMeta> entities, NamingStrategy namingStrategy) {
        this.entities = Collections.unmodifiableMap(entities);
        this.namingStrategy = namingStrategy;
    }

    public static Metamodel of(Class<?>... entityClasses) {
        return of(Arrays.asList(entityClasses));
    }

    public static Metamodel of(Collection<Class<?>> entityClasses) {
        NamingStrategy naming = new DefaultNamingStrategy();
        Map<Class<?>, EntityMeta> metas = new LinkedHashMap<>();
        Set<String> tables = new HashSet<>();

        for (Class<?> entityClass : entityClasses) {
            EntityMeta meta = build(entityClass, naming);
            String tableKey = (meta.getSchema() + "." + meta.getTableName()).toLowerCase(Locale.ROOT);
            if (!tables.add(tableKey)) {
                throw new MappingException("重复的表映射: " + tableKey);
            }
            if (metas.put(entityClass, meta) != null) {
                throw new MappingException("实体重复注册: " + entityClass.getName());
            }
        }
        return new Metamodel(metas, naming);
    }

    public EntityMeta get(Class<?> entityClass) {
        EntityMeta meta = entities.get(entityClass);
        if (meta == null) {
            throw new MappingException("未注册的实体: " + entityClass.getName()
                    + "，注册入口 Vellum.builder().addEntity(...)");
        }
        return meta;
    }

    public Collection<EntityMeta> getEntities() {
        return entities.values();
    }

    public NamingStrategy getNamingStrategy() {
        return namingStrategy;
    }

    private static EntityMeta build(Class<?> entityClass, NamingStrategy naming) {
        if (!entityClass.isAnnotationPresent(Entity.class)) {
            throw new MappingException("类 " + entityClass.getName() + " 缺少 @Entity");
        }
        if (entityClass.isInterface() || Modifier.isAbstract(entityClass.getModifiers())) {
            throw new MappingException("实体为接口或抽象类: " + entityClass.getName());
        }
        if (entityClass.isMemberClass() && !Modifier.isStatic(entityClass.getModifiers())) {
            throw new MappingException("实体为非静态内部类: " + entityClass.getName());
        }
        if (entityClass.isAnonymousClass() || entityClass.isLocalClass()) {
            throw new MappingException("实体为匿名类或局部类: " + entityClass.getName());
        }

        Entity entity = entityClass.getAnnotation(Entity.class);
        String entityName = entity.name().isEmpty() ? entityClass.getSimpleName() : entity.name();

        Table table = entityClass.getAnnotation(Table.class);
        String tableName = table != null && !table.name().isEmpty()
                ? table.name()
                : naming.tableName(entityClass);
        String schema = table == null ? "" : table.schema();
        validateIdentifier(tableName, "表名");
        if (!schema.isEmpty()) {
            validateIdentifier(schema, "schema");
        }

        List<FieldMeta> fields = new ArrayList<>();
        Set<String> properties = new HashSet<>();
        Set<String> columns = new HashSet<>();
        FieldMeta idField = null;

        for (Class<?> current = entityClass; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) || field.isSynthetic()) {
                    continue;
                }
                if (field.isAnnotationPresent(Transient.class)) {
                    if (field.isAnnotationPresent(Id.class)) {
                        throw new MappingException("主键字段标记 @Transient: " + field.getName());
                    }
                    continue;
                }
                if (Modifier.isFinal(modifiers)) {
                    throw new MappingException("实体字段为 final: " + entityClass.getName()
                            + "#" + field.getName());
                }

                String propertyName = field.getName();
                if (!properties.add(propertyName)) {
                    throw new MappingException("实体字段重复: " + entityClass.getName() + "#" + propertyName);
                }

                Column column = field.getAnnotation(Column.class);
                String columnName = column != null && !column.name().isEmpty()
                        ? column.name()
                        : naming.columnName(field);
                validateIdentifier(columnName, "列名");
                if (!columns.add(columnName.toLowerCase(Locale.ROOT))) {
                    throw new MappingException("实体 " + entityClass.getName() + " 的列名重复: " + columnName);
                }

                boolean id = field.isAnnotationPresent(Id.class);
                Class<?> declaredType = field.getType();
                Class<?> javaType = TypeMapping.wrap(declaredType);
                int jdbcType = TypeMapping.jdbcType(javaType);
                int length = column != null ? column.length() : 255;
                boolean nullable = column == null || column.nullable();
                boolean unique = column != null && column.unique();
                boolean generated = false;

                GeneratedValue generatedValue = field.getAnnotation(GeneratedValue.class);
                if (generatedValue != null) {
                    if (!id) {
                        throw new MappingException("@GeneratedValue 不在主键上: "
                                + entityClass.getName() + "#" + propertyName);
                    }
                    GenerationType strategy = generatedValue.strategy();
                    if (strategy != GenerationType.AUTO && strategy != GenerationType.IDENTITY) {
                        throw new MappingException("第一阶段只支持 AUTO / IDENTITY 主键策略: " + strategy);
                    }
                    if (!TypeMapping.isIntegral(javaType)) {
                        throw new MappingException("自增主键类型非 int/long: "
                                + entityClass.getName() + "#" + propertyName);
                    }
                    generated = true;
                    nullable = false;
                }

                if (id) {
                    if (idField != null) {
                        throw new MappingException("实体存在多个 @Id: " + entityClass.getName());
                    }
                    nullable = false;
                }

                FieldMeta meta = new FieldMeta(
                        field, propertyName, columnName, javaType, declaredType.isPrimitive(),
                        jdbcType, length, nullable, unique, id, generated
                );
                fields.add(meta);
                if (id) {
                    idField = meta;
                }
            }
        }

        if (fields.isEmpty()) {
            throw new MappingException("实体没有可持久化字段: " + entityClass.getName());
        }
        if (idField == null) {
            throw new MappingException("实体缺少 @Id: " + entityClass.getName());
        }

        Constructor<?> constructor;
        try {
            constructor = entityClass.getDeclaredConstructor();
            constructor.setAccessible(true);
        } catch (NoSuchMethodException e) {
            throw new MappingException("实体缺少无参构造器: " + entityClass.getName(), e);
        } catch (RuntimeException e) {
            throw new MappingException("无法访问实体的无参构造器: " + entityClass.getName(), e);
        }

        return new EntityMeta(
                entityClass, entityName, tableName, schema, fields, idField, constructor
        );
    }

    private static void validateIdentifier(String identifier, String what) {
        if (identifier == null || !IDENTIFIER.matcher(identifier).matches()) {
            throw new MappingException(what + " 不是合法标识符: " + identifier
                    + "（允许字母、数字、下划线，首字符非数字）");
        }
    }
}
