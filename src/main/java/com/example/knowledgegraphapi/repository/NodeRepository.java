package com.example.knowledgegraphapi.repository;

import com.example.knowledgegraphapi.entity.Node;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface NodeRepository extends JpaRepository<Node, Long> {

    // 原有方法保持不变
    Node findByNodeId(String nodeId);
    void deleteByNodeId(String nodeId);
    Node findByNodeIdAndProject_ProjectId(String nodeId, String projectId);
    void deleteByNodeIdAndProject_ProjectId(String nodeId, String projectId);
    List<Node> findByProject_ProjectId(String projectId);

    // ========== 新增孤立节点相关方法 ==========

    /**
     * 查找项目的孤立节点
     */
    List<Node> findByProject_ProjectIdAndIsIsolatedTrue(String projectId);

    /**
     * 查找指定时间之前的孤立节点
     */
    List<Node> findByProject_ProjectIdAndIsIsolatedTrueAndIsolatedAtBefore(
            String projectId, LocalDateTime threshold);

    /**
     * 批量更新孤立状态
     */
    @Modifying
    @Transactional
    @Query("UPDATE Node n SET n.isIsolated = :isIsolated, n.isolatedAt = :isolatedAt, " +
            "n.lastCheckedAt = :lastCheckedAt WHERE n.nodeId = :nodeId AND n.project.projectId = :projectId")
    int updateIsolatedStatus(
            @Param("nodeId") String nodeId,
            @Param("projectId") String projectId,
            @Param("isIsolated") Boolean isIsolated,
            @Param("isolatedAt") LocalDateTime isolatedAt,
            @Param("lastCheckedAt") LocalDateTime lastCheckedAt);

    /**
     * 批量更新检查时间
     */
    @Modifying
    @Transactional
    @Query("UPDATE Node n SET n.lastCheckedAt = :lastCheckedAt WHERE n.project.projectId = :projectId")
    int updateLastCheckedAtByProject(
            @Param("projectId") String projectId,
            @Param("lastCheckedAt") LocalDateTime lastCheckedAt);
}