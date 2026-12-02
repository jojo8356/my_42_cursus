import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;

public final class Program {
    private static final String SIGNATURES_FILE = "signatures.txt";
    private static final String RESULT_FILE = "result.txt";

    private Program() {
    }

    public static void main(String[] args) {
        try {
            List<FileSignature> signatures = readSignatures(Path.of(SIGNATURES_FILE));
            try (Scanner scanner = new Scanner(System.in);
                 BufferedWriter result = Files.newBufferedWriter(Path.of(RESULT_FILE),
                         StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING,
                         StandardOpenOption.WRITE)) {
                while (scanner.hasNextLine()) {
                    String input = scanner.nextLine().trim();
                    if (input.equals("42")) {
                        break;
                    }
                    if (input.isEmpty()) {
                        continue;
                    }
                    String type = detect(Path.of(input), signatures);
                    if (type != null) {
                        result.write(type);
                        result.newLine();
                        System.out.println("PROCESSED");
                    } else {
                        System.out.println("UNDEFINED");
                    }
                }
            }
        } catch (IOException | IllegalArgumentException error) {
            System.err.println("Error: " + error.getMessage());
            System.exit(1);
        }
    }

    private static List<FileSignature> readSignatures(Path path) throws IOException {
        List<FileSignature> signatures = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                int delimiter = trimmed.indexOf(',');
                if (delimiter <= 0 || delimiter == trimmed.length() - 1) {
                    throw new IOException("Malformed signature row: " + line);
                }
                String type = trimmed.substring(0, delimiter).trim();
                String[] octets = trimmed.substring(delimiter + 1).trim().split("\\s+");
                byte[] bytes = new byte[octets.length];
                for (int index = 0; index < octets.length; index++) {
                    int value = Integer.parseInt(octets[index], 16);
                    if (value < 0 || value > 255) {
                        throw new IOException("Invalid signature byte: " + octets[index]);
                    }
                    bytes[index] = (byte) value;
                }
                signatures.add(new FileSignature(type, bytes));
            }
        }
        if (signatures.isEmpty()) {
            throw new IOException("No file signatures found in " + path);
        }
        signatures.sort(Comparator.comparingInt((FileSignature item) -> item.bytes.length)
                .reversed());
        return signatures;
    }

    private static String detect(Path file, List<FileSignature> signatures) {
        try (InputStream input = Files.newInputStream(file)) {
            int maximumLength = signatures.get(0).bytes.length;
            byte[] prefix = input.readNBytes(maximumLength);
            for (FileSignature signature : signatures) {
                if (prefix.length < signature.bytes.length) {
                    continue;
                }
                boolean matches = true;
                for (int index = 0; index < signature.bytes.length; index++) {
                    if (prefix[index] != signature.bytes[index]) {
                        matches = false;
                        break;
                    }
                }
                if (matches) {
                    return signature.type;
                }
            }
        } catch (IOException ignored) {
            // Unreadable and missing files are treated as unknown signatures.
        }
        return null;
    }

    private static final class FileSignature {
        private final String type;
        private final byte[] bytes;

        private FileSignature(String type, byte[] bytes) {
            this.type = type;
            this.bytes = bytes;
        }
    }
}
