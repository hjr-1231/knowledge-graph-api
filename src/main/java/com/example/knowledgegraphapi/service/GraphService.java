package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.entity.Node;
import com.example.knowledgegraphapi.entity.Edge;
import com.example.knowledgegraphapi.entity.Project;
import com.example.knowledgegraphapi.repository.NodeRepository;
import com.example.knowledgegraphapi.repository.EdgeRepository;
import com.example.knowledgegraphapi.repository.ProjectRepository;
import com.github.benmanes.caffeine.cache.Cache;
import io.micrometer.core.instrument.Timer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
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

    @Autowired
    @Qualifier("graphLocalCache")
    private Cache<String, Object> localCache;

    @Autowired
    private MessageProducer messageProducer;

    @Autowired
    private NodeSearchService nodeSearchService;

    @Autowired
    private MetricsService metricsService;

    private final Map<String, List<Map<String, Object>>> projectNodes = new ConcurrentHashMap<>();
    private final Map<String, List<Map<String, Object>>> projectEdges = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> nodeIdGenerators = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> edgeIdGenerators = new ConcurrentHashMap<>();

    private static final Map<String, String> RELATION_MAPPING = new HashMap<>();
    static {
        RELATION_MAPPING.put("BELONGS_TO", "包含");
        RELATION_MAPPING.put("EXTENDS", "继承");
        RELATION_MAPPING.put("DEPENDS_ON", "依赖");
    }

    public GraphService() {
    }

    public void preheatCache(String projectId) {
        log.info("开始预热缓存，项目ID：{}", projectId);
        try {
            loadDataFromDatabase(projectId);
            log.info("缓存预热完成，项目ID：{}", projectId);
        } catch (Exception e) {
            log.error("缓存预热失败：{}", e.getMessage(), e);
        }
    }

    public List<Map<String, Object>> getProjectNodes(String projectId) {
        log.info("获取项目节点列表，项目ID：{}", projectId);
        if (projectId == null || projectId.isEmpty()) {
            log.warn("项目ID为空，返回空列表");
            return new ArrayList<>();
        }

        String cacheKey = CacheKeyManager.getNodeListKey(projectId);
        Object cachedData = redisService.get(cacheKey);
        if (cachedData != null) {
            try {
                List<Map<String, Object>> cachedNodes = (List<Map<String, Object>>) cachedData;
                log.info("从Redis缓存获取节点列表，项目ID：{}", projectId);
                return cachedNodes;
            } catch (Exception e) {
                log.warn("缓存解析失败，从内存获取：{}", e.getMessage());
            }
        }

        List<Map<String, Object>> nodes = projectNodes.get(projectId);
        if (nodes == null) {
            log.info("项目ID不存在，创建新的节点列表");
            nodes = new ArrayList<>();
            projectNodes.put(projectId, nodes);
        }
        log.info("项目节点数：{}", nodes.size());
        return nodes;
    }

    private List<Map<String, Object>> getProjectEdges(String projectId) {
        log.info("获取项目边列表，项目ID：{}", projectId);
        if (projectId == null || projectId.isEmpty()) {
            log.warn("项目ID为空，返回空列表");
            return new ArrayList<>();
        }

        String cacheKey = CacheKeyManager.getEdgeListKey(projectId);
        Object cachedData = redisService.get(cacheKey);
        if (cachedData != null) {
            try {
                List<Map<String, Object>> cachedEdges = (List<Map<String, Object>>) cachedData;
                log.info("从Redis缓存获取边列表，项目ID：{}", projectId);
                return cachedEdges;
            } catch (Exception e) {
                log.warn("缓存解析失败，从内存获取：{}", e.getMessage());
            }
        }

        List<Map<String, Object>> edges = projectEdges.get(projectId);
        if (edges == null) {
            log.info("项目ID不存在，创建新的边列表");
            edges = new ArrayList<>();
            projectEdges.put(projectId, edges);
        }
        log.info("项目边数：{}", edges.size());
        return edges;
    }

    private AtomicLong getNodeIdGenerator(String projectId) {
        if (projectId == null || projectId.isEmpty()) {
            return new AtomicLong(0);
        }
        return nodeIdGenerators.computeIfAbsent(projectId, k -> {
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
                    }
                }
            }
            return new AtomicLong(maxNodeId);
        });
    }

    private AtomicLong getEdgeIdGenerator(String projectId) {
        if (projectId == null || projectId.isEmpty()) {
            return new AtomicLong(0);
        }
        return edgeIdGenerators.computeIfAbsent(projectId, k -> new AtomicLong(0));
    }

    public Map<String, List<Map<String, Object>>> getGraphData(String projectId) {
        Timer.Sample sample = metricsService.startGraphDataLoadTimer();

        if (projectId == null || projectId.isEmpty()) {
            Map<String, List<Map<String, Object>>> result = getGraphDataFromMemory(projectId);
            metricsService.stopGraphDataLoadTimer(sample);
            return result;
        }

        Object local = localCache.getIfPresent(projectId);
        if (local != null) {
            System.out.println("【GraphService】本地缓存命中，项目ID：" + projectId);
            metricsService.stopGraphDataLoadTimer(sample);
            return (Map<String, List<Map<String, Object>>>) local;
        }

        String cacheKey = CacheKeyManager.getGraphDataKey(projectId);
        Object redis = redisService.get(cacheKey);
        if (redis != null) {
            System.out.println("【GraphService】Redis缓存命中，项目ID：" + projectId);
            localCache.put(projectId, redis);
            metricsService.stopGraphDataLoadTimer(sample);
            return (Map<String, List<Map<String, Object>>>) redis;
        }

        System.out.println("【GraphService】缓存未命中，从数据库加载，项目ID：" + projectId);
        Map<String, List<Map<String, Object>>> data = loadFromDatabase(projectId);

        if (data != null) {
            redisService.set(cacheKey, data);
            redisService.setExpire(cacheKey, CacheKeyManager.GRAPH_DATA_EXPIRY_SECONDS);
            localCache.put(projectId, data);
            System.out.println("【GraphService】数据已回填到Redis和本地缓存");
        }

        metricsService.stopGraphDataLoadTimer(sample);
        return data;
    }

    private Map<String, List<Map<String, Object>>> getGraphDataFromMemory(String projectId) {
        Map<String, List<Map<String, Object>>> result = new HashMap<>();
        List<Map<String, Object>> nodes = new ArrayList<>();
        List<Map<String, Object>> edges = new ArrayList<>();

        List<Map<String, Object>> projectNodesList = getProjectNodes(projectId);
        List<Map<String, Object>> projectEdgesList = getProjectEdges(projectId);

        nodes.addAll(projectNodesList);
        edges.addAll(projectEdgesList);

        levelCalculator.calculateLevels(nodes, edges);

        result.put("nodes", nodes);
        result.put("edges", edges);
        log.info("返回图谱数据，节点数：{}，边数：{}", nodes.size(), edges.size());

        return result;
    }

    private Map<String, List<Map<String, Object>>> loadFromDatabase(String projectId) {
        Map<String, List<Map<String, Object>>> result = new HashMap<>();
        List<Map<String, Object>> nodes = new ArrayList<>();
        List<Map<String, Object>> edges = new ArrayList<>();

        loadDataFromDatabase(projectId);

        List<Map<String, Object>> projectNodesList = getProjectNodes(projectId);
        List<Map<String, Object>> projectEdgesList = getProjectEdges(projectId);

        nodes.addAll(projectNodesList);
        edges.addAll(projectEdgesList);

        levelCalculator.calculateLevels(nodes, edges);

        result.put("nodes", nodes);
        result.put("edges", edges);
        return result;
    }

    private void loadDataFromDatabase(String projectId) {
        try {
            log.info("开始从数据库加载数据，项目ID：{}", projectId);

            Project project = projectRepository.findByProjectId(projectId);
            if (project == null) {
                log.warn("项目不存在，项目ID：{}", projectId);
                return;
            }

            List<Map<String, Object>> nodes = loadNodes(projectId);
            List<String> nodeIds = extractNodeIds(nodes);

            updateProjectNodeCount(project, nodes.size());

            List<Map<String, Object>> edgeList = loadEdges(projectId, nodeIds);

            updateMemoryData(projectId, nodes, edgeList);

            cacheDataToRedis(projectId, nodes, edgeList);

            log.info("从数据库加载完成，项目ID：{}，节点数：{}，边数：{}", projectId, nodes.size(), edgeList.size());
        } catch (Exception e) {
            log.error("从数据库加载数据失败：{}", e.getMessage(), e);
        }
    }

    private List<Map<String, Object>> loadNodes(String projectId) {
        List<Node> dbNodes = nodeRepository.findByProject_ProjectId(projectId);
        List<Map<String, Object>> nodes = new ArrayList<>();

        for (Node node : dbNodes) {
            Map<String, Object> nodeMap = new HashMap<>();
            String nodeId = node.getNodeId();
            if (nodeId != null) {
                nodeMap.put("id", nodeId);
                nodeMap.put("name", node.getName());
                nodeMap.put("level", 0);
                nodes.add(nodeMap);
                log.debug("加载节点：nodeId={}，名称={}", nodeId, node.getName());
            } else {
                log.warn("跳过nodeId为null的节点：名称={}", node.getName());
            }
        }

        return nodes;
    }

    private List<String> extractNodeIds(List<Map<String, Object>> nodes) {
        List<String> nodeIds = new ArrayList<>();
        for (Map<String, Object> node : nodes) {
            String nodeId = (String) node.get("id");
            if (nodeId != null) {
                nodeIds.add(nodeId);
            }
        }
        return nodeIds;
    }

    private void updateProjectNodeCount(Project project, int nodeCount) {
        if (project.getNodeCount() != nodeCount) {
            project.setNodeCount(nodeCount);
            projectRepository.save(project);
            log.info("更新项目节点计数：项目ID={}，节点数={}", project.getProjectId(), nodeCount);
        }
    }

    private List<Map<String, Object>> loadEdges(String projectId, List<String> nodeIds) {
        List<Edge> dbEdges = edgeRepository.findByProject_ProjectId(projectId);
        List<Map<String, Object>> edgeList = new ArrayList<>();

        for (Edge edge : dbEdges) {
            String sourceId = String.valueOf(edge.getSourceId());
            String targetId = String.valueOf(edge.getTargetId());

            if (nodeIds.contains(sourceId) && nodeIds.contains(targetId)) {
                Map<String, Object> edgeMap = new HashMap<>();
                edgeMap.put("id", "edge-" + projectId + "-" + sourceId + "-" + targetId + "-" + edge.getRelation());
                edgeMap.put("source", sourceId);
                edgeMap.put("target", targetId);
                edgeMap.put("relation", edge.getRelation());
                edgeList.add(edgeMap);
                log.debug("加载边：源节点={}，目标节点={}，关系={}", sourceId, targetId, edge.getRelation());
            } else {
                log.warn("跳过无效边：源节点={}，目标节点={}，关系={}（节点不存在）", sourceId, targetId, edge.getRelation());
            }
        }

        return edgeList;
    }

    private void updateMemoryData(String projectId, List<Map<String, Object>> nodes, List<Map<String, Object>> edges) {
        projectNodes.put(projectId, nodes);
        projectEdges.put(projectId, edges);
    }

    private void cacheDataToRedis(String projectId, List<Map<String, Object>> nodes, List<Map<String, Object>> edges) {
        String graphDataKey = CacheKeyManager.getGraphDataKey(projectId);
        String nodeListKey = CacheKeyManager.getNodeListKey(projectId);
        String edgeListKey = CacheKeyManager.getEdgeListKey(projectId);

        Map<String, Object> graphData = new HashMap<>();
        graphData.put("nodes", nodes);
        graphData.put("edges", edges);

        redisService.set(graphDataKey, graphData);
        redisService.set(nodeListKey, nodes);
        redisService.set(edgeListKey, edges);

        redisService.setExpire(graphDataKey, CacheKeyManager.GRAPH_DATA_EXPIRY_SECONDS);
        redisService.setExpire(nodeListKey, CacheKeyManager.NODE_CACHE_EXPIRY_SECONDS);
        redisService.setExpire(edgeListKey, CacheKeyManager.EDGE_CACHE_EXPIRY_SECONDS);
    }

    public Map<String, List<Map<String, Object>>> getGraphData() {
        log.debug("调用无参getGraphData方法");
        return getGraphData(null);
    }

    public boolean isNodeNameExists(String name, String projectId) {
        List<Map<String, Object>> nodes = getProjectNodes(projectId);
        if (nodes.stream().anyMatch(node -> node.get("name").equals(name))) {
            return true;
        }

        List<Node> dbNodes = nodeRepository.findByProject_ProjectId(projectId);
        for (Node node : dbNodes) {
            if (node.getName().equals(name)) {
                return true;
            }
        }

        return false;
    }

    @Transactional
    public synchronized String addNodeToMockData(String name, String projectId) {
        if (isNodeNameExists(name, projectId)) {
            System.out.println("【GraphService】节点名称已存在：项目ID=" + projectId + "，名称=" + name);
            return null;
        }

        try {
            AtomicLong generator = getNodeIdGenerator(projectId);
            String nodeId = String.valueOf(generator.incrementAndGet());

            Node newNode = new Node();
            newNode.setId(Long.parseLong(nodeId));
            newNode.setNodeId(nodeId);
            newNode.setName(name);
            newNode.setLevel(0);

            if (projectId != null && !projectId.isEmpty()) {
                Project project = projectRepository.findByProjectId(projectId);
                if (project != null) {
                    newNode.setProject(project);
                    project.setNodeCount(project.getNodeCount() + 1);
                    projectRepository.save(project);
                }
            }
            nodeRepository.save(newNode);
            System.out.println("【GraphService】节点保存到数据库：ID=" + nodeId + "，名称=" + name);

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

            Map<String, Object> node = new HashMap<>();
            node.put("id", nodeId);
            node.put("name", name);
            node.put("level", 0);
            getProjectNodes(projectId).add(node);
            System.out.println("【GraphService】添加节点：项目ID=" + projectId + "，ID=" + nodeId + "，名称=" + name);

            messageProducer.sendCacheClear(projectId);

            nodeSearchService.syncNode(nodeId, name, projectId, 0);

            metricsService.recordNodeAdd();
            metricsService.setActiveNodeCount(getProjectNodes(projectId).size());

            return nodeId;
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】添加节点失败：" + e.getMessage());
            loadDataFromDatabase(projectId);
            return null;
        }
    }

    @Transactional
    public synchronized void addEdgeToMockData(String sourceId, String targetId, String relation, String projectId) {
        boolean sourceExists = false;
        boolean targetExists = false;
        List<Map<String, Object>> nodes = getProjectNodes(projectId);

        for (Map<String, Object> node : nodes) {
            if (node.get("id").equals(sourceId)) sourceExists = true;
            if (node.get("id").equals(targetId)) targetExists = true;
            if (sourceExists && targetExists) break;
        }

        if (!sourceExists || !targetExists) {
            System.out.println("【GraphService】节点不存在，尝试从数据库加载数据：项目ID=" + projectId);
            loadDataFromDatabase(projectId);

            sourceExists = false;
            targetExists = false;
            nodes = getProjectNodes(projectId);
            for (Map<String, Object> node : nodes) {
                if (node.get("id").equals(sourceId)) sourceExists = true;
                if (node.get("id").equals(targetId)) targetExists = true;
                if (sourceExists && targetExists) break;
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
            List<Edge> existingEdges = edgeRepository.findBySourceIdAndTargetIdAndRelationAndProject_ProjectId(
                    Long.parseLong(sourceId), Long.parseLong(targetId), relation, projectId);
            if (!existingEdges.isEmpty()) {
                System.out.println("【GraphService】关系已存在");
                return;
            }

            Edge newEdge = new Edge();
            newEdge.setSourceId(Long.parseLong(sourceId));
            newEdge.setTargetId(Long.parseLong(targetId));
            newEdge.setRelation(relation);

            if (projectId != null && !projectId.isEmpty()) {
                Project project = projectRepository.findByProjectId(projectId);
                if (project != null) {
                    newEdge.setProject(project);
                }
            }
            edgeRepository.save(newEdge);
            System.out.println("【GraphService】边保存到数据库");

            if (projectId != null && !projectId.isEmpty()) {
                Map<String, Object> operationData = new HashMap<>();
                operationData.put("operationType", "ADD_RELATION");
                operationData.put("sourceId", sourceId);
                operationData.put("targetId", targetId);
                operationData.put("relation", relation);
                Map<String, Object> edgeData = new HashMap<>();
                edgeData.put("sourceId", sourceId);
                edgeData.put("targetId", targetId);
                edgeData.put("relation", relation);
                operationData.put("edge", edgeData);
                operationService.recordOperation(projectId, "ADD_RELATION", operationData);
            }

            String edgeId = "edge-" + projectId + "-" + sourceId + "-" + targetId + "-" + relation;
            Map<String, Object> edge = new HashMap<>();
            edge.put("id", edgeId);
            edge.put("source", sourceId);
            edge.put("target", targetId);
            edge.put("relation", relation);
            getProjectEdges(projectId).add(edge);
            System.out.println("【GraphService】添加边：项目ID=" + projectId + "，ID=" + edgeId);

            messageProducer.sendCacheClear(projectId);

            metricsService.recordRelationAdd();
            metricsService.setActiveEdgeCount(getProjectEdges(projectId).size());
        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("【GraphService】添加边失败：" + e.getMessage());
            loadDataFromDatabase(projectId);
        }
    }

    @Transactional
    public synchronized void deleteNodeFromMockData(String id, String projectId) {
        try {
            Node node;
            if (projectId != null && !projectId.isEmpty()) {
                node = nodeRepository.findByNodeIdAndProject_ProjectId(id, projectId);
            } else {
                node = nodeRepository.findByNodeId(id);
            }

            if (node != null) {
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

                if (projectId != null && !projectId.isEmpty()) {
                    Map<String, Object> operationData = new HashMap<>();
                    operationData.put("operationType", "DELETE_NODE");
                    operationData.put("nodeId", id);
                    Map<String, Object> nodeData = new HashMap<>();
                    nodeData.put("nodeId", node.getNodeId());
                    nodeData.put("name", node.getName());
                    operationData.put("node", nodeData);
                    operationData.put("relations", relations);
                    operationService.recordOperation(projectId, "DELETE_NODE", operationData);
                }

                if (node.getProject() != null) {
                    Project project = node.getProject();
                    if (project.getNodeCount() > 0) {
                        project.setNodeCount(project.getNodeCount() - 1);
                        projectRepository.save(project);
                    }
                }
            }

            List<Edge> edges = edgeRepository.findAll();
            for (Edge edge : edges) {
                boolean isProjectMatch = (edge.getProject() != null && edge.getProject().getProjectId().equals(projectId)) ||
                        edge.getProject() == null;

                if (isProjectMatch && (edge.getSourceId().toString().equals(id) || edge.getTargetId().toString().equals(id))) {
                    edgeRepository.delete(edge);
                }
            }

            if (projectId != null && !projectId.isEmpty()) {
                nodeRepository.deleteByNodeIdAndProject_ProjectId(id, projectId);
            } else {
                nodeRepository.deleteByNodeId(id);
            }

            loadDataFromDatabase(projectId);
            messageProducer.sendCacheClear(projectId);

            metricsService.recordNodeDelete();
            metricsService.setActiveNodeCount(getProjectNodes(projectId).size());
        } catch (Exception e) {
            e.printStackTrace();
            loadDataFromDatabase(projectId);
        }

        nodeSearchService.deleteNode(id);
    }

    @Transactional
    public void updateNodeFromMockData(String id, String name, String projectId) {
        try {
            Node node;
            if (projectId != null && !projectId.isEmpty()) {
                node = nodeRepository.findByNodeIdAndProject_ProjectId(id, projectId);
            } else {
                node = nodeRepository.findByNodeId(id);
            }

            if (node != null) {
                String oldName = node.getName();
                node.setName(name);
                nodeRepository.save(node);

                if (projectId != null && !projectId.isEmpty()) {
                    Map<String, Object> operationData = new HashMap<>();
                    operationData.put("operationType", "UPDATE_NODE");
                    operationData.put("nodeId", id);
                    operationData.put("oldName", oldName);
                    operationData.put("newName", name);
                    operationService.recordOperation(projectId, "UPDATE_NODE", operationData);
                }

                nodeSearchService.syncNode(id, name, projectId, node.getLevel());

            }

            loadDataFromDatabase(projectId);
            messageProducer.sendCacheClear(projectId);

            metricsService.recordNodeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
            loadDataFromDatabase(projectId);
        }
    }

    @Transactional
    public void updateEdgeFromMockData(String edgeId, String newRelation, String projectId) {
        try {
            String[] parts = edgeId.split("-");
            if (parts.length >= 5) {
                String edgeProjectId = parts[1];
                String sourceId = parts[2];
                String targetId = parts[3];
                String oldRelation = parts[4];

                if (!edgeProjectId.equals(projectId)) {
                    return;
                }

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

                        String oldRel = edge.getRelation();
                        edge.setRelation(newRelation);
                        edgeRepository.save(edge);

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
            }

            loadDataFromDatabase(projectId);
            clearCache(projectId);
        } catch (Exception e) {
            e.printStackTrace();
            loadDataFromDatabase(projectId);
        }
    }

    @Transactional
    public synchronized void deleteEdgeFromMockData(String id, String projectId) {
        try {
            List<Map<String, Object>> edges = getProjectEdges(projectId);
            edges.removeIf(edge -> edge.get("id").equals(id));

            String[] parts = id.split("-");
            if (parts.length >= 5) {
                String edgeProjectId = parts[1];
                String sourceId = parts[2];
                String targetId = parts[3];
                String relation = parts[4];

                if (!edgeProjectId.equals(projectId)) {
                    return;
                }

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
                        break;
                    }
                }
            }

            loadDataFromDatabase(projectId);
            messageProducer.sendCacheClear(projectId);

            metricsService.recordRelationDelete();
            metricsService.setActiveEdgeCount(getProjectEdges(projectId).size());
        } catch (Exception e) {
            e.printStackTrace();
            loadDataFromDatabase(projectId);
        }
    }

    public void clearCache(String projectId) {
        localCache.invalidate(projectId);
        System.out.println("【GraphService】清除本地缓存，项目ID：" + projectId);

        List<String> cacheKeys = CacheKeyManager.getProjectCacheKeys(projectId);
        redisService.delete(cacheKeys);
        System.out.println("【GraphService】清除Redis缓存，项目ID：" + projectId);
    }

    public Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("localCacheHitRate", localCache.stats().hitRate());
        stats.put("localCacheSize", localCache.estimatedSize());
        stats.put("localCacheStats", localCache.stats().toString());
        return stats;
    }
}