import java.net.MalformedURLException;
import java.net.URL;

public final class UrlTask {
    private final int number;
    private final URL url;

    public UrlTask(int number, String address) {
        if (number < 1 || address == null || address.isBlank()) {
            throw new IllegalArgumentException("Invalid download task");
        }
        try {
            this.url = new URL(address);
        } catch (MalformedURLException malformed) {
            throw new IllegalArgumentException("Invalid URL: " + address, malformed);
        }
        this.number = number;
    }

    public int getNumber() {
        return number;
    }

    public URL getUrl() {
        return url;
    }
}
