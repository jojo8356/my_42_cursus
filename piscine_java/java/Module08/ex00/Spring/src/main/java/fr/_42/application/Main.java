package fr._42.application;

import fr._42.components.printer.Printer;
import org.springframework.context.support.ClassPathXmlApplicationContext;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        try (ClassPathXmlApplicationContext context =
                     new ClassPathXmlApplicationContext("context.xml")) {
            Printer printer = context.getBean("printerWithPrefix", Printer.class);
            printer.print("Hello!");
        }
    }
}
