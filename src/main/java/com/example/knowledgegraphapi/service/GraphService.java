package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.entity.Node;
import com.example.knowledgegraphapi.entity.Edge;
import com.example.knowledgegraphapi.entity.Project;
import com.example.knowledgegraphapi.repository.NodeRepository;
import com.example.knowledgegraphapi.repository.EdgeRepository;
import com.example.knowledgegraphapi.repository.ProjectRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.knowledgegraphapi.service.RedisService;
import java.util.concurrent.TimeUnit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class GraphService {

    @Autowired
    private LevelCalculator levelCalculator;

    @Autowired
    private Environment env;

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
    private OperationService operationService;

    // 内存中存储节点和边，按项目ID区分
    private final Map<String, List<Map<String, Object>>> projectNodes = new HashMap<>();
    private final Map<String, List<Map<String, Object>>> projectEdges = new HashMap<>();
    private final Map<String, AtomicLong> nodeIdGenerators = new HashMap<>();
    private final Map<String, AtomicLong> edgeIdGenerators = new HashMap<>();
    
    // Redis缓存键前缀
    private static final String GRAPH_DATA_PREFIX = "graph:data:";
    private static final String NODE_CACHE_PREFIX = "graph:node:";
    private static final String EDGE_CACHE_PREFIX = "graph:edge:";
    private static final String NODE_LIST_PREFIX = "graph:nodes:";
    private static final String EDGE_LIST_PREFIX = "graph:edges:";
    
    // Redis缓存过期时间（秒）
    private static final int CACHE_EXPIRY_SECONDS = 3600; // 1小时

    // 定义关系类型映射：英文关系 → 中文关系
    private static final Map<String, String> RELATION_MAPPING = new HashMap<>();
    static {
        RELATION_MAPPING.put("BELONGS_TO", "包含"); // 核心映射
        RELATION_MAPPING.put("EXTENDS", "继承");
        RELATION_MAPPING.put("DEPENDS_ON", "依赖");
    }

    // 初始化数据
    public GraphService() {
        // 不初始化默认数据，让用户手动创建节点和关系
    }

    // 获取项目的节点列表
    public List<Map<String, Object>> getProjectNodes(String projectId) {
        System.out.println("【GraphService】获取项目节点列表，项目ID：" + projectId);
        if (projectId == null || projectId.isEmpty()) {
            System.out.println("【GraphService】项目ID为空，返回空列表");
            return new ArrayList<>();
        }
        List<Map<String, Object>> nodes = projectNodes.get(projectId);
        if (nodes == null) {
            System.out.println("【GraphService】项目ID不存在，创建新的节点列表");
            nodes = new ArrayList<>();
            projectNodes.put(projectId, nodes);
        }
        System.out.println("【GraphService】项目节点数：" + nodes.size());
        return nodes;
    }

    // 获取项目的边列表
    private List<Map<String, Object>> getProjectEdges(String projectId) {
        System.out.println("【GraphService】获取项目边列表，项目ID：" + projectId);
        if (projectId == null || projectId.isEmpty()) {
            System.out.println("【GraphService】项目ID为空，返回空列表");
            return new ArrayList<>();
        }
        List<Map<String, Object>> edges = projectEdges.get(projectId);
        if (edges == null) {
            System.out.println("【GraphService】项目ID不存在，创建新的边列表");
            edges = new ArrayList<>();
            projectEdges.put(projectId, edges);
        }
        System.out.println("【GraphService】项目边数：" + edges.size());
        return edges;
    }

    // 获取项目的节点ID生成器
    private AtomicLong getNodeIdGenerator(String projectId) {
        if (projectId == null || projectId.isEmpty()) {
            return new AtomicLong(0);
        }
        return nodeIdGenerators.computeIfAbsent(projectId, k -> {
            // 从数据库中获取最大的nodeId，然后从这个值开始递增
            long maxNodeId = 0;
            List<Node> nodes = nodeRepository.findAll();
            for (Node node : nodes) {
                if (node.getProject() != null && node.getProject().getProjectId().equals(projectId)) {
                    try {
                        long nodeId = Long.parseLong(node.getNodeId());
                        if (nodeId > maxNodeId) {
                            maxNodeId = nodeId;
                        }
                    } catch (NumberFormatException e) {
                        // 忽略非数字格式的nodeId
                    }
                }
            }
            return new AtomicLong(maxNodeId);
        });
    }

    // 获取项目的边ID生成器
    private AtomicLong getEdgeIdGenerator(String projectId) {
        if (projectId == null || projectId.isEmpty()) {
            return new AtomicLong(0);
        }
        return edgeIdGenerators.computeIfAbsent(projectId, k -> new AtomicLong(0));
    }

    /**
     * 根据项目ID获取图谱数据
     * @param projectId 项目ID
     * @return 包含nodes和edges的图谱数据
     */
    public Map<String, List<Map<String, Object>>> getGraphData(String projectId) {
        Map<String, List<Map<String, Object>>> result = new HashMap<>();
        List<Map<String, Object>> nodes = new ArrayList<>();
        List<Map<String, Object>> edges = new ArrayList<>();

        System.out.println("【GraphService】开始获取图谱数据，项目ID：" + projectId);

        // 每次都从数据库加载数据，确保数据一致性
        System.out.println("【GraphService】从数据库加载数据，项目ID：" + projectId);
        loadDataFromDatabase(projectId);
        
        // 获取内存数据
        List<Map<String, Object>> projectNodesList = getProjectNodes(projectId);
        List<Map<String, Object>> projectEdgesList = getProjectEdges(projectId);

        // 填充返回数据
        nodes.addAll(projectNodesList);
        edges.addAll(projectEdgesList);

        // 关键：无论是否有数据，都调用层级计算
        System.out.println("【GraphService】准备计算层级，节点数：" + nodes.size() + "，边数：" + edges.size());
        levelCalculator.calculateLevels(nodes, edges);
        System.out.println("【GraphService】层级计算完成");

        result.put("nodes", nodes);
        result.put("edges", edges);
        System.out.println("【GraphService】返回图谱数据，节点数：" + nodes.size() + "，边数：" + edges.size());
        
        // 清除旧的缓存，确保下次获取时重新加载
        String cacheKey = GRAPH_DATA_PREFIX + projectId;
        redisService.delete(cacheKey);
        System.out.println("【GraphService】清除旧的Redis缓存，项目ID：" + projectId);
        
        return result;
    }
    
    /**
     * 从数据库加载项目数据到内存
     * @param projectId 项目ID
     */
    private void loadDataFromDatabase(String projectId) {
        try {
            System.out.println("【GraphService】开始从数据库加载数据，项目ID：" + projectId);
            
            // 查找项目
            Project project = projectRepository.findByProjectId(projectId);
            if (project == null) {
                System.out.println("【GraphService】项目不存在，项目ID：" + projectId);
                return;
            }
            
            // 加载节点
            List<Node> dbNodes = nodeRepository.findAll();
            List<Map<String, Object>> nodes = new ArrayList<>();
            // 收集所有已加载节点的ID，用于验证边的有效性
            List<String> nodeIds = new ArrayList<>();
            
            // 统计当前项目的节点数
            int nodeCount = 0;
            
            for (Node node : dbNodes) {
                // 只加载属于当前项目的节点
                if (node.getProject() != null && node.getProject().getProjectId().equals(projectId)) {
                    nodeCount++;
                    Map<String, Object> nodeMap = new HashMap<>();
                    // 使用nodeId字段作为节点ID，与edges表中的sourceId和targetId匹配
                    String nodeId = node.getNodeId();
                    if (nodeId != null) {
                        nodeMap.put("id", nodeId);
                        nodeMap.put("name", node.getName());
                        nodeMap.put("level", 0); // 初始化为0，后续由层级计算重新设置
                        nodes.add(nodeMap);
                        nodeIds.add(nodeId);
                        System.out.println("【GraphService】加载节点：nodeId=" + nodeId + "，名称=" + node.getName());
                    } else {
                        System.out.println("【GraphService】跳过nodeId为null的节点：名称=" + node.getName());
                    }
                }
            }
            
            // 更新项目的节点计数
            if (project.getNodeCount() != nodeCount) {
                project.setNodeCount(nodeCount);
                projectRepository.save(project);
                System.out.println("【GraphService】更新项目节点计数：项目ID=" + projectId + "，节点数=" + nodeCount);
            }
            
            // 加载边
            List<Edge> dbEdges = edgeRepository.findAll();
            List<Map<String, Object>> edgeList = new ArrayList<>();
            
            for (Edge edge : dbEdges) {
                // 加载属于当前项目的边，或者project_id为null的边（兼容旧数据）
                boolean isProjectMatch = (edge.getProject() != null && edge.getProject().getProjectId().equals(projectId)) || 
                                        edge.getProject() == null;
                
                if (isProjectMatch) {
                    // 确保source和target使用字符串格式，与节点的nodeId保持一致
                    String sourceId = String.valueOf(edge.getSourceId());
                    String targetId = String.valueOf(edge.getTargetId());
                    
                    // 验证源节点和目标节点是否存在于已加载的节点中
                    if (nodeIds.contains(sourceId) && nodeIds.contains(targetId)) {
                        Map<String, Object> edgeMap = new HashMap<>();
                        // 调换source和target，实现箭头从目标节点指向源节点
                        edgeMap.put("id", "edge-" + targetId + "-" + sourceId + "-" + edge.getRelation());
                        edgeMap.put("source", targetId);
                        edgeMap.put("target", sourceId);
                        edgeMap.put("relation", edge.getRelation());
                        edgeList.add(edgeMap);
                        System.out.println("【GraphService】加载边：源节点=" + targetId + "，目标节点=" + sourceId + "，关系=" + edge.getRelation());
                    } else {
                        // 跳过无效的边（源节点或目标节点不存在）
                        System.out.println("【GraphService】跳过无效边：源节点=" + sourceId + "，目标节点=" + targetId + "，关系=" + edge.getRelation() + "（节点不存在）");
                    }
                }
            }
            
            // 更新内存数据
            projectNodes.put(projectId, nodes);
            projectEdges.put(projectId, edgeList);
            
            // 缓存到Redis并设置过期时间
            String graphDataKey = GRAPH_DATA_PREFIX + projectId;
            String nodeListKey = NODE_LIST_PREFIX + projectId;
            String edgeListKey = EDGE_LIST_PREFIX + projectId;
            
            Map<String, Object> graphData = new HashMap<>();
            graphData.put("nodes", nodes);
            graphData.put("edges", edgeList);
            
            redisService.set(graphDataKey, graphData);
            redisService.set(nodeListKey, nodes);
            redisService.set(edgeListKey, edgeList);
            
            // 设置过期时间
            redisService.setExpire(graphDataKey, CACHE_EXPIRY_SECONDS);
            redisService.setExpire(nodeListKey, CACHE_EXPIRY_SECONDS);
            redisService.setExpire(edgeListKey, CACHE_EXPIRY_SECONDS);
            
            System.out.println("【GraphService】从数据库加载完成，项目ID：" + projectId + "，节点数：" + nodes.size() + "，边数：" + edgeList.size());
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】从数据库加载数据失败：" + e.getMessage());
        }
    }

    // 重载方法，保持向后兼容
    public Map<String, List<Map<String, Object>>> getGraphData() {
        System.out.println("【GraphService】调用无参getGraphData方法");
        return getGraphData(null);
    }

    /**
     * 检查节点名称是否已存在
     */
    public boolean isNodeNameExists(String name, String projectId) {
        // 检查内存中的节点
        List<Map<String, Object>> nodes = getProjectNodes(projectId);
        if (nodes.stream().anyMatch(node -> node.get("name").equals(name))) {
            return true;
        }
        
        // 检查数据库中的节点
        List<Node> dbNodes = nodeRepository.findAll();
        for (Node node : dbNodes) {
            if (node.getName().equals(name) && node.getProject() != null && node.getProject().getProjectId().equals(projectId)) {
                return true;
            }
        }
        
        return false;
    }

    /**
     * 添加节点到内存中
     */
    @Transactional
    public String addNodeToMockData(String name, String projectId) {
        // 检查节点名称是否已存在
        if (isNodeNameExists(name, projectId)) {
            System.out.println("【GraphService】节点名称已存在：项目ID=" + projectId + "，名称=" + name);
            return null;
        }

        try {
            AtomicLong generator = getNodeIdGenerator(projectId);
            String nodeId = String.valueOf(generator.incrementAndGet());
            
            // 保存到数据库
            Node newNode = new Node();
            newNode.setId(Long.parseLong(nodeId));
            newNode.setNodeId(nodeId); // 设置nodeId字段
            newNode.setName(name);
            newNode.setLevel(0);
            // 设置项目关联
            if (projectId != null && !projectId.isEmpty()) {
                Project project = projectRepository.findByProjectId(projectId);
                if (project != null) {
                    newNode.setProject(project);
                    // 更新项目的节点计数
                    project.setNodeCount(project.getNodeCount() + 1);
                    projectRepository.save(project);
                }
            }
            nodeRepository.save(newNode);
            System.out.println("【GraphService】节点保存到数据库：ID=" + nodeId + "，nodeId=" + nodeId + "，名称=" + name);
            
            // 记录操作历史
            if (projectId != null && !projectId.isEmpty()) {
                Map<String, Object> operationData = new HashMap<>();
                operationData.put("operationType", "ADD_NODE");
                operationData.put("nodeId", nodeId);
                Map<String, Object> nodeData = new HashMap<>();
                nodeData.put("nodeId", nodeId);
                nodeData.put("name", name);
                operationData.put("node", nodeData);
                operationService.recordOperation(projectId, "ADD_NODE", operationData);
            }
            
            // 添加到内存
            Map<String, Object> node = new HashMap<>();
            node.put("id", nodeId);
            node.put("name", name);
            node.put("level", 0);
            getProjectNodes(projectId).add(node);
            System.out.println("【GraphService】添加节点：项目ID=" + projectId + "，ID=" + nodeId + "，名称=" + name);
            
            // 清除相关Redis缓存
            List<String> cacheKeys = new ArrayList<>();
            cacheKeys.add(GRAPH_DATA_PREFIX + projectId);
            cacheKeys.add(NODE_LIST_PREFIX + projectId);
            redisService.delete(cacheKeys);
            System.out.println("【GraphService】清除Redis缓存，项目ID：" + projectId);
            
            return nodeId;
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】添加节点失败：" + e.getMessage());
            // 回滚内存中的操作
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】回滚内存数据，重新从数据库加载：项目ID=" + projectId);
            return null;
        }
    }

    /**
     * 添加边到内存中
     */
    @Transactional
    public void addEdgeToMockData(String sourceId, String targetId, String relation, String projectId) {
        // 检查源节点和目标节点是否存在
        boolean sourceExists = false;
        boolean targetExists = false;
        List<Map<String, Object>> nodes = getProjectNodes(projectId);
        
        for (Map<String, Object> node : nodes) {
            if (node.get("id").equals(sourceId)) {
                sourceExists = true;
            }
            if (node.get("id").equals(targetId)) {
                targetExists = true;
            }
            if (sourceExists && targetExists) {
                break;
            }
        }
        
        if (!sourceExists || !targetExists) {
            System.out.println("【GraphService】节点不存在，尝试从数据库加载数据：项目ID=" + projectId);
            // 从数据库加载数据，确保内存数据与数据库同步
            loadDataFromDatabase(projectId);
            // 重新检查节点是否存在
            sourceExists = false;
            targetExists = false;
            nodes = getProjectNodes(projectId);
            for (Map<String, Object> node : nodes) {
                if (node.get("id").equals(sourceId)) {
                    sourceExists = true;
                }
                if (node.get("id").equals(targetId)) {
                    targetExists = true;
                }
                if (sourceExists && targetExists) {
                    break;
                }
            }
            
            if (!sourceExists) {
                System.out.println("【GraphService】源节点不存在：项目ID=" + projectId + "，ID=" + sourceId);
                return;
            }
            
            if (!targetExists) {
                System.out.println("【GraphService】目标节点不存在：项目ID=" + projectId + "，ID=" + targetId);
                return;
            }
        }
        
        try {
            // 检查关系是否已存在（考虑项目ID）
            List<Edge> existingEdges = edgeRepository.findBySourceIdAndTargetIdAndRelationAndProject_ProjectId(
                Long.parseLong(targetId), Long.parseLong(sourceId), relation, projectId);
            if (!existingEdges.isEmpty()) {
                System.out.println("【GraphService】关系已存在：源节点=" + targetId + "，目标节点=" + sourceId + "，关系=" + relation);
                return;
            }
            
            // 保存到数据库
            Edge newEdge = new Edge();
            newEdge.setSourceId(Long.parseLong(targetId));
            newEdge.setTargetId(Long.parseLong(sourceId));
            newEdge.setRelation(relation);
            // 设置项目关联
            if (projectId != null && !projectId.isEmpty()) {
                System.out.println("【GraphService】尝试查找项目，项目ID：" + projectId);
                Project project = projectRepository.findByProjectId(projectId);
                if (project != null) {
                    System.out.println("【GraphService】找到项目：" + project.getName() + "，ID：" + project.getProjectId());
                    newEdge.setProject(project);
                } else {
                    System.out.println("【GraphService】未找到项目，项目ID：" + projectId);
                }
            } else {
                System.out.println("【GraphService】项目ID为null或空，不设置项目关联");
            }
            edgeRepository.save(newEdge);
            System.out.println("【GraphService】边保存到数据库：源节点=" + targetId + "，目标节点=" + sourceId + "，关系=" + relation);
            
            // 记录操作历史
            if (projectId != null && !projectId.isEmpty()) {
                Map<String, Object> operationData = new HashMap<>();
                operationData.put("operationType", "ADD_RELATION");
                operationData.put("sourceId", targetId);
                operationData.put("targetId", sourceId);
                operationData.put("relation", relation);
                Map<String, Object> edgeData = new HashMap<>();
                edgeData.put("sourceId", targetId);
                edgeData.put("targetId", sourceId);
                edgeData.put("relation", relation);
                operationData.put("edge", edgeData);
                operationService.recordOperation(projectId, "ADD_RELATION", operationData);
            }
            
            // 使用与前端相同的关系ID格式：edge-projectId-sourceId-targetId-relation
            // 调换source和target，实现箭头从目标节点指向源节点
            String edgeId = "edge-" + projectId + "-" + targetId + "-" + sourceId + "-" + relation;
            Map<String, Object> edge = new HashMap<>();
            edge.put("id", edgeId);
            edge.put("source", targetId);
            edge.put("target", sourceId);
            edge.put("relation", relation);
            getProjectEdges(projectId).add(edge);
            System.out.println("【GraphService】添加边：项目ID=" + projectId + "，ID=" + edgeId + "，源节点=" + targetId + "，目标节点=" + sourceId + "，关系=" + relation);
            
            // 清除相关Redis缓存
            List<String> cacheKeys = new ArrayList<>();
            cacheKeys.add(GRAPH_DATA_PREFIX + projectId);
            cacheKeys.add(EDGE_LIST_PREFIX + projectId);
            redisService.delete(cacheKeys);
            System.out.println("【GraphService】清除Redis缓存，项目ID：" + projectId);
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】添加边失败：" + e.getMessage());
            // 回滚内存中的操作
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】回滚内存数据，重新从数据库加载：项目ID=" + projectId);
        }
    }

    /**
     * 从内存中删除节点
     */
    @Transactional
    public void deleteNodeFromMockData(String id, String projectId) {
        // 先从数据库删除节点和相关的边
        try {
            // 先获取节点，用于更新项目的节点计数
            Node node;
            if (projectId != null && !projectId.isEmpty()) {
                node = nodeRepository.findByNodeIdAndProject_ProjectId(id, projectId);
            } else {
                node = nodeRepository.findByNodeId(id);
            }
            if (node != null) {
                System.out.println("【GraphService】找到要删除的节点：ID=" + id + "，名称=" + node.getName());
                
                // 记录与该节点相关的所有关系
                List<Map<String, Object>> relations = new ArrayList<>();
                List<Edge> edges = edgeRepository.findAll();
                for (Edge edge : edges) {
                    boolean isProjectMatch = (edge.getProject() != null && edge.getProject().getProjectId().equals(projectId)) || 
                                            edge.getProject() == null;
                    
                    if (isProjectMatch && (edge.getSourceId().toString().equals(id) || edge.getTargetId().toString().equals(id))) {
                        Map<String, Object> relationData = new HashMap<>();
                        relationData.put("sourceId", edge.getSourceId().toString());
                        relationData.put("targetId", edge.getTargetId().toString());
                        relationData.put("relation", edge.getRelation());
                        relations.add(relationData);
                    }
                }
                
                // 记录操作历史
                if (projectId != null && !projectId.isEmpty()) {
                    Map<String, Object> operationData = new HashMap<>();
                    operationData.put("operationType", "DELETE_NODE");
                    operationData.put("nodeId", id);
                    Map<String, Object> nodeData = new HashMap<>();
                    nodeData.put("nodeId", node.getNodeId());
                    nodeData.put("name", node.getName());
                    operationData.put("node", nodeData);
                    operationData.put("relations", relations); // 添加关系信息
                    operationService.recordOperation(projectId, "DELETE_NODE", operationData);
                }
                
                if (node.getProject() != null) {
                    Project project = node.getProject();
                    // 更新项目的节点计数
                    if (project.getNodeCount() > 0) {
                        project.setNodeCount(project.getNodeCount() - 1);
                        projectRepository.save(project);
                    }
                }
            } else {
                System.out.println("【GraphService】未找到要删除的节点：ID=" + id);
            }
            
            // 先删除属于当前项目的相关边
            List<Edge> edges = edgeRepository.findAll();
            for (Edge edge : edges) {
                boolean isProjectMatch = (edge.getProject() != null && edge.getProject().getProjectId().equals(projectId)) || 
                                        edge.getProject() == null;
                
                if (isProjectMatch && (edge.getSourceId().toString().equals(id) || edge.getTargetId().toString().equals(id))) {
                    edgeRepository.delete(edge);
                    System.out.println("【GraphService】删除边：源节点=" + edge.getSourceId() + "，目标节点=" + edge.getTargetId() + "，关系=" + edge.getRelation());
                }
            }
            
            // 再删除节点
            if (projectId != null && !projectId.isEmpty()) {
                nodeRepository.deleteByNodeIdAndProject_ProjectId(id, projectId);
                System.out.println("【GraphService】节点从数据库删除：ID=" + id + "，项目ID=" + projectId);
            } else {
                nodeRepository.deleteByNodeId(id);
                System.out.println("【GraphService】节点从数据库删除：ID=" + id);
            }
            
            // 重新从数据库加载数据到内存
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】重新加载数据到内存：项目ID=" + projectId);
            
            // 清除相关Redis缓存
            List<String> cacheKeys = new ArrayList<>();
            cacheKeys.add(GRAPH_DATA_PREFIX + projectId);
            cacheKeys.add(NODE_LIST_PREFIX + projectId);
            cacheKeys.add(EDGE_LIST_PREFIX + projectId);
            cacheKeys.add(NODE_CACHE_PREFIX + projectId + ":" + id);
            redisService.delete(cacheKeys);
            System.out.println("【GraphService】清除Redis缓存，项目ID：" + projectId);
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】删除节点失败：" + e.getMessage());
            // 回滚内存中的操作
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】回滚内存数据，重新从数据库加载：项目ID=" + projectId);
        }
    }
    
    /**
     * 从内存中修改节点
     */
    @Transactional
    public void updateNodeFromMockData(String id, String name, String projectId) {
        // 先从数据库修改节点
        try {
            // 先获取节点
            Node node;
            if (projectId != null && !projectId.isEmpty()) {
                node = nodeRepository.findByNodeIdAndProject_ProjectId(id, projectId);
            } else {
                node = nodeRepository.findByNodeId(id);
            }
            if (node != null) {
                // 记录修改前的节点信息
                String oldName = node.getName();
                
                // 修改节点名称
                node.setName(name);
                nodeRepository.save(node);
                System.out.println("【GraphService】节点从数据库修改：ID=" + id + "，旧名称=" + oldName + "，新名称=" + name);
                
                // 记录操作历史
                if (projectId != null && !projectId.isEmpty()) {
                    Map<String, Object> operationData = new HashMap<>();
                    operationData.put("operationType", "UPDATE_NODE");
                    operationData.put("nodeId", id);
                    operationData.put("oldName", oldName);
                    operationData.put("newName", name);
                    operationService.recordOperation(projectId, "UPDATE_NODE", operationData);
                }
            }
            
            // 重新从数据库加载数据到内存
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】重新加载数据到内存：项目ID=" + projectId);
            
            // 清除相关Redis缓存
            List<String> cacheKeys = new ArrayList<>();
            cacheKeys.add(GRAPH_DATA_PREFIX + projectId);
            cacheKeys.add(NODE_LIST_PREFIX + projectId);
            cacheKeys.add(NODE_CACHE_PREFIX + projectId + ":" + id);
            redisService.delete(cacheKeys);
            System.out.println("【GraphService】清除Redis缓存，项目ID：" + projectId);
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】修改节点失败：" + e.getMessage());
            // 回滚内存中的操作
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】回滚内存数据，重新从数据库加载：项目ID=" + projectId);
        }
    }

    /**
     * 清除项目的所有缓存
     * @param projectId 项目ID
     */
    public void clearCache(String projectId) {
        List<String> cacheKeys = new ArrayList<>();
        cacheKeys.add(GRAPH_DATA_PREFIX + projectId);
        cacheKeys.add(NODE_LIST_PREFIX + projectId);
        cacheKeys.add(EDGE_LIST_PREFIX + projectId);
        redisService.delete(cacheKeys);
        System.out.println("【GraphService】清除项目所有缓存，项目ID：" + projectId);
    }

    /**
     * 修改关系
     * @param edgeId 关系ID
     * @param newRelation 新的关系名称
     * @param projectId 项目ID
     */
    @Transactional
    public void updateEdgeFromMockData(String edgeId, String newRelation, String projectId) {
        try {
            // 提取源节点和目标节点ID
            String[] parts = edgeId.split("-");
            if (parts.length >= 5) {
                try {
                    // 新的关系ID格式：edge-projectId-sourceId-targetId-relation
                    String edgeProjectId = parts[1];
                    String sourceId = parts[2];
                    String targetId = parts[3];
                    String oldRelation = parts[4];
                    
                    // 确保项目ID匹配
                    if (!edgeProjectId.equals(projectId)) {
                        System.out.println("【GraphService】项目ID不匹配：关系项目ID=" + edgeProjectId + "，当前项目ID=" + projectId);
                        return;
                    }
                    
                    // 修改数据库中的边
                    List<Edge> edgesToUpdate;
                    if (projectId != null && !projectId.isEmpty()) {
                        edgesToUpdate = edgeRepository.findByProject_ProjectId(projectId);
                    } else {
                        edgesToUpdate = edgeRepository.findAll();
                    }
                    
                    for (Edge edge : edgesToUpdate) {
                        if ((edge.getSourceId().toString().equals(sourceId) && edge.getTargetId().toString().equals(targetId)) || 
                            (edge.getSourceId().toString().equals(targetId) && edge.getTargetId().toString().equals(sourceId)) &&
                            edge.getRelation().equals(oldRelation)) {
                            // 记录修改前的关系信息
                            String oldRel = edge.getRelation();
                            
                            // 修改关系
                            edge.setRelation(newRelation);
                            edgeRepository.save(edge);
                            System.out.println("【GraphService】从数据库修改边：源节点=" + edge.getSourceId() + "，目标节点=" + edge.getTargetId() + "，旧关系=" + oldRel + "，新关系=" + newRelation);
                            
                            // 记录操作历史
                            if (projectId != null && !projectId.isEmpty()) {
                                Map<String, Object> operationData = new HashMap<>();
                                operationData.put("operationType", "UPDATE_RELATION");
                                operationData.put("edgeId", edgeId);
                                operationData.put("sourceId", edge.getSourceId().toString());
                                operationData.put("targetId", edge.getTargetId().toString());
                                operationData.put("oldRelation", oldRel);
                                operationData.put("newRelation", newRelation);
                                operationService.recordOperation(projectId, "UPDATE_RELATION", operationData);
                            }
                            break;
                        }
                    }
                } catch (NumberFormatException e) {
                    e.printStackTrace();
                    System.out.println("【GraphService】解析边ID失败：" + edgeId);
                }
            }
            
            // 重新从数据库加载数据到内存
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】重新加载数据到内存：项目ID=" + projectId);
            
            // 清除相关Redis缓存
            List<String> cacheKeys = new ArrayList<>();
            cacheKeys.add(GRAPH_DATA_PREFIX + projectId);
            cacheKeys.add(EDGE_LIST_PREFIX + projectId);
            redisService.delete(cacheKeys);
            System.out.println("【GraphService】清除Redis缓存，项目ID：" + projectId);
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】修改边失败：" + e.getMessage());
            // 回滚内存中的操作
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】回滚内存数据，重新从数据库加载：项目ID=" + projectId);
        }
    }

    /**
     * 从内存中删除边
     */
    @Transactional
    public void deleteEdgeFromMockData(String id, String projectId) {
        try {
            // 从内存中删除
            List<Map<String, Object>> edges = getProjectEdges(projectId);
            boolean removed = edges.removeIf(edge -> edge.get("id").equals(id));
            if (removed) {
                System.out.println("【GraphService】从内存中删除边：ID=" + id);
            } else {
                System.out.println("【GraphService】未找到边：ID=" + id);
            }
            
            // 从数据库中删除
            // 提取源节点和目标节点ID
            String[] parts = id.split("-");
            if (parts.length >= 5) {
                try {
                    // 新的关系ID格式：edge-projectId-sourceId-targetId-relation
                    String edgeProjectId = parts[1];
                    String sourceId = parts[2];
                    String targetId = parts[3];
                    String relation = parts[4];
                    
                    // 确保项目ID匹配
                    if (!edgeProjectId.equals(projectId)) {
                        System.out.println("【GraphService】项目ID不匹配：关系项目ID=" + edgeProjectId + "，当前项目ID=" + projectId);
                        return;
                    }
                    
                    // 删除数据库中的边
                    List<Edge> edgesToDelete;
                    if (projectId != null && !projectId.isEmpty()) {
                        edgesToDelete = edgeRepository.findByProject_ProjectId(projectId);
                    } else {
                        edgesToDelete = edgeRepository.findAll();
                    }
                    
                    for (Edge edge : edgesToDelete) {
                        if ((edge.getSourceId().toString().equals(sourceId) && edge.getTargetId().toString().equals(targetId)) || 
                            (edge.getSourceId().toString().equals(targetId) && edge.getTargetId().toString().equals(sourceId)) &&
                            edge.getRelation().equals(relation)) {
                            // 记录操作历史
                            if (projectId != null && !projectId.isEmpty()) {
                                Map<String, Object> operationData = new HashMap<>();
                                operationData.put("operationType", "DELETE_RELATION");
                                operationData.put("sourceId", edge.getSourceId().toString());
                                operationData.put("targetId", edge.getTargetId().toString());
                                operationData.put("relation", edge.getRelation());
                                Map<String, Object> edgeData = new HashMap<>();
                                edgeData.put("sourceId", edge.getSourceId().toString());
                                edgeData.put("targetId", edge.getTargetId().toString());
                                edgeData.put("relation", edge.getRelation());
                                operationData.put("edge", edgeData);
                                operationService.recordOperation(projectId, "DELETE_RELATION", operationData);
                            }
                            edgeRepository.delete(edge);
                            System.out.println("【GraphService】从数据库删除边：源节点=" + edge.getSourceId() + "，目标节点=" + edge.getTargetId() + "，关系=" + edge.getRelation());
                            break;
                        }
                    }
                } catch (NumberFormatException e) {
                    e.printStackTrace();
                    System.out.println("【GraphService】解析边ID失败：" + id);
                }
            }
            
            // 重新从数据库加载数据到内存
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】重新加载数据到内存：项目ID=" + projectId);
            
            // 清除相关Redis缓存
            List<String> cacheKeys = new ArrayList<>();
            cacheKeys.add(GRAPH_DATA_PREFIX + projectId);
            cacheKeys.add(EDGE_LIST_PREFIX + projectId);
            cacheKeys.add(EDGE_CACHE_PREFIX + projectId + ":" + id);
            redisService.delete(cacheKeys);
            System.out.println("【GraphService】清除Redis缓存，项目ID：" + projectId);
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】删除边失败：" + e.getMessage());
            // 回滚内存中的操作
            loadDataFromDatabase(projectId);
            System.out.println("【GraphService】回滚内存数据，重新从数据库加载：项目ID=" + projectId);
        }
    }
}