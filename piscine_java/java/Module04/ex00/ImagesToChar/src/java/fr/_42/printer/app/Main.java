package fr._42.printer.app;

import fr._42.printer.logic.ImageConverter;
import java.io.IOException;
import java.nio.file.Path;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length != 3 || args[0].length() != 1 || args[1].length() != 1) {
            System.err.println("Usage: java fr._42.printer.app.Main <white-char> "
                    + "<black-char> <image.bmp>");
            System.exit(2);
            return;
        }
        try {
            System.out.println(ImageConverter.render(Path.of(args[2]),
                    args[0].charAt(0), args[1].charAt(0)));
        } catch (IOException | RuntimeException error) {
            System.err.println("Cannot render image: " + error.getMessage());
            System.exit(1);
        }
    }
}
