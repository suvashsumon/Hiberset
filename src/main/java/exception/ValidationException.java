package exception;

import validation.ValidationResult;

public class ValidationException extends ORMException {
    private final ValidationResult validationResult;

    public ValidationException(ValidationResult validationResult) {
        super("Validation failed: " + validationResult.toString());
        this.validationResult = validationResult;
    }

    public ValidationResult getValidationResult() {
        return validationResult;
    }
}