package edu.school21.cinema.validation;

import edu.school21.cinema.dto.RegistrationForm;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public final class PasswordsMatchValidator implements ConstraintValidator<PasswordsMatch, RegistrationForm> {
    @Override
    public boolean isValid(RegistrationForm value, ConstraintValidatorContext context) {
        if (value == null || value.getPassword() == null || value.getPasswordConfirmation() == null) {
            return true;
        }
        return value.getPassword().equals(value.getPasswordConfirmation());
    }
}
