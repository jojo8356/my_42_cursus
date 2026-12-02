package fr._42.components.printer;

import fr._42.components.renderer.Renderer;
import java.util.Objects;

public final class PrinterWithPrefixImpl implements Printer {
    private final Renderer renderer;
    private String prefix = "";

    public PrinterWithPrefixImpl(Renderer renderer) {
        this.renderer = Objects.requireNonNull(renderer, "Renderer is required");
    }

    public void setPrefix(String prefix) {
        this.prefix = Objects.requireNonNull(prefix, "Prefix is required");
    }

    @Override
    public void print(String message) {
        renderer.render(prefix.isEmpty() ? message : prefix + " " + message);
    }
}
