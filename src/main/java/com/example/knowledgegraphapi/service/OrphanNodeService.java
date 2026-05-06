package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.entity.Node;
import com.example.knowledgegraphapi.entity.Project;
import com.example.knowledgegraphapi.repository.NodeRepository;
import com.example.knowledgegraphapi.repository.EdgeRepository;
import com.example.knowledgegraphapi.repository.ProjectRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class OrphanNodeService {

    @Autowired
    private NodeRepository nodeRepository;

    @Autowired
    private EdgeRepository edgeRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private GraphService graphService;

    @Autowired
    private RedisService redisService;

    @Autowired
    private MetricsService metricsService;

    /**
     * 扫描并标记孤立节点
     * 孤立节点定义：没有任何入边和出边的节点
     *
     * @param projectId 项目ID，如果为null则扫描所有项目
     * @return 扫描结果统计
     */
    @Transactional
    public Map<String, Object> scanAndMarkOrphanNodes(String projectId) {
        Map<String, Object> result = new HashMap<>();
        int totalScanned = 0;
        int newOrphanFound = 0;
        int restored = 0;

        LocalDateTime now = LocalDateTime.now();

        try {
            List<Project> projects;
            if (projectId != null && !projectId.isEmpty()) {
                Project project = projectRepository.findByProjectId(projectId);
                projects = project != null ? List.of(project) : new ArrayList<>();
            } else {
                projects = projectRepository.findAll();
            }

            for (Project project : projects) {
                String pid = project.getProjectId();
                log.info("开始扫描项目[{}]的孤立节点", pid);

                // 获取项目所有节点
                List<Node> nodes = nodeRepository.findByProject_ProjectId(pid);
                totalScanned += nodes.size();

                // 获取所有边的源节点和目标节点ID
                List<String> connectedNodeIds = getConnectedNodeIds(pid);
                log.info("项目[{}]共有{}个节点，{}个节点有关联关系",
                        pid, nodes.size(), connectedNodeIds.size());

                for (Node node : nodes) {
                    boolean isConnected = connectedNodeIds.contains(node.getNodeId());

                    if (!isConnected) {
                        // 节点孤立
                        if (!Boolean.TRUE.equals(node.getIsIsolated())) {
                            // 新发现的孤立节点
                            node.setIsIsolated(true);
                            node.setIsolatedAt(now);
                            newOrphanFound++;
                            log.info("发现新的孤立节点：{}({})", node.getName(), node.getNodeId());
                        }
                    } else {
                        // 节点有连接，如果之前标记为孤立，则恢复
                        if (Boolean.TRUE.equals(node.getIsIsolated())) {
                            node.setIsIsolated(false);
                            node.setIsolatedAt(null);
                            restored++;
                            log.info("孤立节点恢复连接：{}({})", node.getName(), node.getNodeId());
                        }
                    }

                    node.setLastCheckedAt(now);
                    nodeRepository.save(node);
                }

                // 更新检查时间
                log.info("项目[{}]扫描完成，新发现{}个孤立节点，恢复{}个节点",
                        pid, newOrphanFound, restored);
            }

            // 清除相关缓存
            if (projectId != null && !projectId.isEmpty()) {
                clearProjectCache(projectId);
            }

            result.put("success", true);
            result.put("totalScanned", totalScanned);
            result.put("newOrphanFound", newOrphanFound);
            result.put("restored", restored);
            result.put("message", String.format(
                    "扫描完成：共检查%d个节点，新发现%d个孤立节点，恢复%d个节点",
                    totalScanned, newOrphanFound, restored));

        } catch (Exception e) {
            log.error("扫描孤立节点失败", e);
            result.put("success", false);
            result.put("message", "扫描失败：" + e.getMessage());
        }

        // 在 return result; 之前添加：
        metricsService.recordOrphanScan();
        metricsService.setOrphanNodeCount(newOrphanFound);
        return result;
    }

    /**
     * 获取有连接的节点ID列表
     */
    private List<String> getConnectedNodeIds(String projectId) {
        List<String> connectedIds = new ArrayList<>();

        // 从数据库查询所有边
        var edges = edgeRepository.findByProject_ProjectId(projectId);

        for (var edge : edges) {
            connectedIds.add(String.valueOf(edge.getSourceId()));
            connectedIds.add(String.valueOf(edge.getTargetId()));
        }

        // 去重
        return connectedIds.stream().distinct().collect(Collectors.toList());
    }

    /**
     * 获取孤立节点列表
     */
    public List<Map<String, Object>> getOrphanNodes(String projectId) {
        List<Node> orphanNodes = nodeRepository.findByProject_ProjectIdAndIsIsolatedTrue(projectId);

        List<Map<String, Object>> result = new ArrayList<>();
        for (Node node : orphanNodes) {
            Map<String, Object> nodeMap = new HashMap<>();
            nodeMap.put("id", node.getNodeId());
            nodeMap.put("name", node.getName());
            nodeMap.put("level", node.getLevel());
            nodeMap.put("isolatedAt", node.getIsolatedAt());
            nodeMap.put("lastCheckedAt", node.getLastCheckedAt());
            result.add(nodeMap);
        }

        return result;
    }

    /**
     * 恢复孤立节点（手动恢复）
     */
    @Transactional
    public Map<String, Object> restoreOrphanNode(String nodeId, String projectId) {
        Map<String, Object> result = new HashMap<>();

        try {
            Node node = nodeRepository.findByNodeIdAndProject_ProjectId(nodeId, projectId);
            if (node == null) {
                result.put("success", false);
                result.put("message", "节点不存在");
                return result;
            }

            if (!Boolean.TRUE.equals(node.getIsIsolated())) {
                result.put("success", false);
                result.put("message", "该节点不是孤立节点");
                return result;
            }

            // 再次检查是否真的有连接了
            List<String> connectedIds = getConnectedNodeIds(projectId);
            if (!connectedIds.contains(nodeId)) {
                result.put("success", false);
                result.put("message", "该节点仍然没有关联关系，无法恢复");
                return result;
            }

            node.setIsIsolated(false);
            node.setIsolatedAt(null);
            node.setLastCheckedAt(LocalDateTime.now());
            nodeRepository.save(node);

            clearProjectCache(projectId);

            result.put("success", true);
            result.put("message", "节点已恢复：" + node.getName());

        } catch (Exception e) {
            log.error("恢复孤立节点失败", e);
            result.put("success", false);
            result.put("message", "恢复失败：" + e.getMessage());
        }

        return result;
    }

    /**
     * 清理长期孤立节点（硬删除）
     *
     * @param projectId 项目ID
     * @param days 超过多少天未恢复则删除
     * @return 删除结果
     */
    @Transactional
    public Map<String, Object> cleanupOldOrphanNodes(String projectId, int days) {
        Map<String, Object> result = new HashMap<>();

        try {
            LocalDateTime threshold = LocalDateTime.now().minusDays(days);

            List<Node> oldOrphanNodes = nodeRepository
                    .findByProject_ProjectIdAndIsIsolatedTrueAndIsolatedAtBefore(projectId, threshold);

            int deletedCount = 0;
            List<String> deletedNames = new ArrayList<>();

            for (Node node : oldOrphanNodes) {
                String nodeName = node.getName();
                String nodeId = node.getNodeId();

                // 使用 GraphService 删除节点（会级联删除关系）
                graphService.deleteNodeFromMockData(nodeId, projectId);

                deletedCount++;
                deletedNames.add(nodeName);
                log.info("删除长期孤立节点：{}({})，孤立时间：{}",
                        nodeName, nodeId, node.getIsolatedAt());
            }

            clearProjectCache(projectId);

            result.put("success", true);
            result.put("deletedCount", deletedCount);
            result.put("deletedNodes", deletedNames);
            result.put("message", String.format(
                    "清理完成：共删除%d个孤立超过%d天的节点", deletedCount, days));

        } catch (Exception e) {
            log.error("清理孤立节点失败", e);
            result.put("success", false);
            result.put("message", "清理失败：" + e.getMessage());
        }

        // 在 return result; 之前添加：
        metricsService.recordOrphanCleanup();

        return result;
    }

    /**
     * 获取孤立节点统计
     */
    public Map<String, Object> getOrphanNodeStats(String projectId) {
        Map<String, Object> stats = new HashMap<>();

        List<Node> allNodes = nodeRepository.findByProject_ProjectId(projectId);
        List<Node> orphanNodes = nodeRepository.findByProject_ProjectIdAndIsIsolatedTrue(projectId);

        // 按孤立天数分组
        LocalDateTime now = LocalDateTime.now();
        long lessThan7Days = orphanNodes.stream()
                .filter(n -> n.getIsolatedAt() != null && n.getIsolatedAt().isAfter(now.minusDays(7)))
                .count();
        long between7And30Days = orphanNodes.stream()
                .filter(n -> n.getIsolatedAt() != null &&
                        n.getIsolatedAt().isAfter(now.minusDays(30)) &&
                        n.getIsolatedAt().isBefore(now.minusDays(7)))
                .count();
        long moreThan30Days = orphanNodes.stream()
                .filter(n -> n.getIsolatedAt() != null && n.getIsolatedAt().isBefore(now.minusDays(30)))
                .count();

        stats.put("totalNodes", allNodes.size());
        stats.put("orphanNodes", orphanNodes.size());
        stats.put("orphanRate", allNodes.size() > 0 ?
                String.format("%.2f%%", (double) orphanNodes.size() / allNodes.size() * 100) : "0%");
        stats.put("lessThan7Days", lessThan7Days);
        stats.put("between7And30Days", between7And30Days);
        stats.put("moreThan30Days", moreThan30Days);

        return stats;
    }

    /**
     * 清除项目缓存
     */
    private void clearProjectCache(String projectId) {
        try {
            List<String> cacheKeys = new ArrayList<>();
            cacheKeys.add(CacheKeyManager.getGraphDataKey(projectId));
            cacheKeys.add(CacheKeyManager.getNodeListKey(projectId));
            cacheKeys.add(CacheKeyManager.getEdgeListKey(projectId));
            redisService.delete(cacheKeys);
            log.info("清除项目[{}]缓存", projectId);
        } catch (Exception e) {
            log.warn("清除缓存失败", e);
        }
    }
}