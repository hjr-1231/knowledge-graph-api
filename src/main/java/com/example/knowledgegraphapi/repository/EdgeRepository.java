package com.example.knowledgegraphapi.repository;

import com.example.knowledgegraphapi.entity.Edge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface EdgeRepository extends JpaRepository<Edge, Long> {
    @Modifying
    @Query("DELETE FROM Edge e WHERE e.sourceId = :sourceId OR e.targetId = :targetId")
    void deleteBySourceIdOrTargetId(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);
    
    // 根据项目ID查询边
    List<Edge> findByProject_ProjectId(String projectId);
    
    // 根据项目ID删除边
    void deleteByProject_ProjectId(String projectId);
    
    // 根据源节点ID、目标节点ID、关系类型和项目ID查询关系
    List<Edge> findBySourceIdAndTargetIdAndRelationAndProject_ProjectId(Long sourceId, Long targetId, String relation, String projectId);
    
    // 根据源节点ID、目标节点ID和项目ID查询关系
    List<Edge> findBySourceIdAndTargetIdAndProject_ProjectId(Long sourceId, Long targetId, String projectId);
}