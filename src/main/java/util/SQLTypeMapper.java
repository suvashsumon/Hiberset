package util;

import annotations.Column;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

public class SQLTypeMapper {

    public static String getSQLType(Field field) {
        Class<?> type = field.getType();
        Column column = field.getAnnotation(Column.class);
        int length = column != null ? column.length() : 255;

        if (type == String.class) {
            return "VARCHAR(" + length + ")";
        } else if (type == int.class || type == Integer.class) {
            return "INT";
        } else if (type == long.class || type == Long.class) {
            return "BIGINT";
        } else if (type == double.class || type == Double.class) {
            return "DOUBLE";
        } else if (type == float.class || type == Float.class) {
            return "FLOAT";
        } else if (type == boolean.class || type == Boolean.class) {
            return "BOOLEAN";
        } else if (type == Date.class || type == LocalDate.class) {
            return "DATE";
        } else if (type == LocalDateTime.class) {
            return "TIMESTAMP";
        } else {
            return "VARCHAR(255)"; // Default fallback
        }
    }
}