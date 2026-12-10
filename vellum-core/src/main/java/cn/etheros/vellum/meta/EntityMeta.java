package cn.etheros.vellum.meta;

import cn.etheros.vellum.exception.MappingException;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 实体映射元数据 */
public final class EntityMeta {

    private final Class<?> entityClass;
    private final String entityName;
    private final String tableName;
    private final String schema;
    private final List<FieldMeta> fields;
    private final FieldMeta id;
    private final Constructor<?> constructor;
    private final Map<String, FieldMeta> byProperty;
    private final Map<String, FieldMeta> byColumn;

    EntityMeta(
            Class<?> entityClass,
            String entityName,
            String tableName,
            String schema,
            List<FieldMeta> fields,
            FieldMeta id,
            Constructor<?> constructor
    ) {
        this.entityClass = entityClass;
        this.entityName = entityName;
        this.tableName = tableName;
        this.schema = schema;
        this.fields = Collections.unmodifiableList(new ArrayList<>(fields));
        this.id = id;
        this.constructor = constructor;

        Map<String, FieldMeta> properties = new LinkedHashMap<>();
        Map<String, FieldMeta> columns = new LinkedHashMap<>();
        for (FieldMeta field : fields) {
            properties.put(field.getPropertyName(), field);
            columns.put(field.getColumnName().toLowerCase(Locale.ROOT), field);
        }
        this.byProperty = Collections.unmodifiableMap(properties);
        this.byColumn = Collections.unmodifiableMap(columns);
    }

    public Object newInstance() {
        try {
            return constructor.newInstance();
        } catch (InstantiationException | IllegalAccessException | InvocationTargetException e) {
            throw new MappingException("实例化实体失败: " + entityClass.getName(), e);
        }
    }

    public Object getIdValue(Object entity) {
        return id.read(entity);
    }

    public void setIdValue(Object entity, Object value) {
        id.write(entity, value);
    }

    /** 按字段名查找，未命中返回 null */
    public FieldMeta getField(String propertyName) {
        return byProperty.get(propertyName);
    }

    public FieldMeta getFieldByColumn(String columnName) {
        return byColumn.get(columnName.toLowerCase(Locale.ROOT));
    }

    public Class<?> getEntityClass() {
        return entityClass;
    }

    public String getEntityName() {
        return entityName;
    }

    public String getTableName() {
        return tableName;
    }

    public String getSchema() {
        return schema;
    }

    public List<FieldMeta> getFields() {
        return fields;
    }

    public Collection<String> getPropertyNames() {
        return byProperty.keySet();
    }

    public FieldMeta getId() {
        return id;
    }
}
