package com.example.knowledgegraphapi;

import com.example.knowledgegraphapi.service.ProjectService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/project")
@CrossOrigin(origins = "http://localhost:5173", allowCredentials = "true")
public class ProjectController {

    @Autowired
    private ProjectService projectService;

    @PostMapping
    public Map<String, Object> createProject(@RequestBody Map<String, Object> projectData) {
        String name = (String) projectData.get("name");
        String description = (String) projectData.get("description");
        return projectService.createProject(name, description);
    }

    // 恢复成原来的样子，不带 HttpServletResponse
    @GetMapping
    public String getAllProjects() {
        return projectService.getAllProjects();
    }

    @PutMapping("/{id}")
    public Map<String, Object> updateProject(@PathVariable String id, @RequestBody Map<String, Object> projectData) {
        String name = (String) projectData.get("name");
        String description = (String) projectData.get("description");
        return projectService.updateProject(id, name, description);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> deleteProject(@PathVariable String id) {
        return projectService.deleteProject(id);
    }
}