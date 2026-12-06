package com.verdant.app.models;

import java.util.ArrayList;
import java.util.List;

/**
 * Operational monitoring event persisted across restarts, with independent supporting signals
 * and a chronological timeline from detection through verified recovery.
 */
public class SystemEvent {
    private String eventId;
    private String conditionKey;
    private String title;
    private String summary;
    private EventCategory category;
    private AlertSeverity severity;
    private EventStatus status;
    private long startTime;
    private long detectionTime;
    private long recoveryTime;
    private long lastUpdatedTime;
    private TelemetryPayload supportingSnapshot;
    private List<EventTimelineEntry> timeline;

    public SystemEvent() {
        this.timeline = new ArrayList<>();
        this.status = EventStatus.ACTIVE;
    }

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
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

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public EventCategory getCategory() {
        return category == null ? EventCategory.THRESHOLD : category;
    }

    public void setCategory(EventCategory category) {
        this.category = category;
    }

    public AlertSeverity getSeverity() {
        return severity == null ? AlertSeverity.WARNING : severity;
    }

    public void setSeverity(AlertSeverity severity) {
        this.severity = severity;
    }

    public EventStatus getStatus() {
        return status == null ? EventStatus.ACTIVE : status;
    }

    public void setStatus(EventStatus status) {
        this.status = status;
    }

    public long getStartTime() {
        return startTime;
    }

    public void setStartTime(long startTime) {
        this.startTime = startTime;
    }

    public long getDetectionTime() {
        return detectionTime;
    }

    public void setDetectionTime(long detectionTime) {
        this.detectionTime = detectionTime;
    }

    public long getRecoveryTime() {
        return recoveryTime;
    }

    public void setRecoveryTime(long recoveryTime) {
        this.recoveryTime = recoveryTime;
    }

    public long getLastUpdatedTime() {
        return lastUpdatedTime;
    }

    public void setLastUpdatedTime(long lastUpdatedTime) {
        this.lastUpdatedTime = lastUpdatedTime;
    }

    public TelemetryPayload getSupportingSnapshot() {
        return supportingSnapshot;
    }

    public void setSupportingSnapshot(TelemetryPayload supportingSnapshot) {
        this.supportingSnapshot = supportingSnapshot;
    }

    public List<EventTimelineEntry> getTimeline() {
        if (timeline == null) {
            timeline = new ArrayList<>();
        }
        return timeline;
    }

    public void setTimeline(List<EventTimelineEntry> timeline) {
        this.timeline = timeline != null ? timeline : new ArrayList<>();
    }

    public void addTimelineEntry(EventTimelineEntry entry) {
        if (entry != null) {
            getTimeline().add(entry);
        }
    }
}
