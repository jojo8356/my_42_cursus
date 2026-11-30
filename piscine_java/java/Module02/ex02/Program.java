import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Scanner;
import java.util.stream.Stream;

public final class Program {
    private Path current;

    private Program(Path start) {
        current = start;
    }

    public static void main(String[] args) {
        Path start = parseStart(args);
        if (start == null) {
            System.err.println("Usage: java Program --current-folder=<absolute-path>");
            System.exit(2);
            return;
        }
        try {
            if (!Files.isDirectory(start)) {
                throw new IOException("Not a directory: " + start);
            }
            Program manager = new Program(start.toRealPath());
            manager.run();
        } catch (IOException error) {
            System.err.println("Error: " + error.getMessage());
            System.exit(1);
        }
    }

    private static Path parseStart(String[] args) {
        if (args.length != 1 || !args[0].startsWith("--current-folder=")) {
            return null;
        }
        String value = args[0].substring("--current-folder=".length());
        if (value.isBlank()) {
            return null;
        }
        Path path = Path.of(value);
        return path.isAbsolute() ? path.normalize() : null;
    }

    private void run() {
        try (Scanner scanner = new Scanner(System.in)) {
            System.out.println(current);
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                String[] parts = line.split("\\s+", 3);
                try {
                    switch (parts[0]) {
                        case "ls":
                            listContents();
                            break;
                        case "cd":
                            changeDirectory(parts);
                            break;
                        case "mv":
                            move(parts);
                            break;
                        case "exit":
                            return;
                        default:
                            System.out.println("Unknown command: " + parts[0]);
                    }
                } catch (IOException | IllegalArgumentException error) {
                    System.err.println("Error: " + error.getMessage());
                }
            }
        }
    }

    private void listContents() throws IOException {
        try (Stream<Path> entries = Files.list(current)) {
            for (Path entry : entries.sorted(Comparator.comparing(
                    path -> path.getFileName().toString())).toList()) {
                long bytes = Files.isDirectory(entry) ? directoryBytes(entry) : Files.size(entry);
                long kilobytes = Math.max(1, (bytes + 1023) / 1024);
                System.out.println(entry.getFileName() + " " + kilobytes + " KB");
            }
        }
    }

    private void changeDirectory(String[] parts) throws IOException {
        if (parts.length < 2) {
            throw new IllegalArgumentException("cd requires a folder name");
        }
        Path target = current.resolve(parts[1]).normalize();
        if (!Files.isDirectory(target)) {
            throw new IOException("Not a directory: " + target);
        }
        current = target.toRealPath();
        System.out.println(current);
    }

    private void move(String[] parts) throws IOException {
        if (parts.length < 3) {
            throw new IllegalArgumentException("mv requires source and destination");
        }
        Path source = current.resolve(parts[1]).normalize();
        if (!Files.exists(source)) {
            throw new IOException("No such file: " + source);
        }
        String destinationText = parts[2];
        Path destinationPath = Path.of(destinationText);
        Path destination = current.resolve(destinationPath).normalize();
        boolean bareName = !destinationPath.isAbsolute()
                && destinationPath.getNameCount() == 1
                && !destinationText.contains("/")
                && !destinationText.contains("\\");
        if (Files.isDirectory(destination)) {
            destination = destination.resolve(source.getFileName());
        } else if (bareName) {
            destination = current.resolve(destinationText);
        }
        Path parent = destination.getParent();
        if (parent == null || !Files.isDirectory(parent)) {
            throw new IOException("Destination directory does not exist: " + parent);
        }
        Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
    }

    private static long directoryBytes(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            long total = 0;
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                total = Math.addExact(total, Files.size(path));
            }
            return total;
        } catch (ArithmeticException overflow) {
            return Long.MAX_VALUE;
        }
    }
}
