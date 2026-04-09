package com.example.knowledgegraphapi.repository;

import com.example.knowledgegraphapi.entity.OperationHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface OperationHistoryRepository extends JpaRepository<OperationHistory, Long> {
    List<OperationHistory> findByProjectIdOrderByCreatedAtDesc(String projectId);
    void deleteByProjectId(String projectId);
    List<OperationHistory> findByProject_ProjectId(String projectId);
    void deleteByProject_ProjectId(String projectId);
}