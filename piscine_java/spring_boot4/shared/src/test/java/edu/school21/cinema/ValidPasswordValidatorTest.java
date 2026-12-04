package edu.school21.cinema;

import edu.school21.cinema.validation.ValidPasswordValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidPasswordValidatorTest {
    private final ValidPasswordValidator validator = new ValidPasswordValidator();

    @Test
    void acceptsACompliantPasswordIncludingAllowedSymbols() {
        assertTrue(validator.isValid("Cinema!2026", null));
    }

    @Test
    void rejectsNullAndBlankValuesForTheNotBlankConstraintToHandle() {
        assertTrue(validator.isValid(null, null));
        assertTrue(validator.isValid("   ", null));
    }

    @Test
    void rejectsPasswordsShorterThanEightCharacters() {
        assertFalse(validator.isValid("Abc1234", null));
    }

    @Test
    void requiresAnUppercaseLetter() {
        assertFalse(validator.isValid("cinema2026", null));
    }

    @Test
    void requiresALowercaseLetter() {
        assertFalse(validator.isValid("CINEMA2026", null));
    }

    @Test
    void requiresADigit() {
        assertFalse(validator.isValid("CinemaPass", null));
    }

    @Test
    void rejectsValuesThatWouldBeSilentlyTruncatedByBcrypt() {
        assertFalse(validator.isValid("A" + repeat('b', 71) + "1", null));
    }

    private static String repeat(char value, int count) {
        StringBuilder result = new StringBuilder(count);
        for (int index = 0; index < count; index++) {
            result.append(value);
        }
        return result.toString();
    }
}
