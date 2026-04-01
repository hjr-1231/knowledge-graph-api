import axios from 'axios';

const API_BASE_URL = 'http://localhost:8080/api';

// 类型定义
export interface NodeResponse {
  success: boolean;
  message: string;
  node?: {
    id: string;
    name: string;
  };
}

export const nodeService = {
  addNode: async (name: string, projectId?: string): Promise<NodeResponse> => {
    try {
      const response = await axios.post<NodeResponse>(`${API_BASE_URL}/node`, { name, projectId });
      return response.data;
    } catch (error) {
      console.error('添加节点失败:', error);
      throw error;
    }
  },

  deleteNode: async (id: string, projectId?: string): Promise<NodeResponse> => {
    try {
      const params = projectId ? { projectId } : {};
      const response = await axios.delete<NodeResponse>(`${API_BASE_URL}/node/${id}`, { params });
      return response.data;
    } catch (error) {
      console.error('删除节点失败:', error);
      throw error;
    }
  }
};