package fr._42.components.preprocessor;

import java.util.Locale;

public final class PreProcessorToUpperImpl implements PreProcessor {
    @Override
    public String process(String message) {
        return message == null ? null : message.toUpperCase(Locale.ROOT);
    }
}
