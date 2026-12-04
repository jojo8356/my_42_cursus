package edu.school21.cinema.dto;

import edu.school21.cinema.models.VisitorEvent;

import java.time.format.DateTimeFormatter;

public class VisitorEventView {
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private final String browser;
    private final String dateTime;
    private final String ipAddress;

    public VisitorEventView(VisitorEvent event) {
        this.browser = "Visitor " + event.getBrowserId().substring(0, 8);
        this.dateTime = DATE_TIME_FORMAT.format(event.getVisitedAt());
        this.ipAddress = event.getIpAddress();
    }

    public String getBrowser() {
        return browser;
    }

    public String getDateTime() {
        return dateTime;
    }

    public String getIpAddress() {
        return ipAddress;
    }
}
