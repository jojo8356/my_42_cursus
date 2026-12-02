package fr._42.printer.logic;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;

public final class ImageConverter {
    private ImageConverter() {
    }

    public static String render(Path imagePath, char whitePixel, char blackPixel)
            throws IOException {
        BufferedImage image = ImageIO.read(imagePath.toFile());
        if (image == null) {
            throw new IOException("Unsupported or corrupt image: " + imagePath);
        }
        return render(image, whitePixel, blackPixel);
    }

    public static String render(BufferedImage image, char whitePixel, char blackPixel) {
        if (image == null) {
            throw new IllegalArgumentException("Image must not be null");
        }
        StringBuilder output = new StringBuilder(
                (image.getWidth() + 1) * image.getHeight());
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                int red = (rgb >>> 16) & 0xff;
                int green = (rgb >>> 8) & 0xff;
                int blue = rgb & 0xff;
                int luminance = (red * 299 + green * 587 + blue * 114) / 1000;
                output.append(luminance >= 128 ? whitePixel : blackPixel);
            }
            if (y + 1 < image.getHeight()) {
                output.append(System.lineSeparator());
            }
        }
        return output.toString();
    }
}
