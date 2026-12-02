package fr._42.processors;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GeneratedFormTest {
    @Test
    void compilerCreatesEscapedHtmlInClassOutput() throws IOException {
        try (InputStream input = getClass().getClassLoader()
                .getResourceAsStream("user_form.html")) {
            assertNotNull(input, "annotation processor must emit user_form.html");
            String html = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            assertEquals("<form action = \"/users?next=a&amp;b\" method = \"post\">\n"
                    + "<input type = \"text\" name = \"first_name\" "
                    + "placeholder = \"What&#39;s your &lt;first&gt; name?\" required>\n"
                    + "<input type = \"email\" name = \"email\" "
                    + "placeholder = \"Email address\">\n"
                    + "<input type = \"submit\" value = \"Send\">\n</form>\n", html);
        }
    }
}
