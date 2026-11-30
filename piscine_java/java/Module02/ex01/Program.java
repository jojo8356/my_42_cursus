import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Program {
    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private Program() {
    }

    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("Usage: java Program <first-file> <second-file>");
            System.exit(2);
            return;
        }
        try {
            Map<String, long[]> frequencies = new TreeMap<>();
            countWords(Path.of(args[0]), frequencies, 0);
            countWords(Path.of(args[1]), frequencies, 1);
            writeDictionary(frequencies);
            System.out.println("Similarity = " + formatSimilarity(frequencies));
        } catch (IOException error) {
            System.err.println("Error: " + error.getMessage());
            System.exit(1);
        }
    }

    private static void countWords(Path path, Map<String, long[]> frequencies,
                                   int document) throws IOException {
        if (Files.size(path) > 10L * 1024L * 1024L) {
            throw new IOException("Input exceeds 10 MiB: " + path);
        }
        String text = Files.readString(path, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        Matcher matcher = WORD.matcher(text);
        while (matcher.find()) {
            String word = matcher.group();
            long[] counts = frequencies.computeIfAbsent(word, ignored -> new long[2]);
            counts[document]++;
        }
    }

    private static void writeDictionary(Map<String, long[]> frequencies) throws IOException {
        try (var writer = Files.newBufferedWriter(Path.of("dictionary.txt"),
                StandardCharsets.UTF_8)) {
            for (String word : frequencies.keySet()) {
                writer.write(word);
                writer.newLine();
            }
        }
    }

    private static String formatSimilarity(Map<String, long[]> frequencies) {
        double dot = 0;
        double firstSquared = 0;
        double secondSquared = 0;
        for (long[] counts : frequencies.values()) {
            dot += (double) counts[0] * counts[1];
            firstSquared += (double) counts[0] * counts[0];
            secondSquared += (double) counts[1] * counts[1];
        }
        double denominator = Math.sqrt(firstSquared) * Math.sqrt(secondSquared);
        double similarity = denominator == 0 ? 0 : dot / denominator;
        DecimalFormat format = new DecimalFormat("0.00",
                DecimalFormatSymbols.getInstance(Locale.ROOT));
        format.setGroupingUsed(false);
        return format.format(similarity);
    }
}
