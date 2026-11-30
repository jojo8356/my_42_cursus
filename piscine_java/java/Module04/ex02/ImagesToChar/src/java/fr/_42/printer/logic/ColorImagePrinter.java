package fr._42.printer.logic;

import com.diogonunes.jcdp.color.ColoredPrinter;
import com.diogonunes.jcdp.color.api.Ansi.Attribute;
import com.diogonunes.jcdp.color.api.Ansi.BColor;
import com.diogonunes.jcdp.color.api.Ansi.FColor;
import java.awt.image.BufferedImage;

public final class ColorImagePrinter {
    private ColorImagePrinter() {
    }

    public static void print(BufferedImage image, BColor white, BColor black,
                             ColoredPrinter printer) {
        if (image == null || white == null || black == null || printer == null) {
            throw new IllegalArgumentException("Image, colors and printer are required");
        }
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                int red = (rgb >>> 16) & 0xff;
                int green = (rgb >>> 8) & 0xff;
                int blue = rgb & 0xff;
                int luminance = (red * 299 + green * 587 + blue * 114) / 1000;
                BColor color = luminance >= 128 ? white : black;
                printer.print(" ", Attribute.NONE, FColor.NONE, color);
            }
            System.out.println();
        }
    }
}
