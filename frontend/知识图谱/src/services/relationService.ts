import axios from 'axios';

const API_BASE_URL = 'http://localhost:8080/api';

// 类型定义
export interface RelationResponse {
  success: boolean;
  message: string;
  relation?: {
    id: string;
    source: string;
    target: string;
    relation: string;
  };
}

export const relationService = {
  addRelation: async (source: string, target: string, relation: string, projectId?: string): Promise<RelationResponse> => {
    try {
      const response = await axios.post<RelationResponse>(`${API_BASE_URL}/relation`, {
        source,
        target,
        relation,
        projectId
      });
      return response.data;
    } catch (error) {
      console.error('添加关系失败:', error);
      throw error;
    }
  },

  deleteRelation: async (id: string, projectId?: string): Promise<RelationResponse> => {
    try {
      const params = projectId ? { projectId } : {};
      const response = await axios.delete<RelationResponse>(`${API_BASE_URL}/relation/${id}`, { params });
      return response.data;
    } catch (error) {
      console.error('删除关系失败:', error);
      throw error;
    }
  }
};