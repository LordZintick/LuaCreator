package com.github.lordzintick.util;

import net.mcreator.ui.validation.ValidationResult;

import java.util.function.Function;
import java.util.regex.Pattern;

@FunctionalInterface
public interface Validator {
    ValidationResult validate(String input);

    static Validator simple(Function<String, Boolean> condition, String errorMessage) {
        return text -> condition.apply(text) ? ValidationResult.PASSED : new ValidationResult(ValidationResult.Type.ERROR, errorMessage);
    }

    static Validator simpleWarn(Function<String, Boolean> condition, String warnMessage) {
        return text -> condition.apply(text) ? ValidationResult.PASSED : new ValidationResult(ValidationResult.Type.WARNING, warnMessage);
    }

    static Validator notEmpty() {
        return simple(text -> !text.isEmpty(), "Value cannot be empty");
    }

    static Validator matches(Pattern regex, String errorMessage) {
        return simple(text -> regex.matcher(text).matches(), errorMessage);
    }

    static Validator minLength(int length) {
        return simple(text -> text.length() >= length, "Value must be at least " + length + " characters long");
    }

    static Validator maxLength(int length) {
        return simple(text -> text.length() <= length, "Value must be at most " + length + " characters long");
    }
}
