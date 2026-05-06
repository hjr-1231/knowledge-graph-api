package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.entity.OperationHistory;
import com.example.knowledgegraphapi.entity.Node;
import com.example.knowledgegraphapi.entity.Edge;
import com.example.knowledgegraphapi.entity.Project;
import com.example.knowledgegraphapi.repository.OperationHistoryRepository;
import com.example.knowledgegraphapi.repository.NodeRepository;
import com.example.knowledgegraphapi.repository.EdgeRepository;
import com.example.knowledgegraphapi.repository.ProjectRepository;
import com.example.knowledgegraphapi.service.CacheKeyManager;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class OperationService {

    @Autowired
    private OperationHistoryRepository operationHistoryRepository;

    @Autowired
    private NodeRepository nodeRepository;

    @Autowired
    private EdgeRepository edgeRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private RedisService redisService;

    @Autowired
    @Lazy
    private GraphService graphService;

    @Autowired
    private MetricsService metricsService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 操作历史最大长度
    private static final int MAX_OPERATION_HISTORY_SIZE = 100;

    @Autowired
    private MessageProducer messageProducer;
    /**
     * 异步记录操作历史
     */
    public void recordOperationAsync(String projectId, String operationType, Object operationData) {
        messageProducer.sendOperationHistory(projectId, operationType, operationData);
    }

    /**
     * 同步记录操作历史(供消费者调用)
     * @param projectId 项目ID
     * @param operationType 操作类型
     * @param operationData 操作数据
     */
    @Transactional
    public void recordOperation(String projectId, String operationType, Object operationData) {
        try {
            // 序列化操作数据
            String dataJson = objectMapper.writeValueAsString(operationData);

            // 创建操作历史记录
            OperationHistory history = new OperationHistory();
            history.setProjectId(projectId);
            history.setOperationType(operationType);
            history.setOperationData(dataJson);

            // 设置项目关联
            Project project = projectRepository.findByProjectId(projectId);
            if (project != null) {
                history.setProject(project);
            }

            // 保存到数据库
            operationHistoryRepository.save(history);

            // 保存到Redis
            String historyKey = CacheKeyManager.getOperationHistoryKey(projectId);
            redisService.lpush(historyKey, (Object) dataJson);

            // 限制操作历史的大小
            redisService.ltrim(historyKey, 0, MAX_OPERATION_HISTORY_SIZE - 1);

            // 清空重做历史
            String redoKey = CacheKeyManager.getOperationRedoKey(projectId);
            redisService.delete(redoKey);

            log.info("记录操作历史：类型={}，项目ID={}", operationType, projectId);
        } catch (JsonProcessingException e) {
            log.error("序列化操作数据失败：{}", e.getMessage(), e);
        }
    }

    /**
     * 撤销操作
     * @param projectId 项目ID
     * @return 撤销结果
     */
    @Transactional
    public Map<String, Object> undo(String projectId) {
        try {
            // 从Redis获取操作历史（使用lpop获取最近的操作）
            String historyKey = CacheKeyManager.getOperationHistoryKey(projectId);
            String operationDataJson = redisService.lpop(historyKey);

            if (operationDataJson == null) {
                // 如果Redis中没有，从数据库获取
                List<OperationHistory> histories = operationHistoryRepository.findByProjectIdOrderByCreatedAtDesc(projectId);
                if (histories.isEmpty()) {
                    return Map.of("success", false, "message", "没有可撤销的操作");
                }
                OperationHistory history = histories.get(0);
                operationDataJson = history.getOperationData();
                operationHistoryRepository.delete(history);
            }

            // 反序列化操作数据
            Map<String, Object> operationData = objectMapper.readValue(operationDataJson, Map.class);
            String operationType = (String) operationData.get("operationType");

            // 执行撤销操作
            boolean success = executeUndo(operationType, operationData, projectId);

            if (success) {
                // 将操作添加到重做历史
                String redoKey = CacheKeyManager.getOperationRedoKey(projectId);
                redisService.lpush(redoKey, (Object) operationDataJson);

                // 清除相关缓存
                graphService.clearCache(projectId);

                // 在 return Map.of("success", true... 之前添加：
                metricsService.recordUndo();

                return Map.of("success", true, "message", "撤销操作成功");
            } else {
                return Map.of("success", false, "message", "撤销操作失败");
            }
        } catch (Exception e) {
            log.error("撤销操作失败：{}", e.getMessage(), e);
            return Map.of("success", false, "message", "撤销操作失败：" + e.getMessage());
        }
    }

    /**
     * 重做操作
     * @param projectId 项目ID
     * @return 重做结果
     */
    @Transactional
    public Map<String, Object> redo(String projectId) {
        try {
            // 从Redis获取重做历史（使用lpop获取最近的操作）
            String redoKey = CacheKeyManager.getOperationRedoKey(projectId);
            String operationDataJson = redisService.lpop(redoKey);

            if (operationDataJson == null) {
                return Map.of("success", false, "message", "没有可重做的操作");
            }

            // 反序列化操作数据
            Map<String, Object> operationData = objectMapper.readValue(operationDataJson, Map.class);
            String operationType = (String) operationData.get("operationType");

            // 执行重做操作
            boolean success = executeRedo(operationType, operationData, projectId);

            if (success) {
                // 将操作添加回操作历史
                String historyKey = CacheKeyManager.getOperationHistoryKey(projectId);
                redisService.lpush(historyKey, (Object) operationDataJson);

                // 清除相关缓存
                graphService.clearCache(projectId);

                // 在 return Map.of("success", true... 之前添加：
                metricsService.recordRedo();

                return Map.of("success", true, "message", "重做操作成功");
            } else {
                return Map.of("success", false, "message", "重做操作失败");
            }
        } catch (Exception e) {
            log.error("重做操作失败：{}", e.getMessage(), e);
            return Map.of("success", false, "message", "重做操作失败：" + e.getMessage());
        }
    }

    /**
     * 执行撤销操作
     */
    private boolean executeUndo(String operationType, Map<String, Object> operationData, String projectId) {
        try {
            switch (operationType) {
                case "DELETE_NODE":
                    // 恢复被删除的节点
                    Map<String, Object> nodeData = (Map<String, Object>) operationData.get("node");
                    if (nodeData != null) {
                        String nodeId = (String) nodeData.get("nodeId");
                        // 检查节点是否已经存在
                        Node existingNode = nodeRepository.findByNodeIdAndProject_ProjectId(nodeId, projectId);
                        if (existingNode == null) {
                            Node node = new Node();
                            node.setNodeId(nodeId);
                            node.setName((String) nodeData.get("name"));
                            Project project = projectRepository.findByProjectId(projectId);
                            if (project != null) {
                                node.setProject(project);
                            }
                            nodeRepository.save(node);
                        }
                        
                        // 恢复与该节点相关的关系
                        List<Map<String, Object>> relations = (List<Map<String, Object>>) operationData.get("relations");
                        if (relations != null) {
                            for (Map<String, Object> relation : relations) {
                                String sourceId = (String) relation.get("sourceId");
                                String targetId = (String) relation.get("targetId");
                                String relationType = (String) relation.get("relation");
                                
                                // 检查关系是否已经存在
                                List<Edge> existingEdges = edgeRepository.findBySourceIdAndTargetIdAndRelationAndProject_ProjectId(
                                        Long.parseLong(sourceId), Long.parseLong(targetId), relationType, projectId);
                                if (existingEdges.isEmpty()) {
                                    Edge edge = new Edge();
                                    edge.setSourceId(Long.parseLong(sourceId));
                                    edge.setTargetId(Long.parseLong(targetId));
                                    edge.setRelation(relationType);
                                    Project project = projectRepository.findByProjectId(projectId);
                                    if (project != null) {
                                        edge.setProject(project);
                                    }
                                    edgeRepository.save(edge);
                                }
                            }
                        }
                        return true;
                    }
                    break;
                case "ADD_NODE":
                    // 删除添加的节点
                    String nodeId = (String) operationData.get("nodeId");
                    if (nodeId != null) {
                        Node node = nodeRepository.findByNodeIdAndProject_ProjectId(nodeId, projectId);
                        if (node != null) {
                            nodeRepository.delete(node);
                        }
                        return true;
                    }
                    break;
                case "UPDATE_NODE":
                    // 恢复节点修改前的名称
                    String updateNodeId = (String) operationData.get("nodeId");
                    String oldName = (String) operationData.get("oldName");
                    if (updateNodeId != null && oldName != null) {
                        Node node = nodeRepository.findByNodeIdAndProject_ProjectId(updateNodeId, projectId);
                        if (node != null) {
                            node.setName(oldName);
                            nodeRepository.save(node);
                        }
                        return true;
                    }
                    break;
                case "DELETE_RELATION":
                    // 恢复被删除的关系
                    Map<String, Object> edgeData = (Map<String, Object>) operationData.get("edge");
                    if (edgeData != null) {
                        Edge edge = new Edge();
                        edge.setSourceId(Long.parseLong((String) edgeData.get("sourceId")));
                        edge.setTargetId(Long.parseLong((String) edgeData.get("targetId")));
                        edge.setRelation((String) edgeData.get("relation"));
                        Project project = projectRepository.findByProjectId(projectId);
                        if (project != null) {
                            edge.setProject(project);
                        }
                        edgeRepository.save(edge);
                        return true;
                    }
                    break;
                case "ADD_RELATION":
                    // 删除添加的关系
                    String sourceId = (String) operationData.get("sourceId");
                    String targetId = (String) operationData.get("targetId");
                    String relation = (String) operationData.get("relation");
                    if (sourceId != null && targetId != null && relation != null) {
                        List<Edge> edges = edgeRepository.findBySourceIdAndTargetIdAndRelationAndProject_ProjectId(
                                Long.parseLong(sourceId), Long.parseLong(targetId), relation, projectId);
                        for (Edge edge : edges) {
                            edgeRepository.delete(edge);
                        }
                        return true;
                    }
                    break;
                case "UPDATE_RELATION":
                    // 恢复关系修改前的名称
                    String edgeId = (String) operationData.get("edgeId");
                    String oldRelation = (String) operationData.get("oldRelation");
                    String updateSourceId = (String) operationData.get("sourceId");
                    String updateTargetId = (String) operationData.get("targetId");
                    if (edgeId != null && oldRelation != null && updateSourceId != null && updateTargetId != null) {
                        List<Edge> edges = edgeRepository.findBySourceIdAndTargetIdAndProject_ProjectId(
                                Long.parseLong(updateSourceId), Long.parseLong(updateTargetId), projectId);
                        for (Edge edge : edges) {
                            edge.setRelation(oldRelation);
                            edgeRepository.save(edge);
                        }
                        return true;
                    }
                    break;
                case "UPDATE_PROJECT":
                    // 恢复项目修改前的名称和描述
                    String updateProjectId = (String) operationData.get("projectId");
                    String oldProjectName = (String) operationData.get("oldName");
                    String oldProjectDescription = (String) operationData.get("oldDescription");
                    if (updateProjectId != null && oldProjectName != null) {
                        Project project = projectRepository.findByProjectId(updateProjectId);
                        if (project != null) {
                            project.setName(oldProjectName);
                            project.setDescription(oldProjectDescription);
                            projectRepository.save(project);
                        }
                        return true;
                    }
                    break;
            }
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 执行重做操作
     */
    private boolean executeRedo(String operationType, Map<String, Object> operationData, String projectId) {
        try {
            switch (operationType) {
                case "DELETE_NODE":
                    // 重新删除节点
                    String nodeId = (String) operationData.get("nodeId");
                    if (nodeId != null) {
                        Node node = nodeRepository.findByNodeIdAndProject_ProjectId(nodeId, projectId);
                        if (node != null) {
                            nodeRepository.delete(node);
                        }
                        
                        // 删除与该节点相关的关系
                        List<Map<String, Object>> relations = (List<Map<String, Object>>) operationData.get("relations");
                        if (relations != null) {
                            for (Map<String, Object> relation : relations) {
                                List<Edge> edges = edgeRepository.findBySourceIdAndTargetIdAndRelationAndProject_ProjectId(
                                        Long.parseLong((String) relation.get("sourceId")), 
                                        Long.parseLong((String) relation.get("targetId")), 
                                        (String) relation.get("relation"), 
                                        projectId);
                                for (Edge edge : edges) {
                                    edgeRepository.delete(edge);
                                }
                            }
                        }
                        return true;
                    }
                    break;
                case "ADD_NODE":
                    // 重新添加节点
                    Map<String, Object> nodeData = (Map<String, Object>) operationData.get("node");
                    if (nodeData != null) {
                        String addNodeId = (String) nodeData.get("nodeId");
                        // 检查节点是否已经存在
                        Node existingNode = nodeRepository.findByNodeIdAndProject_ProjectId(addNodeId, projectId);
                        if (existingNode == null) {
                            Node node = new Node();
                            node.setNodeId(addNodeId);
                            node.setName((String) nodeData.get("name"));
                            Project project = projectRepository.findByProjectId(projectId);
                            if (project != null) {
                                node.setProject(project);
                            }
                            nodeRepository.save(node);
                        }
                        return true;
                    }
                    break;
                case "UPDATE_NODE":
                    // 重新修改节点名称
                    String updateNodeId = (String) operationData.get("nodeId");
                    String newName = (String) operationData.get("newName");
                    if (updateNodeId != null && newName != null) {
                        Node node = nodeRepository.findByNodeIdAndProject_ProjectId(updateNodeId, projectId);
                        if (node != null) {
                            node.setName(newName);
                            nodeRepository.save(node);
                        }
                        return true;
                    }
                    break;
                case "DELETE_RELATION":
                    // 重新删除关系
                    String sourceId = (String) operationData.get("sourceId");
                    String targetId = (String) operationData.get("targetId");
                    String relation = (String) operationData.get("relation");
                    if (sourceId != null && targetId != null && relation != null) {
                        List<Edge> edges = edgeRepository.findBySourceIdAndTargetIdAndRelationAndProject_ProjectId(
                                Long.parseLong(sourceId), Long.parseLong(targetId), relation, projectId);
                        for (Edge edge : edges) {
                            edgeRepository.delete(edge);
                        }
                        return true;
                    }
                    break;
                case "ADD_RELATION":
                    // 重新添加关系
                    Map<String, Object> edgeData = (Map<String, Object>) operationData.get("edge");
                    if (edgeData != null) {
                        Edge edge = new Edge();
                        edge.setSourceId(Long.parseLong((String) edgeData.get("sourceId")));
                        edge.setTargetId(Long.parseLong((String) edgeData.get("targetId")));
                        edge.setRelation((String) edgeData.get("relation"));
                        Project project = projectRepository.findByProjectId(projectId);
                        if (project != null) {
                            edge.setProject(project);
                        }
                        edgeRepository.save(edge);
                        return true;
                    }
                    break;
                case "UPDATE_RELATION":
                    // 重新修改关系名称
                    String edgeId = (String) operationData.get("edgeId");
                    String newRelation = (String) operationData.get("newRelation");
                    String updateSourceId = (String) operationData.get("sourceId");
                    String updateTargetId = (String) operationData.get("targetId");
                    if (edgeId != null && newRelation != null && updateSourceId != null && updateTargetId != null) {
                        List<Edge> edges = edgeRepository.findBySourceIdAndTargetIdAndProject_ProjectId(
                                Long.parseLong(updateSourceId), Long.parseLong(updateTargetId), projectId);
                        for (Edge edge : edges) {
                            edge.setRelation(newRelation);
                            edgeRepository.save(edge);
                        }
                        return true;
                    }
                    break;
                case "UPDATE_PROJECT":
                    // 重新修改项目名称和描述
                    String updateProjectId = (String) operationData.get("projectId");
                    String newProjectName = (String) operationData.get("newName");
                    String newProjectDescription = (String) operationData.get("newDescription");
                    if (updateProjectId != null && newProjectName != null) {
                        Project project = projectRepository.findByProjectId(updateProjectId);
                        if (project != null) {
                            project.setName(newProjectName);
                            project.setDescription(newProjectDescription);
                            projectRepository.save(project);
                        }
                        return true;
                    }
                    break;
            }
            return false;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * 清空操作历史
     * @param projectId 项目ID
     */
    public void clearHistory(String projectId) {
        // 清空数据库中的操作历史
        operationHistoryRepository.deleteByProjectId(projectId);

        // 清空Redis中的操作历史
        String historyKey = CacheKeyManager.getOperationHistoryKey(projectId);
        String redoKey = CacheKeyManager.getOperationRedoKey(projectId);
        redisService.delete(historyKey);
        redisService.delete(redoKey);

        log.info("清空操作历史：项目ID={}", projectId);
    }
}