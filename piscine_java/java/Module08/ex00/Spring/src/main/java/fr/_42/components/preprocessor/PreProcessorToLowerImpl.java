package fr._42.components.preprocessor;

import java.util.Locale;

public final class PreProcessorToLowerImpl implements PreProcessor {
    @Override
    public String process(String message) {
        return message == null ? null : message.toLowerCase(Locale.ROOT);
    }
}
