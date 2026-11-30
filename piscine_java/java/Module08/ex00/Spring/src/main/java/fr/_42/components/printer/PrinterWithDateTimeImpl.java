package fr._42.components.printer;

import fr._42.components.renderer.Renderer;
import java.time.LocalDateTime;
import java.util.Objects;

public final class PrinterWithDateTimeImpl implements Printer {
    private final Renderer renderer;

    public PrinterWithDateTimeImpl(Renderer renderer) {
        this.renderer = Objects.requireNonNull(renderer, "Renderer is required");
    }

    @Override
    public void print(String message) {
        renderer.render(LocalDateTime.now() + " " + message);
    }
}
