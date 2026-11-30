package fr._42.processors;

import fr._42.annotations.HtmlForm;
import fr._42.annotations.HtmlInput;
import java.io.IOException;
import java.io.Writer;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.FilerException;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.StandardLocation;

public final class HtmlProcessor extends AbstractProcessor {
    private final Set<String> generatedFiles = new HashSet<>();

    @Override
    public Set<String> getSupportedAnnotationTypes() {
        return Set.of(HtmlForm.class.getCanonicalName());
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.RELEASE_17;
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations,
                           RoundEnvironment roundEnvironment) {
        for (Element element : roundEnvironment.getElementsAnnotatedWith(HtmlForm.class)) {
            if (element.getKind() != ElementKind.CLASS) {
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                        "@HtmlForm can annotate classes only", element);
                continue;
            }
            HtmlForm form = element.getAnnotation(HtmlForm.class);
            String fileName = form.fileName();
            if (!isSafeFileName(fileName)) {
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                        "Form fileName must be a plain .html file", element);
                continue;
            }
            if (!generatedFiles.add(fileName)) {
                continue;
            }
            try (Writer writer = processingEnv.getFiler()
                    .createResource(StandardLocation.CLASS_OUTPUT, "", fileName, element)
                    .openWriter()) {
                writeForm(writer, element, form);
            } catch (FilerException duplicate) {
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                        "Duplicate generated form file: " + fileName, element);
            } catch (IOException error) {
                processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR,
                        "Could not generate " + fileName + ": " + error.getMessage(), element);
            }
        }
        return true;
    }

    private static void writeForm(Writer writer, Element type, HtmlForm form)
            throws IOException {
        writer.write("<form action = \"" + escape(form.action()) + "\" method = \""
                + escape(form.method()) + "\">\n");
        for (Element field : type.getEnclosedElements()) {
            HtmlInput input = field.getAnnotation(HtmlInput.class);
            if (field.getKind() != ElementKind.FIELD || input == null) {
                continue;
            }
            writer.write("<input type = \"" + escape(input.type()) + "\" name = \""
                    + escape(input.name()) + "\" placeholder = \""
                    + escape(input.placeholder()) + "\"");
            if (input.required()) {
                writer.write(" required");
            }
            writer.write(">\n");
        }
        writer.write("<input type = \"submit\" value = \"Send\">\n</form>\n");
    }

    private static boolean isSafeFileName(String fileName) {
        return fileName != null && fileName.endsWith(".html")
                && !fileName.contains("/") && !fileName.contains("\\")
                && !fileName.equals(".html");
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
