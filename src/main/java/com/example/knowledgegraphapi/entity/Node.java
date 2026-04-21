package com.example.knowledgegraphapi.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonBackReference;

@Entity
@Table(name = "nodes")
public class Node {

    public Node() {
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String nodeId;
    private String name;
    private Integer level;

    @ManyToOne
    @JsonBackReference
    private Project project;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // ========== 新增孤立节点字段 ==========
    @Column(name = "is_isolated", nullable = false)
    private Boolean isIsolated = false;

    @Column(name = "isolated_at")
    private LocalDateTime isolatedAt;

    @Column(name = "last_checked_at")
    private LocalDateTime lastCheckedAt;
    // =====================================

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // 原有 getters/setters ...

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }
    public Project getProject() { return project; }
    public void setProject(Project project) { this.project = project; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    // ========== 新增 getters/setters ==========
    public Boolean getIsIsolated() { return isIsolated; }
    public void setIsIsolated(Boolean isIsolated) { this.isIsolated = isIsolated; }
    public LocalDateTime getIsolatedAt() { return isolatedAt; }
    public void setIsolatedAt(LocalDateTime isolatedAt) { this.isolatedAt = isolatedAt; }
    public LocalDateTime getLastCheckedAt() { return lastCheckedAt; }
    public void setLastCheckedAt(LocalDateTime lastCheckedAt) { this.lastCheckedAt = lastCheckedAt; }
    // =========================================
}