import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.Scanner;

public final class Program {
    private static final String URLS_FILE = "files_urls.txt";
    private static final Path DOWNLOAD_DIRECTORY = Path.of("downloads");

    private Program() {
    }

    public static void main(String[] args) {
        try {
            int threadCount = parseThreadCount(args);
            List<UrlTask> tasks = readTasks(Path.of(URLS_FILE));
            Files.createDirectories(DOWNLOAD_DIRECTORY);
            DownloadQueue queue = new DownloadQueue(tasks);
            DownloadWorker[] workers = new DownloadWorker[threadCount];
            for (int index = 0; index < threadCount; index++) {
                workers[index] = new DownloadWorker(index + 1, queue,
                        DOWNLOAD_DIRECTORY);
                workers[index].start();
            }
            for (DownloadWorker worker : workers) {
                worker.join();
            }
        } catch (IOException | IllegalArgumentException error) {
            System.err.println("Error: " + error.getMessage());
            System.exit(1);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static int parseThreadCount(String[] args) {
        if (args.length != 1 || !args[0].startsWith("--threadsCount=")) {
            throw new IllegalArgumentException(
                    "Usage: java Program --threadsCount=N");
        }
        int count = Integer.parseInt(args[0].substring("--threadsCount=".length()));
        if (count < 1 || count > 1000) {
            throw new IllegalArgumentException("Thread count must be between 1 and 1000");
        }
        return count;
    }

    private static List<UrlTask> readTasks(Path file) throws IOException {
        List<UrlTask> tasks = new ArrayList<>();
        try (Scanner scanner = new Scanner(file)) {
            int number = 0;
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                number++;
                tasks.add(new UrlTask(number, line));
            }
        }
        return tasks;
    }
}
