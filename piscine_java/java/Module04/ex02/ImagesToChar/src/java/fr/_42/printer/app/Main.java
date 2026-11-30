package fr._42.printer.app;

import com.beust.jcommander.JCommander;
import com.beust.jcommander.ParameterException;
import com.diogonunes.jcdp.color.ColoredPrinter;
import com.diogonunes.jcdp.color.api.Ansi.BColor;
import fr._42.printer.logic.ColorImagePrinter;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import javax.imageio.ImageIO;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        CLIOptions options = new CLIOptions();
        JCommander commander = JCommander.newBuilder()
                .addObject(options)
                .programName("images-to-chars-printer.jar")
                .build();
        try {
            commander.parse(args);
        } catch (ParameterException error) {
            System.err.println("Invalid command line: " + error.getMessage());
            commander.usage();
            System.exit(2);
            return;
        }
        if (options.help) {
            commander.usage();
            return;
        }

        try {
            BColor white = BColor.valueOf(options.white.toUpperCase(Locale.ROOT));
            BColor black = BColor.valueOf(options.black.toUpperCase(Locale.ROOT));
            try (InputStream input = Main.class.getResourceAsStream("/resources/image.bmp")) {
                if (input == null) {
                    throw new IOException("Bundled image resource not found");
                }
                BufferedImage image = ImageIO.read(input);
                if (image == null) {
                    throw new IOException("Bundled BMP image is invalid");
                }
                ColoredPrinter printer = new ColoredPrinter.Builder(1, false).build();
                ColorImagePrinter.print(image, white, black, printer);
            }
        } catch (IllegalArgumentException error) {
            System.err.println("Color must be one of JCDP BColor values: "
                    + error.getMessage());
            System.exit(2);
        } catch (IOException error) {
            System.err.println("Cannot render image: " + error.getMessage());
            System.exit(1);
        }
    }
}
