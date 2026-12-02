package fr._42.components.renderer;

import fr._42.components.preprocessor.PreProcessor;
import java.util.Objects;

public final class RendererErrImpl implements Renderer {
    private final PreProcessor preProcessor;

    public RendererErrImpl(PreProcessor preProcessor) {
        this.preProcessor = Objects.requireNonNull(preProcessor, "PreProcessor is required");
    }

    @Override
    public void render(String message) {
        System.err.println(preProcessor.process(message));
    }
}
