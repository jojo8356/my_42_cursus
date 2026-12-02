package fr._42.quarkus.q01;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

@ApplicationScoped
public class GreetingConfig {
    @ConfigProperty(name = "piscina.greeting", defaultValue = "ciao")
    String greeting;

    public String value() {
        return greeting;
    }
}
