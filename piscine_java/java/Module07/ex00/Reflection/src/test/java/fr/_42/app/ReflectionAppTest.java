package fr._42.app;

import fr._42.classes.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReflectionAppTest {
    @Test
    void userPublicMethodMutatesPrivateHeight() {
        User user = new User("Ada", "Lovelace", 165);
        assertEquals(170, user.grow(5));
        assertEquals("User[firstName='Ada', lastName='Lovelace', height=170]",
                user.toString());
    }
}
