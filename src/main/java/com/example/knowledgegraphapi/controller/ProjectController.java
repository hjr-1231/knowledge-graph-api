package com.example.knowledgegraphapi.controller;

import com.example.knowledgegraphapi.service.ProjectService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/project") // 👈 改成单数
public class ProjectController {

    @Autowired
    private ProjectService projectService;

    // 获取所有项目（前端请求的就是这个）
    @GetMapping // 👈 去掉 /all
    public String getAllProjects() {
        return projectService.getAllProjects();
    }

    // 根据用户ID获取项目
    @GetMapping("/user")
    public String getUserProjects(@RequestParam Long userId) {
        return projectService.getUserProjects(userId);
    }

    // 创建项目
    @PostMapping("/create")
    public Map<String, Object> createProject(@RequestBody Map<String, Object> projectData) {
        String name = (String) projectData.get("name");
        String description = (String) projectData.get("description");
        Long userId = null;
        if (projectData.containsKey("userId")) {
            Object userIdObj = projectData.get("userId");
            if (userIdObj != null) {
                if (userIdObj instanceof String) {
                    try {
                        userId = Long.parseLong((String) userIdObj);
                    } catch (NumberFormatException e) {
                    }
                } else if (userIdObj instanceof Number) {
                    userId = ((Number) userIdObj).longValue();
                }
            }
        }
        return projectService.createProject(name, description, userId);
    }

    // 更新项目
    @PostMapping("/update")
    public Map<String, Object> updateProject(@RequestBody Map<String, String> projectData) {
        String projectId = projectData.get("projectId");
        String name = projectData.get("name");
        String description = projectData.get("description");
        return projectService.updateProject(projectId, name, description);
    }

    // 删除项目
    @DeleteMapping("/delete")
    public Map<String, Object> deleteProject(@RequestParam String projectId) {
        return projectService.deleteProject(projectId);
    }
}