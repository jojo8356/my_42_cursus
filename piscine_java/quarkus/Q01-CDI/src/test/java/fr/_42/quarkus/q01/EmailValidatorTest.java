package fr._42.quarkus.q01;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmailValidatorTest {
    private final EmailValidator validator = new EmailValidator();

    @Test
    void acceptsOnlySingleAtAddressWithNonemptyLocalAndDottedDomain() {
        assertTrue(validator.verifyEmailAddress("a@b.test"));
        assertTrue(validator.verifyEmailAddress("first.last@example.co.uk"));
        assertFalse(validator.verifyEmailAddress(null));
        assertFalse(validator.verifyEmailAddress("abc"));
        assertFalse(validator.verifyEmailAddress("@example.test"));
        assertFalse(validator.verifyEmailAddress("a@@example.test"));
        assertFalse(validator.verifyEmailAddress("a@.test"));
        assertFalse(validator.verifyEmailAddress("a@example."));
        assertFalse(validator.verifyEmailAddress("a@example test"));
        assertEquals("example.co.uk", validator.extractDomain("first.last@example.co.uk"));
        assertThrows(IllegalArgumentException.class, () -> validator.extractDomain("abc"));
    }
}
