package com.verdant.app.models;

/**
 * Single chronological entry inside a SystemEvent timeline.
 */
public class EventTimelineEntry {
    private long timestamp;
    private String title;
    private String detail;
    private AlertSeverity severity;

    public EventTimelineEntry() {
    }

    public EventTimelineEntry(long timestamp, String title, String detail, AlertSeverity severity) {
        this.timestamp = timestamp;
        this.title = title;
        this.detail = detail;
        this.severity = severity;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public AlertSeverity getSeverity() {
        return severity == null ? AlertSeverity.INFORMATION : severity;
    }

    public void setSeverity(AlertSeverity severity) {
        this.severity = severity;
    }
}
