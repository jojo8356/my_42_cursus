package fr._42.components;

import fr._42.components.printer.Printer;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ClassPathXmlApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpringContextTest {
    @Test
    void xmlWiresPrefixPrinterToUppercaseRenderer() {
        PrintStream original = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        try (PrintStream redirected = new PrintStream(captured, true, StandardCharsets.UTF_8);
             ClassPathXmlApplicationContext context =
                     new ClassPathXmlApplicationContext("context.xml")) {
            System.setOut(redirected);
            context.getBean("printerWithPrefix", Printer.class).print("Hello!");
        } finally {
            System.setOut(original);
        }
        assertEquals("PREFIX HELLO!" + System.lineSeparator(),
                captured.toString(StandardCharsets.UTF_8));
    }

    @Test
    void contextExposesBothConfiguredPrinterBeans() {
        try (ClassPathXmlApplicationContext context =
                     new ClassPathXmlApplicationContext("context.xml")) {
            assertNotNull(context.getBean("printerWithPrefix", Printer.class));
            assertNotNull(context.getBean("printerWithDateTime", Printer.class));
            assertTrue(context.containsBean("rendererErr"));
        }
    }
}
