import java.io.IOException;
import java.io.InputStream;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class DownloadWorker extends Thread {
    private final int workerNumber;
    private final DownloadQueue queue;
    private final Path directory;

    public DownloadWorker(int workerNumber, DownloadQueue queue, Path directory) {
        super("Thread-" + workerNumber);
        this.workerNumber = workerNumber;
        this.queue = queue;
        this.directory = directory;
    }

    @Override
    public void run() {
        UrlTask task;
        while ((task = queue.take()) != null) {
            log("start", task);
            try {
                download(task);
            } catch (IOException error) {
                System.err.println(getName() + " failed download file number "
                        + task.getNumber() + ": " + error.getMessage());
            }
            log("finish", task);
        }
    }

    private void download(UrlTask task) throws IOException {
        URLConnection connection = task.getUrl().openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(15000);
        String baseName = Path.of(task.getUrl().getPath()).getFileName() == null
                ? "download.bin" : Path.of(task.getUrl().getPath()).getFileName().toString();
        if (baseName.isBlank() || baseName.equals(".") || baseName.equals("..")) {
            baseName = "download.bin";
        }
        Path target = directory.resolve(task.getNumber() + "-" + baseName);
        try (InputStream input = connection.getInputStream()) {
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void log(String action, UrlTask task) {
        synchronized (System.out) {
            System.out.println("Thread-" + workerNumber + " " + action
                    + " download file number " + task.getNumber());
        }
    }
}
