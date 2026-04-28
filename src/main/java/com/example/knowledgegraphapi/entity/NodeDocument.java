package com.example.knowledgegraphapi.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

@Document(indexName = "knowledge_nodes")
public class NodeDocument {

    @Id
    private String id;

    @Field(type = FieldType.Text, analyzer = "ik_max_word", searchAnalyzer = "ik_smart")
    private String name;

    @Field(type = FieldType.Keyword)
    private String nodeId;

    @Field(type = FieldType.Keyword)
    private String projectId;

    @Field(type = FieldType.Integer)
    private Integer level;

    public NodeDocument() {}

    public NodeDocument(String nodeId, String name, String projectId, Integer level) {
        this.id = nodeId;
        this.nodeId = nodeId;
        this.name = name;
        this.projectId = projectId;
        this.level = level;
    }

    // getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }
    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }
    public Integer getLevel() { return level; }
    public void setLevel(Integer level) { this.level = level; }
}