package com.example.knowledgegraphapi.repository;

import com.example.knowledgegraphapi.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project, Long> {

    // 根据projectId查询项目
    Project findByProjectId(String projectId);

    // 根据用户ID查询项目
    List<Project> findByUser_Id(Long userId);

    // 根据用户名查询项目
    List<Project> findByUserUsername(String username);
}