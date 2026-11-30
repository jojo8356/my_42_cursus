package fr._42.sockets.app;

import fr._42.sockets.config.SocketsApplicationConfig;
import fr._42.sockets.server.Server;
import javax.sql.DataSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) throws Exception {
        int port = parsePort(args);
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(SocketsApplicationConfig.class)) {
            DataSource dataSource = context.getBean("dataSource", DataSource.class);
            new ResourceDatabasePopulator(new ClassPathResource("schema.sql"))
                    .execute(dataSource);
            context.getBean(Server.class).serveOne(port);
        }
    }

    private static int parsePort(String[] args) {
        int port = 8081;
        for (String arg : args) {
            if (!arg.startsWith("--port=")) {
                throw new IllegalArgumentException("Usage: --port=8081");
            }
            port = Integer.parseInt(arg.substring("--port=".length()));
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be in the range 1..65535");
        }
        return port;
    }
}
