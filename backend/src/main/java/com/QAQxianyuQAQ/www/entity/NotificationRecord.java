package com.QAQxianyuQAQ.www.entity;

import java.time.Instant;

public class NotificationRecord {
    private Long id;
    private String type;
    private String title;
    private String payload;
    private int actorCount;
    private boolean read;
    private Instant readAt;
    private Instant createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
    public int getActorCount() { return actorCount; }
    public void setActorCount(int actorCount) { this.actorCount = actorCount; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public Instant getReadAt() { return readAt; }
    public void setReadAt(Instant readAt) { this.readAt = readAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
