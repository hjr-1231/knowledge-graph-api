package com.example.knowledgegraphapi.service;

import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class LevelCalculator {

    // 计算节点层级
    public void calculateLevels(List<Map<String, Object>> nodes, List<Map<String, Object>> edges) {
        System.out.println("===== 开始计算层级 =====");
        System.out.println("原始节点数：" + nodes.size() + "，原始边数：" + edges.size());

        // 1. 构建节点映射
        Map<String, Map<String, Object>> nodeMap = new HashMap<>();
        for (Map<String, Object> node : nodes) {
            nodeMap.put(node.get("id").toString(), node);
            // 先初始化为 0，后续根节点设为 1
            node.put("level", 0);
        }

        // 2. 构建「包含」关系的出边映射（source → target: 包含）
        // 注意：由于在GraphService中调换了source和target，所以这里的source是子节点，target是父节点
        Map<String, List<String>> containEdges = new HashMap<>(); // key: targetId (父节点), value: list of sourceId (子节点)
        Set<String> allChildNodes = new HashSet<>(); // 所有有父节点的节点（即非根节点）

        for (Map<String, Object> edge : edges) {
            String relation = edge.get("relation").toString();
            if ("包含".equals(relation)) {
                String sourceId = edge.get("source").toString(); // 子节点（范围小）
                String targetId = edge.get("target").toString(); // 父节点（范围大）
                containEdges.computeIfAbsent(targetId, k -> new ArrayList<>()).add(sourceId);
                allChildNodes.add(sourceId); // source 是子节点，有父节点 target
                System.out.println("找到包含关系：" + sourceId + " → " + targetId);
            }
        }

        // 3. 找出根节点：没有出现在「包含」关系的 target 中（即没有父节点）
        Queue<String> queue = new LinkedList<>();
        for (Map<String, Object> node : nodes) {
            String nodeId = node.get("id").toString();
            if (!allChildNodes.contains(nodeId)) {
                node.put("level", 1); // 根节点层级为 1
                queue.offer(nodeId);
                System.out.println("根节点：" + nodeId + "（名称：" + node.get("name") + "），层级设为 1");
            }
        }

        // 4. BFS 遍历，逐层计算子节点层级
        while (!queue.isEmpty()) {
            String currentId = queue.poll();
            Map<String, Object> currentNode = nodeMap.get(currentId);
            int currentLevel = (int) currentNode.get("level");

            // 遍历所有以当前节点为父节点的子节点（即指向 currentId 的子节点）
            List<String> childIds = containEdges.get(currentId);
            if (childIds != null) {
                for (String childId : childIds) {
                    Map<String, Object> childNode = nodeMap.get(childId);
                    // 子节点层级 = 父节点层级 + 1
                    int newLevel = currentLevel + 1;
                    if (newLevel > (int) childNode.get("level")) {
                        childNode.put("level", newLevel);
                        queue.offer(childId);
                        System.out.println("更新节点 " + childId + "（名称：" + childNode.get("name") + "）层级为：" + newLevel);
                    }
                }
            }
        }

        System.out.println("===== 层级计算完成 =====");
        // 打印最终层级结果
        for (Map<String, Object> node : nodes) {
            System.out.println("节点 " + node.get("id") + "（" + node.get("name") + "）→ 层级：" + node.get("level"));
        }
    }
}