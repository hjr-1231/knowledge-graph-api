package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.entity.Project;
import com.example.knowledgegraphapi.entity.Node;
import com.example.knowledgegraphapi.entity.Edge;
import com.example.knowledgegraphapi.entity.User;
import com.example.knowledgegraphapi.repository.ProjectRepository;
import com.example.knowledgegraphapi.repository.NodeRepository;
import com.example.knowledgegraphapi.repository.EdgeRepository;
import com.example.knowledgegraphapi.repository.OperationHistoryRepository;
import com.example.knowledgegraphapi.service.OperationService;
import com.example.knowledgegraphapi.service.RedisService;
import com.example.knowledgegraphapi.service.CacheKeyManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import jakarta.annotation.PostConstruct;

@Service
public class ProjectService {

    @Autowired
    private ProjectRepository projectRepository;
    
    @Autowired
    private NodeRepository nodeRepository;
    
    @Autowired
    private EdgeRepository edgeRepository;

    @Autowired
    private OperationService operationService;

    @Autowired
    private OperationHistoryRepository operationHistoryRepository;

    @Autowired
    private RedisService redisService;

    // 在 GraphService 的现有 @Autowired 字段后添加：
    @Autowired
    private MetricsService metricsService;

    // 缓存键定义
    private static final String PROJECT_CACHE_PREFIX = "project:user:";
    private static final String ALL_PROJECTS_CACHE_KEY = "project:all";

    private final List<Map<String, Object>> mockProjects = new ArrayList<>();
    private AtomicLong projectIdGenerator;

    public ProjectService() {
    }
    
    @PostConstruct
    public void init() {
        // 从数据库中获取最大的projectId，确保生成唯一的项目ID
        List<Project> projects = projectRepository.findAll();
        long maxId = 0;
        for (Project project : projects) {
            try {
                long projectId = Long.parseLong(project.getProjectId());
                if (projectId > maxId) {
                    maxId = projectId;
                }
            } catch (NumberFormatException e) {
                // 忽略非数字格式的projectId
            }
        }
        projectIdGenerator = new AtomicLong(maxId);
    }

    public Map<String, Object> createProject(String name, String description, Long userId) {
        Map<String, Object> result = new HashMap<>();
        String projectId = String.valueOf(projectIdGenerator.incrementAndGet());
        Map<String, Object> newProject = new HashMap<>();
        newProject.put("id", projectId);
        newProject.put("name", name);
        newProject.put("description", description);
        newProject.put("createdAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        newProject.put("updatedAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        newProject.put("nodeCount", 0);
        mockProjects.add(newProject);

        try {
            Project project = new Project();
            project.setProjectId(projectId);
            project.setName(name);
            project.setDescription(description);
            project.setNodeCount(0);
            // 设置项目的用户
            if (userId != null) {
                User user = new User();
                user.setId(userId);
                project.setUser(user);
            }
            projectRepository.save(project);
            
            // 清除相关缓存
            if (userId != null) {
                String userCacheKey = PROJECT_CACHE_PREFIX + userId;
                redisService.delete(userCacheKey);
                System.out.println("【ProjectService】清除用户项目缓存，用户ID：" + userId);
            }
            redisService.delete(ALL_PROJECTS_CACHE_KEY);
            System.out.println("【ProjectService】清除所有项目缓存");
        } catch (Exception e) {
            e.printStackTrace();
        }

        result.put("id", projectId);
        result.put("name", name);
        result.put("description", description);
        result.put("success", true);
        result.put("message", "项目创建成功");
        // 在 return result; 之前添加：
        metricsService.recordProjectCreate();
        return result;
    }

    /**
     * 根据用户ID获取项目
     * @param userId 用户ID
     * @return 项目列表
     */
    public String getUserProjects(Long userId) {
        try {
            // 尝试从Redis缓存获取
            String cacheKey = PROJECT_CACHE_PREFIX + userId;
            Object cachedData = redisService.get(cacheKey);
            if (cachedData != null) {
                System.out.println("【ProjectService】从Redis缓存获取项目列表，用户ID：" + userId);
                return cachedData.toString();
            }

            // 从数据库获取
            List<Project> projects = projectRepository.findByUser_Id(userId);
            List<Map<String, Object>> projectList = new ArrayList<>();
            
            for (Project project : projects) {
                Map<String, Object> projectMap = new HashMap<>();
                projectMap.put("id", project.getProjectId());
                projectMap.put("name", project.getName());
                projectMap.put("description", project.getDescription());
                projectMap.put("nodeCount", project.getNodeCount());
                projectMap.put("createdAt", project.getCreatedAt() != null ? project.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
                projectMap.put("updatedAt", project.getUpdatedAt() != null ? project.getUpdatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
                projectList.add(projectMap);
            }
            
            // 使用 Jackson 库将对象转换为 JSON 字符串
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            String result = mapper.writeValueAsString(projectList);
            
            // 缓存到Redis
            redisService.setWithExpire(cacheKey, result, CacheKeyManager.GRAPH_DATA_EXPIRY_SECONDS);
            System.out.println("【ProjectService】缓存项目列表到Redis，用户ID：" + userId + "，项目数：" + projectList.size());
            
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            return "[]";
        }
    }

    // 返回所有项目数据
    public String getAllProjects() {
        try {
            // 尝试从Redis缓存获取
            String cacheKey = ALL_PROJECTS_CACHE_KEY;
            Object cachedData = redisService.get(cacheKey);
            if (cachedData != null) {
                System.out.println("【ProjectService】从Redis缓存获取所有项目列表");
                return cachedData.toString();
            }

            // 从数据库获取
            List<Project> projects = projectRepository.findAll();
            List<Map<String, Object>> projectList = new ArrayList<>();
            
            for (Project project : projects) {
                Map<String, Object> projectMap = new HashMap<>();
                projectMap.put("id", project.getProjectId());
                projectMap.put("name", project.getName());
                projectMap.put("description", project.getDescription());
                projectMap.put("nodeCount", project.getNodeCount());
                projectMap.put("createdAt", project.getCreatedAt() != null ? project.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
                projectMap.put("updatedAt", project.getUpdatedAt() != null ? project.getUpdatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : null);
                projectList.add(projectMap);
            }
            
            // 使用 Jackson 库将对象转换为 JSON 字符串
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            String result = mapper.writeValueAsString(projectList);
            
            // 缓存到Redis
            redisService.setWithExpire(cacheKey, result, CacheKeyManager.GRAPH_DATA_EXPIRY_SECONDS);
            System.out.println("【ProjectService】缓存所有项目列表到Redis，项目数：" + projectList.size());
            
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            return "[]";
        }
    }

    public Map<String, Object> updateProject(String projectId, String name, String description) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 首先根据projectId查找项目
            Project project = projectRepository.findByProjectId(projectId);
            if (project != null) {
                // 记录修改前的项目信息
                String oldName = project.getName();
                String oldDescription = project.getDescription();
                
                // 更新数据库中的项目
                project.setName(name);
                project.setDescription(description);
                projectRepository.save(project);
                
                // 清除相关缓存
                if (project.getUser() != null && project.getUser().getId() != null) {
                    String userCacheKey = PROJECT_CACHE_PREFIX + project.getUser().getId();
                    redisService.delete(userCacheKey);
                    System.out.println("【ProjectService】清除用户项目缓存，用户ID：" + project.getUser().getId());
                }
                redisService.delete(ALL_PROJECTS_CACHE_KEY);
                System.out.println("【ProjectService】清除所有项目缓存");
                
                // 记录操作历史
                if (projectId != null && !projectId.isEmpty()) {
                    Map<String, Object> operationData = new HashMap<>();
                    operationData.put("operationType", "UPDATE_PROJECT");
                    operationData.put("projectId", projectId);
                    operationData.put("oldName", oldName);
                    operationData.put("newName", name);
                    operationData.put("oldDescription", oldDescription);
                    operationData.put("newDescription", description);
                    operationService.recordOperation(projectId, "UPDATE_PROJECT", operationData);
                }
                
                // 更新mockProjects中的项目
                for (Map<String, Object> projectMap : mockProjects) {
                    if (projectMap.get("id").equals(projectId)) {
                        projectMap.put("name", name);
                        projectMap.put("description", description);
                        projectMap.put("updatedAt", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                        break;
                    }
                }
                
                result.put("success", true);
                result.put("message", "项目更新成功");
            } else {
                result.put("success", false);
                result.put("message", "项目不存在");
            }
        } catch (Exception e) {
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "项目更新失败: " + e.getMessage());
        }
        return result;
    }

    @Transactional
    public Map<String, Object> deleteProject(String projectId) {
        Map<String, Object> result = new HashMap<>();
        try {
            // 首先根据projectId查找项目
            Project project = projectRepository.findByProjectId(projectId);
            if (project != null) {
                // 先删除与该项目关联的操作历史记录
                operationHistoryRepository.deleteByProjectId(projectId);
                
                // 再删除与该项目关联的边
                List<Edge> edges = edgeRepository.findAll();
                for (Edge edge : edges) {
                    if (edge.getProject() != null && edge.getProject().getProjectId().equals(projectId)) {
                        edgeRepository.delete(edge);
                    }
                }
                
                // 再删除与该项目关联的节点
                List<Node> nodes = nodeRepository.findAll();
                for (Node node : nodes) {
                    if (node.getProject() != null && node.getProject().getProjectId().equals(projectId)) {
                        nodeRepository.delete(node);
                    }
                }
                
                // 最后删除项目
                projectRepository.deleteById(project.getId());
                // 从mockProjects中删除项目
                boolean removed = mockProjects.removeIf(projectMap -> projectMap.get("id").equals(projectId));
                
                // 清除相关缓存
                if (project.getUser() != null && project.getUser().getId() != null) {
                    String userCacheKey = PROJECT_CACHE_PREFIX + project.getUser().getId();
                    redisService.delete(userCacheKey);
                    System.out.println("【ProjectService】清除用户项目缓存，用户ID：" + project.getUser().getId());
                }
                redisService.delete(ALL_PROJECTS_CACHE_KEY);
                System.out.println("【ProjectService】清除所有项目缓存");
                
                result.put("success", true);
                result.put("message", "项目删除成功");
            } else {
                result.put("success", false);
                result.put("message", "项目不存在");
            }
        } catch (Exception e) {
            e.printStackTrace();
            result.put("success", false);
            result.put("message", "项目删除失败: " + e.getMessage());
        }

        // 在 return result; 之前添加：
        metricsService.recordProjectDelete();
        return result;
    }

    public void updateNodeCount(String projectId) {
    }
}