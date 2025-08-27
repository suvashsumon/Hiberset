package repository;

import annotations.*;
import exception.ORMException;
import exception.ValidationException;
import util.SQLTypeMapper;
import validation.ValidationResult;
import validation.Validator;

import javax.sql.DataSource;
import java.lang.reflect.Field;
import java.sql.*;
import java.util.*;

public class BaseRepository<T, ID> implements Repository<T, ID> {
    private final DataSource dataSource;
    private final Class<T> entityClass;
    private final Validator validator;
    private final String tableName;
    private final Field idField;
    private final List<Field> entityFields;

    public BaseRepository(DataSource dataSource, Class<T> entityClass) {
        this.dataSource = dataSource;
        this.entityClass = entityClass;
        this.validator = new Validator();
        this.tableName = getTableName(entityClass);
        this.idField = findIdField(entityClass);
        this.entityFields = getEntityFields(entityClass);
        createTableIfNotExists();
    }

    private String getTableName(Class<T> entityClass) {
        Entity entity = entityClass.getAnnotation(Entity.class);
        if (entity != null && !entity.table().isEmpty()) {
            return entity.table();
        }
        return entityClass.getSimpleName().toLowerCase();
    }

    private Field findIdField(Class<T> entityClass) {
        for (Field field : entityClass.getDeclaredFields()) {
            if (field.isAnnotationPresent(Id.class)) {
                field.setAccessible(true);
                return field;
            }
        }
        throw new ORMException("No @Id field found in entity: " + entityClass.getSimpleName());
    }

    private List<Field> getEntityFields(Class<T> entityClass) {
        List<Field> fields = new ArrayList<>();
        for (Field field : entityClass.getDeclaredFields()) {
            field.setAccessible(true);
            fields.add(field);
        }
        return fields;
    }

    private void createTableIfNotExists() {
        StringBuilder sql = new StringBuilder();
        sql.append("CREATE TABLE IF NOT EXISTS ").append(tableName).append(" (");

        List<String> columnDefinitions = new ArrayList<>();
        List<String> uniqueColumns = new ArrayList<>();

        for (Field field : entityFields) {
            String columnName = getColumnName(field);
            String sqlType = SQLTypeMapper.getSQLType(field);

            StringBuilder columnDef = new StringBuilder();
            columnDef.append(columnName).append(" ").append(sqlType);

            // Handle ID field
            if (field.isAnnotationPresent(Id.class)) {
                columnDef.append(" PRIMARY KEY");
                Id id = field.getAnnotation(Id.class);
                if (id.autoGenerate() && (field.getType() == Long.class || field.getType() == long.class)) {
                    columnDef.append(" AUTO_INCREMENT");
                }
            }

            // Handle nullable
            Column column = field.getAnnotation(Column.class);
            if (column != null && !column.nullable()) {
                columnDef.append(" NOT NULL");
            }

            // Handle NotNull annotation
            if (field.isAnnotationPresent(NotNull.class)) {
                columnDef.append(" NOT NULL");
            }

            columnDefinitions.add(columnDef.toString());

            // Collect unique columns
            if (column != null && column.unique()) {
                uniqueColumns.add(columnName);
            }
        }

        sql.append(String.join(", ", columnDefinitions));

        // Add unique constraints
        for (String uniqueColumn : uniqueColumns) {
            sql.append(", UNIQUE(").append(uniqueColumn).append(")");
        }

        sql.append(")");

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql.toString());
        } catch (SQLException e) {
            throw new ORMException("Failed to create table: " + tableName, e);
        }
    }

    private String getColumnName(Field field) {
        Column column = field.getAnnotation(Column.class);
        if (column != null && !column.name().isEmpty()) {
            return column.name();
        }
        return field.getName().toLowerCase();
    }

    @Override
    public T save(T entity) {
        ValidationResult validation = validator.validate(entity);
        if (!validation.isValid()) {
            throw new ValidationException(validation);
        }

        // Check if entity already has an ID (update case)
        try {
            Object id = idField.get(entity);
            if (id != null && existsById((ID) id)) {
                return update(entity);
            }
        } catch (IllegalAccessException e) {
            throw new ORMException("Cannot access ID field", e);
        }

        // Insert new entity
        List<String> columnNames = new ArrayList<>();
        List<String> placeholders = new ArrayList<>();

        for (Field field : entityFields) {
            if (field.isAnnotationPresent(Id.class)) {
                Id id = field.getAnnotation(Id.class);
                if (id.autoGenerate()) continue; // Skip auto-generated IDs
            }
            columnNames.add(getColumnName(field));
            placeholders.add("?");
        }

        String sql = "INSERT INTO " + tableName + " (" +
                String.join(", ", columnNames) + ") VALUES (" +
                String.join(", ", placeholders) + ")";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            int paramIndex = 1;
            for (Field field : entityFields) {
                if (field.isAnnotationPresent(Id.class)) {
                    Id id = field.getAnnotation(Id.class);
                    if (id.autoGenerate()) continue;
                }

                Object value = field.get(entity);
                stmt.setObject(paramIndex++, value);
            }

            stmt.executeUpdate();

            // Set generated ID if applicable
            if (idField.isAnnotationPresent(Id.class)) {
                Id id = idField.getAnnotation(Id.class);
                if (id.autoGenerate()) {
                    try (ResultSet rs = stmt.getGeneratedKeys()) {
                        if (rs.next()) {
                            idField.set(entity, rs.getObject(1));
                        }
                    }
                }
            }

        } catch (SQLException | IllegalAccessException e) {
            throw new ORMException("Failed to save entity", e);
        }

        return entity;
    }

    @Override
    public T update(T entity) {
        ValidationResult validation = validator.validate(entity);
        if (!validation.isValid()) {
            throw new ValidationException(validation);
        }

        List<String> setClause = new ArrayList<>();
        for (Field field : entityFields) {
            if (field.isAnnotationPresent(Id.class)) continue; // Skip ID field
            setClause.add(getColumnName(field) + " = ?");
        }

        String sql = "UPDATE " + tableName + " SET " + String.join(", ", setClause) +
                " WHERE " + getColumnName(idField) + " = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            int paramIndex = 1;
            for (Field field : entityFields) {
                if (field.isAnnotationPresent(Id.class)) continue;
                Object value = field.get(entity);
                stmt.setObject(paramIndex++, value);
            }

            // Set ID parameter
            Object id = idField.get(entity);
            stmt.setObject(paramIndex, id);

            int rowsAffected = stmt.executeUpdate();
            if (rowsAffected == 0) {
                throw new ORMException("Entity not found for update");
            }

        } catch (SQLException | IllegalAccessException e) {
            throw new ORMException("Failed to update entity", e);
        }

        return entity;
    }

    @Override
    public void deleteById(ID id) {
        String sql = "DELETE FROM " + tableName + " WHERE " + getColumnName(idField) + " = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setObject(1, id);
            stmt.executeUpdate();

        } catch (SQLException e) {
            throw new ORMException("Failed to delete entity", e);
        }
    }

    @Override
    public void delete(T entity) {
        try {
            Object id = idField.get(entity);
            deleteById((ID) id);
        } catch (IllegalAccessException e) {
            throw new ORMException("Cannot access ID field", e);
        }
    }

    @Override
    public Optional<T> findById(ID id) {
        String sql = "SELECT * FROM " + tableName + " WHERE " + getColumnName(idField) + " = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setObject(1, id);

            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapResultSetToEntity(rs));
                }
            }

        } catch (SQLException e) {
            throw new ORMException("Failed to find entity by ID", e);
        }

        return Optional.empty();
    }

    @Override
    public List<T> findAll() {
        String sql = "SELECT * FROM " + tableName;
        List<T> results = new ArrayList<>();

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                results.add(mapResultSetToEntity(rs));
            }

        } catch (SQLException e) {
            throw new ORMException("Failed to find all entities", e);
        }

        return results;
    }

    @Override
    public long count() {
        String sql = "SELECT COUNT(*) FROM " + tableName;

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            if (rs.next()) {
                return rs.getLong(1);
            }

        } catch (SQLException e) {
            throw new ORMException("Failed to count entities", e);
        }

        return 0;
    }

    @Override
    public boolean existsById(ID id) {
        String sql = "SELECT 1 FROM " + tableName + " WHERE " + getColumnName(idField) + " = ?";

        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setObject(1, id);

            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            throw new ORMException("Failed to check if entity exists", e);
        }
    }

    private T mapResultSetToEntity(ResultSet rs) throws SQLException {
        try {
            T entity = entityClass.getDeclaredConstructor().newInstance();

            for (Field field : entityFields) {
                String columnName = getColumnName(field);
                Object value = rs.getObject(columnName);

                if (value != null) {
                    // Handle type conversion if needed
                    if (field.getType() == boolean.class || field.getType() == Boolean.class) {
                        field.set(entity, rs.getBoolean(columnName));
                    } else if (field.getType() == int.class || field.getType() == Integer.class) {
                        field.set(entity, rs.getInt(columnName));
                    } else if (field.getType() == long.class || field.getType() == Long.class) {
                        field.set(entity, rs.getLong(columnName));
                    } else {
                        field.set(entity, value);
                    }
                }
            }

            return entity;

        } catch (Exception e) {
            throw new ORMException("Failed to map result set to entity", e);
        }
    }
}