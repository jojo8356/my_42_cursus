package fr._42.printer.app;

import fr._42.printer.logic.ImageConverter;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        if (args.length != 0) {
            System.err.println("Usage: java -jar images-to-chars-printer.jar");
            System.exit(2);
            return;
        }
        try (InputStream input = Main.class.getResourceAsStream("/resources/image.bmp")) {
            if (input == null) {
                throw new IOException("Bundled image resource not found");
            }
            BufferedImage image = ImageIO.read(input);
            if (image == null) {
                throw new IOException("Bundled BMP image is invalid");
            }
            System.out.println(ImageConverter.render(image, '.', '0'));
        } catch (IOException error) {
            System.err.println("Cannot render bundled image: " + error.getMessage());
            System.exit(1);
        }
    }
}
