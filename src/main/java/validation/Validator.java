package validation;

import annotations.*;
import java.lang.reflect.Field;
import java.util.regex.Pattern;

public class Validator {
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@([A-Za-z0-9.-]+\\.[A-Za-z]{2,})$"
    );

    public ValidationResult validate(Object entity) {
        ValidationResult result = new ValidationResult();
        Class<?> clazz = entity.getClass();

        for (Field field : clazz.getDeclaredFields()) {
            field.setAccessible(true);
            try {
                Object value = field.get(entity);
                validateField(field, value, result);
            } catch (IllegalAccessException e) {
                result.addError("Cannot access field: " + field.getName());
            }
        }

        return result;
    }

    private void validateField(Field field, Object value, ValidationResult result) {
        String fieldName = field.getName();

        // NotNull validation
        if (field.isAnnotationPresent(NotNull.class)) {
            NotNull notNull = field.getAnnotation(NotNull.class);
            if (value == null) {
                result.addError(fieldName + ": " + notNull.message());
                return; // Skip other validations if null
            }
        }

        if (value == null) return; // Skip other validations if null

        // Size validation for strings
        if (field.isAnnotationPresent(Size.class) && value instanceof String str) {
            Size size = field.getAnnotation(Size.class);
            if (str.length() < size.min() || str.length() > size.max()) {
                String message = size.message()
                        .replace("{min}", String.valueOf(size.min()))
                        .replace("{max}", String.valueOf(size.max()));
                result.addError(fieldName + ": " + message);
            }
        }

        // Min validation for numbers
        if (field.isAnnotationPresent(Min.class) && value instanceof Number num) {
            Min min = field.getAnnotation(Min.class);
            if (num.longValue() < min.value()) {
                String message = min.message().replace("{value}", String.valueOf(min.value()));
                result.addError(fieldName + ": " + message);
            }
        }

        // Max validation for numbers
        if (field.isAnnotationPresent(Max.class) && value instanceof Number num) {
            Max max = field.getAnnotation(Max.class);
            if (num.longValue() > max.value()) {
                String message = max.message().replace("{value}", String.valueOf(max.value()));
                result.addError(fieldName + ": " + message);
            }
        }

        // Email validation
        if (field.isAnnotationPresent(Email.class) && value instanceof String str) {
            Email email = field.getAnnotation(Email.class);
            if (!EMAIL_PATTERN.matcher(str).matches()) {
                result.addError(fieldName + ": " + email.message());
            }
        }
    }
}