package com.verdant.app.models;

/**
 * Persisted alert notification linked to a system event when applicable.
 * Marking a notification read never automatically resolves its related operational event.
 */
public class VerdantNotification {
    private String notificationId;
    private String conditionKey;
    private String title;
    private String description;
    private EventCategory category;
    private AlertSeverity severity;
    private long timestamp;
    private boolean read;
    private String relatedEventId;

    public VerdantNotification() {
    }

    public String getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(String notificationId) {
        this.notificationId = notificationId;
    }

    public String getConditionKey() {
        return conditionKey;
    }

    public void setConditionKey(String conditionKey) {
        this.conditionKey = conditionKey;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public EventCategory getCategory() {
        return category == null ? EventCategory.THRESHOLD : category;
    }

    public void setCategory(EventCategory category) {
        this.category = category;
    }

    public AlertSeverity getSeverity() {
        return severity == null ? AlertSeverity.INFORMATION : severity;
    }

    public void setSeverity(AlertSeverity severity) {
        this.severity = severity;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public String getRelatedEventId() {
        return relatedEventId;
    }

    public void setRelatedEventId(String relatedEventId) {
        this.relatedEventId = relatedEventId;
    }
}
