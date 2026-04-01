import axios from 'axios';

const API_BASE_URL = 'http://localhost:8080/api';

// 类型定义
export interface Node {
  id: string;
  name: string;
  level: number;
}

export interface Edge {
  id: string;
  source: string;
  target: string;
  relation: string;
}

export interface GraphData {
  nodes: Node[];
  edges: Edge[];
}

export const graphService = {
  getGraphData: async (projectId?: string): Promise<GraphData> => {
    try {
      const params = projectId ? { projectId } : {};
      const response = await axios.get<GraphData>(`${API_BASE_URL}/graph`, { 
        params,
        timeout: 60000 
      });
      return response.data;
    } catch (error) {
      console.error('获取图谱数据失败:', error);
      throw error;
    }
  },

  testConnection: async (): Promise<string> => {
    try {
      const response = await axios.get<string>(`${API_BASE_URL}/test`);
      return response.data;
    } catch (error) {
      console.error('测试连接失败:', error);
      throw error;
    }
  }
};