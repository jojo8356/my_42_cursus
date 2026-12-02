import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;

public final class DownloadQueue {
    private final Queue<UrlTask> tasks = new ArrayDeque<>();

    public DownloadQueue(List<UrlTask> initialTasks) {
        if (initialTasks == null) {
            throw new IllegalArgumentException("Task list must not be null");
        }
        tasks.addAll(initialTasks);
    }

    public synchronized UrlTask take() {
        return tasks.poll();
    }
}
