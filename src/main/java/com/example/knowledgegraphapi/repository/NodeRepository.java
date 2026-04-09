package com.example.knowledgegraphapi.repository;

import com.example.knowledgegraphapi.entity.Node;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface NodeRepository extends JpaRepository<Node, Long> {
    Node findByNodeId(String nodeId);
    void deleteByNodeId(String nodeId);
    Node findByNodeIdAndProject_ProjectId(String nodeId, String projectId);
    void deleteByNodeIdAndProject_ProjectId(String nodeId, String projectId);
    List<Node> findByProject_ProjectId(String projectId);
}