<template>
  <div class="project-sidebar">
    <div class="sidebar-header">
      <h2 class="cheese-bunny-title">
        <img src="../assets/export_2.png" alt="芝士兔" class="logo-image">
        芝士兔
      </h2>
      <button class="create-project-btn" @click="createProject">
        <span class="icon">➕</span>
        <span>创建项目</span>
      </button>
    </div>

    <div class="project-list">
      <div v-if="loading" class="loading-indicator">
        <div class="loading-spinner"></div>
        <p>加载项目中...</p>
      </div>
      <div v-else-if="projects.length > 0">
        <div
            v-for="project in projects"
            :key="project.id"
            class="project-item"
            :class="{ active: currentProject && currentProject.id === project.id }"
            @click="selectProject(project)"
        >
          <div class="project-info">
            <h3 class="project-name">{{ project.name }}</h3>
            <p class="project-meta">
              创建时间: {{ formatDate(project.createdAt) }}
              <br>
              上次修改: {{ formatDate(project.updatedAt || project.createdAt) }}
              <br>
              节点数: {{ project.nodeCount || 0 }}
            </p>
            <p v-if="project.description !== undefined && project.description !== null && project.description.trim() !== ''" class="project-description">
              {{ project.description }}
            </p>
            <p v-else class="project-description">
              无备注
            </p>
          </div>
          <div class="project-actions">
            <button class="action-btn edit-btn" @click.stop="openEditProjectModal(project)">
              <span class="icon">✏️</span>
            </button>
            <button class="action-btn delete-btn" @click.stop="openDeleteProjectModal(project.id)">
              <span class="icon">🗑️</span>
            </button>
          </div>
        </div>
      </div>
      <div v-else class="empty-state">
        <p>暂无项目</p>
        <p class="empty-hint">点击上方按钮创建新项目</p>
      </div>
    </div>

    <!-- 创建项目模态框 -->
    <div v-if="showCreateProjectModal" class="modal-overlay" @click="cancelCreateProject">
      <div class="modal-content" @click.stop>
        <div class="modal-header">
          <h2>创建项目</h2>
          <button class="close-button" @click="cancelCreateProject">×</button>
        </div>
        <div class="modal-body">
          <div v-if="createProjectError" class="error-message">{{ createProjectError }}</div>
          <div class="form-group">
            <label for="project-name">项目名称 *</label>
            <input type="text" id="project-name" v-model="newProject.name" placeholder="请输入项目名称" class="form-input">
          </div>
          <div class="form-group">
            <label for="project-description">项目备注</label>
            <textarea id="project-description" v-model="newProject.description" placeholder="请输入项目备注（选填）" class="form-textarea"></textarea>
          </div>
          <div class="form-actions">
            <button class="action-button cancel-button" @click="cancelCreateProject">取消</button>
            <button class="action-button save-button" @click="confirmCreateProject">确认创建</button>
          </div>
        </div>
      </div>
    </div>

    <!-- 修改项目模态框 -->
    <div v-if="showEditProjectModal" class="modal-overlay" @click="cancelEditProject">
      <div class="modal-content" @click.stop>
        <div class="modal-header">
          <h2>修改项目</h2>
          <button class="close-button" @click="cancelEditProject">×</button>
        </div>
        <div class="modal-body">
          <div v-if="editProjectError" class="error-message">{{ editProjectError }}</div>
          <div class="form-group">
            <label for="edit-project-name">项目名称 *</label>
            <input type="text" id="edit-project-name" v-model="editProject.name" placeholder="请输入项目名称" class="form-input">
          </div>
          <div class="form-group">
            <label for="edit-project-description">项目备注</label>
            <textarea id="edit-project-description" v-model="editProject.description" placeholder="请输入项目备注（选填）" class="form-textarea"></textarea>
          </div>
          <div class="form-actions">
            <button class="action-button cancel-button" @click="cancelEditProject">取消</button>
            <button class="action-button save-button" @click="confirmEditProject">确认修改</button>
          </div>
        </div>
      </div>
    </div>

    <!-- 删除项目模态框 -->
    <div v-if="showDeleteProjectModal" class="modal-overlay" @click="cancelDeleteProject">
      <div class="modal-content" @click.stop>
        <div class="modal-header">
          <h2>删除项目</h2>
          <button class="close-button" @click="cancelDeleteProject">×</button>
        </div>
        <div class="modal-body">
          <div class="delete-confirm">
            <h3>确定要删除这个项目吗？</h3>
            <p class="delete-note">删除后将无法恢复，项目中的所有节点和关系也会被删除。</p>
          </div>
          <div class="form-actions">
            <button class="action-button cancel-button" @click="cancelDeleteProject">取消</button>
            <button class="action-button delete-button" @click="confirmDeleteProject">确认删除</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, watch, onUnmounted } from 'vue';
import axios from 'axios';
import { useAuthStore } from '../stores/authStore';

const props = defineProps<{
  currentProject: any;
}>();

const emit = defineEmits<{
  'project-change': [project: any];
}>();

const projects = ref<any[]>([]);
const authStore = useAuthStore();
const loading = ref(false); // 加载状态
let abortController: AbortController | null = null; // 用于取消请求
let loadProjectsTimeout: number | null = null; // 用于防抖

// 创建项目相关
const showCreateProjectModal = ref(false);
const newProject = ref({
  name: '',
  description: ''
});
const createProjectError = ref('');

// 修改项目相关
const showEditProjectModal = ref(false);
const editProject = ref({
  id: '',
  name: '',
  description: ''
});
const editProjectError = ref('');

// 删除项目相关
const showDeleteProjectModal = ref(false);
const projectToDelete = ref('');

// 加载项目列表
  const loadProjects = async () => {
    // 取消之前的请求
    if (abortController) {
      abortController.abort();
    }
    
    // 创建新的AbortController
    abortController = new AbortController();
    
    console.log('开始加载项目，当前用户:', authStore.currentUser);
    loading.value = true;
    // 先清空项目列表，避免显示旧数据
    projects.value = [];
    try {
      if (authStore.currentUser && authStore.currentUser.id) {
        // 已登录用户，获取自己的项目
        console.log('获取当前用户的项目，用户ID:', authStore.currentUser.id);
        const response = await axios.get('http://localhost:8080/api/project/user', {
          params: { userId: Number(authStore.currentUser.id) },
          // 禁用缓存
          headers: {
            'Cache-Control': 'no-cache',
            'Pragma': 'no-cache',
            'Expires': '0'
          },
          signal: abortController.signal // 添加取消信号
        });
        console.log('获取用户项目成功，项目数:', response.data.length);
        // 确保只在获取成功后更新项目列表
        projects.value = response.data || [];
      } else {
        // 未登录用户，获取所有项目（临时方案，实际应该跳转到登录页面）
        console.log('用户未登录，获取所有项目');
        const response = await axios.get('http://localhost:8080/api/project', {
          // 禁用缓存
          headers: {
            'Cache-Control': 'no-cache',
            'Pragma': 'no-cache',
            'Expires': '0'
          },
          signal: abortController.signal // 添加取消信号
        });
        console.log('获取所有项目成功，项目数:', response.data.length);
        // 确保只在获取成功后更新项目列表
        projects.value = response.data || [];
      }
    } catch (error: any) {
      if (error.name === 'AbortError') {
        console.log('请求被取消');
      } else {
        console.error('加载项目失败:', error);
        // 错误时保持空列表
        projects.value = [];
      }
    } finally {
      loading.value = false;
      abortController = null;
    }
  };

// 打开创建项目模态框
const createProject = () => {
  showCreateProjectModal.value = true;
};

// 取消创建项目
const cancelCreateProject = () => {
  showCreateProjectModal.value = false;
  // 重置表单
  newProject.value = {
    name: '',
    description: ''
  };
  createProjectError.value = '';
};

// 确认创建项目
const confirmCreateProject = () => {
  // 表单验证
  if (!newProject.value.name || !newProject.value.name.trim()) {
    createProjectError.value = '请输入项目名称';
    return;
  }
  
  // 使用any类型来避免TypeScript类型检查错误
  const projectData: any = {
    name: newProject.value.name.trim(),
    description: newProject.value.description.trim()
  };
  
  // 如果用户已登录，添加用户ID
  if (authStore.currentUser) {
    projectData.userId = Number(authStore.currentUser.id);
  }
  
  axios.post('http://localhost:8080/api/project/create', projectData)
    .then(response => {
      if (response.data.success) {
        // 关闭模态框
        showCreateProjectModal.value = false;
        // 重置表单
        newProject.value = {
          name: '',
          description: ''
        };
        createProjectError.value = '';
        // 防抖加载，避免多次触发
        if (loadProjectsTimeout) {
          clearTimeout(loadProjectsTimeout);
        }
        loadProjectsTimeout = window.setTimeout(() => {
          loadProjects();
        }, 100);
      } else {
        createProjectError.value = response.data.message;
      }
    })
    .catch(error => {
      console.error('创建项目失败:', error);
      createProjectError.value = '创建项目失败，请重试';
    });
};

// 选择项目
const selectProject = (project: any) => {
  emit('project-change', project);
};

// 打开修改项目模态框
const openEditProjectModal = (project: any) => {
  editProject.value = {
    id: project.id,
    name: project.name,
    description: project.description || ''
  };
  editProjectError.value = '';
  showEditProjectModal.value = true;
};

// 取消修改项目
const cancelEditProject = () => {
  showEditProjectModal.value = false;
  // 重置表单
  editProject.value = {
    id: '',
    name: '',
    description: ''
  };
  editProjectError.value = '';
};

// 确认修改项目
const confirmEditProject = () => {
  // 表单验证
  if (!editProject.value.name || !editProject.value.name.trim()) {
    editProjectError.value = '请输入项目名称';
    return;
  }
  
  axios.post('http://localhost:8080/api/project/update', {
    projectId: editProject.value.id,
    name: editProject.value.name.trim(),
    description: editProject.value.description.trim()
  }).then(response => {
    if (response.data.success) {
      // 关闭模态框
      showEditProjectModal.value = false;
      // 重置表单
      editProject.value = {
        id: '',
        name: '',
        description: ''
      };
      editProjectError.value = '';
      // 防抖加载，避免多次触发
      if (loadProjectsTimeout) {
        clearTimeout(loadProjectsTimeout);
      }
      loadProjectsTimeout = window.setTimeout(() => {
        loadProjects();
      }, 100);
    } else {
      editProjectError.value = response.data.message;
    }
  }).catch(error => {
    console.error('更新项目失败:', error);
    editProjectError.value = '更新项目失败，请重试';
  });
};

// 打开删除项目模态框
const openDeleteProjectModal = (projectId: string) => {
  projectToDelete.value = projectId;
  showDeleteProjectModal.value = true;
};

// 取消删除项目
const cancelDeleteProject = () => {
  showDeleteProjectModal.value = false;
  projectToDelete.value = '';
};

// 确认删除项目
const confirmDeleteProject = () => {
  if (!projectToDelete.value) return;
  
  axios.delete('http://localhost:8080/api/project/delete', {
    params: { projectId: projectToDelete.value }
  })
      .then(response => {
        if (response.data.success) {
          // 关闭模态框
          showDeleteProjectModal.value = false;
          projectToDelete.value = '';
          // 防抖加载，避免多次触发
          if (loadProjectsTimeout) {
            clearTimeout(loadProjectsTimeout);
          }
          loadProjectsTimeout = window.setTimeout(() => {
            loadProjects().then(() => {
              // 如果删除的是当前项目，切换到第一个项目
              if (props.currentProject && props.currentProject.id === projectToDelete.value) {
                if (projects.value.length > 0) {
                  emit('project-change', projects.value[0]);
                } else {
                  emit('project-change', null);
                }
              }
            });
          }, 100);
        } else {
          alert(response.data.message);
        }
      })
      .catch(error => {
        console.error('删除项目失败:', error);
        alert('删除项目失败，请重试');
      });
};

// 格式化日期
const formatDate = (dateStr: string) => {
  if (!dateStr) return '';
  try {
    // 处理后端返回的日期格式：yyyy-MM-dd HH:mm:ss
    if (dateStr.includes(' ')) {
      // 将空格替换为T，转换为ISO 8601格式
      const isoDateStr = dateStr.replace(' ', 'T');
      const date = new Date(isoDateStr);
      if (!isNaN(date.getTime())) {
        return date.toLocaleString();
      }
    }
    // 尝试直接解析
    const date = new Date(dateStr);
    if (!isNaN(date.getTime())) {
      return date.toLocaleString();
    }
    return dateStr; // 如果解析失败，返回原始字符串
  } catch (error) {
    console.error('日期解析失败:', error);
    return dateStr; // 出错时返回原始字符串
  }
};

// 初始加载
onMounted(() => {
  // 防抖加载，避免多次触发
  if (loadProjectsTimeout) {
    clearTimeout(loadProjectsTimeout);
  }
  loadProjectsTimeout = window.setTimeout(() => {
    loadProjects();
  }, 100);
});

// 监听用户信息变化，重新加载项目
watch(() => authStore.currentUser, (newUser) => {
  console.log('用户信息变化:', newUser);
  // 防抖加载，避免多次触发
  if (loadProjectsTimeout) {
    clearTimeout(loadProjectsTimeout);
  }
  loadProjectsTimeout = window.setTimeout(() => {
    loadProjects();
  }, 100);
}, { deep: true });

// 组件卸载时清理
onUnmounted(() => {
  // 取消未完成的请求
  if (abortController) {
    abortController.abort();
  }
  // 清除定时器
  if (loadProjectsTimeout) {
    clearTimeout(loadProjectsTimeout);
  }
});
</script>

<style scoped>
.project-sidebar {
  width: 300px;
  background-color: #667eea;
  color: white;
  height: 100vh;
  display: flex;
  flex-direction: column;
  overflow-y: auto;
  /* 自定义滚动条样式 */
  scrollbar-width: thin;
  scrollbar-color: rgba(255, 255, 255, 0.3) rgba(255, 255, 255, 0.1);
  /* 确保滚动条始终显示 */
  overflow-y: scroll;
}

/* 为WebKit浏览器添加滚动条样式 */
.project-sidebar::-webkit-scrollbar {
  width: 6px;
}

.project-sidebar::-webkit-scrollbar-track {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 3px;
}

.project-sidebar::-webkit-scrollbar-thumb {
  background: rgba(255, 255, 255, 0.3);
  border-radius: 3px;
}

.project-sidebar::-webkit-scrollbar-thumb:hover {
  background: rgba(255, 255, 255, 0.5);
}

.sidebar-header {
  padding: 20px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.2);
}

.sidebar-header h2 {
  margin: 0 0 15px 0;
  font-size: 18px;
  font-weight: 600;
}

.cheese-bunny-title {
  font-size: 32px;
  font-weight: 800;
  color: white;
  text-shadow: 3px 3px 6px rgba(0, 0, 0, 0.5);
  letter-spacing: 5px;
  font-family: 'Microsoft YaHei', 'PingFang SC', 'Hiragino Sans GB', 'WenQuanYi Micro Hei', sans-serif;
  position: relative;
  display: flex;
  align-items: center;
  gap: 10px;
  transition: all 0.3s ease;
}

.cheese-bunny-title:hover {
  transform: scale(1.05);
  text-shadow: 4px 4px 8px rgba(0, 0, 0, 0.6);
}

.logo-image {
  width: 60px;
  height: 60px;
  object-fit: contain;
  transition: all 0.3s ease;
}

.cheese-bunny-title:hover .logo-image {
  transform: rotate(10deg);
}

.create-project-btn {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 15px;
  border: 1px solid rgba(255, 255, 255, 0.3);
  border-radius: 4px;
  background-color: rgba(255, 255, 255, 0.1);
  color: white;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.3s ease;
  width: 100%;
  text-align: left;
}

.create-project-btn:hover {
  background-color: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.5);
}

.project-list {
  flex: 1;
  padding: 10px;
  /* 添加最小高度，确保即使只有几个项目也能显示滚动条 */
  min-height: 300px;
}

.project-item {
  background-color: rgba(255, 255, 255, 0.1);
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 8px;
  padding: 15px;
  margin-bottom: 10px;
  cursor: pointer;
  transition: all 0.3s ease;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.project-item:hover {
  background-color: rgba(255, 255, 255, 0.15);
  border-color: rgba(255, 255, 255, 0.3);
}

.project-item.active {
  background-color: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.5);
}

.project-info {
  flex: 1;
}

.project-name {
  margin: 0 0 8px 0;
  font-size: 16px;
  font-weight: 600;
}

.project-meta {
  margin: 0;
  font-size: 12px;
  opacity: 0.8;
  line-height: 1.4;
}

.project-description {
  margin: 8px 0 0 0;
  font-size: 13px;
  opacity: 0.9;
  line-height: 1.3;
  white-space: pre-wrap;
  word-break: break-word;
  max-height: 60px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.project-actions {
  display: flex;
  gap: 5px;
}

.action-btn {
  background: none;
  border: 1px solid rgba(255, 255, 255, 0.3);
  border-radius: 4px;
  color: white;
  padding: 5px;
  cursor: pointer;
  transition: all 0.3s ease;
  display: flex;
  align-items: center;
  justify-content: center;
}

.action-btn:hover {
  background-color: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.5);
}

.edit-btn {
  color: #ffeb3b;
}

.delete-btn {
  color: #f44336;
}

/* 删除确认模态框样式 */
.delete-confirm {
  margin-bottom: 20px;
}

.delete-confirm h3 {
  margin: 0 0 15px 0;
  font-size: 18px;
  font-weight: 600;
  color: #333;
}

.delete-confirm p {
  margin: 0;
  font-size: 14px;
  color: #666;
  line-height: 1.4;
}

.delete-button {
  background-color: #f56c6c !important;
  color: white !important;
}

.delete-button:hover {
  background-color: #f34b4b !important;
}

.icon {
  font-size: 14px;
}

.loading-indicator {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 20px;
  color: rgba(255, 255, 255, 0.8);
  text-align: center;
}

.loading-spinner {
  width: 40px;
  height: 40px;
  border: 3px solid rgba(255, 255, 255, 0.3);
  border-top: 3px solid white;
  border-radius: 50%;
  animation: spin 1s linear infinite;
  margin-bottom: 15px;
}

@keyframes spin {
  0% { transform: rotate(0deg); }
  100% { transform: rotate(360deg); }
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 20px;
  color: rgba(255, 255, 255, 0.6);
  text-align: center;
}

.empty-hint {
  font-size: 12px;
  margin-top: 8px;
  opacity: 0.8;
}

@media (max-width: 768px) {
  .project-sidebar {
    width: 100%;
    height: 200px;
  }

  .project-list {
    display: flex;
    overflow-x: auto;
    gap: 10px;
  }

  .project-item {
    min-width: 200px;
    flex-shrink: 0;
  }

  .loading-indicator,
  .empty-state {
    padding: 20px;
    width: 100%;
  }
}

/* 模态框样式 */
.modal-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 1000;
}

.modal-content {
  background-color: white;
  border-radius: 8px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.15);
  width: 90%;
  max-width: 500px;
  overflow: hidden;
}

.modal-header {
  background-color: #667eea;
  color: white;
  padding: 15px 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.modal-header h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.close-button {
  background: none;
  border: none;
  color: white;
  font-size: 24px;
  cursor: pointer;
  padding: 0;
  width: 30px;
  height: 30px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  transition: background-color 0.3s ease;
}

.close-button:hover {
  background-color: rgba(255, 255, 255, 0.1);
}

.modal-body {
  padding: 20px;
}

.form-group {
  margin-bottom: 15px;
}

.form-group label {
  display: block;
  margin-bottom: 8px;
  font-weight: 500;
  color: #333;
  font-size: 14px;
}

.form-input {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid #e0e0e0;
  border-radius: 4px;
  font-size: 14px;
  box-sizing: border-box;
  transition: border-color 0.3s ease;
}

.form-input:focus {
  outline: none;
  border-color: #667eea;
  box-shadow: 0 0 0 2px rgba(102, 126, 234, 0.1);
}

.form-textarea {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid #e0e0e0;
  border-radius: 4px;
  font-size: 14px;
  box-sizing: border-box;
  resize: vertical;
  min-height: 80px;
  transition: border-color 0.3s ease;
}

.form-textarea:focus {
  outline: none;
  border-color: #667eea;
  box-shadow: 0 0 0 2px rgba(102, 126, 234, 0.1);
}



.form-actions {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
  margin-top: 20px;
}

.action-button {
  padding: 10px 20px;
  border: none;
  border-radius: 4px;
  font-size: 14px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.3s ease;
}

.cancel-button {
  background-color: #f5f5f5;
  color: #333;
  border: 1px solid #e0e0e0;
}

.cancel-button:hover {
  background-color: #e0e0e0;
}

.save-button {
  background-color: #667eea;
  color: white;
}

.save-button:hover {
  background-color: #5a6fe4;
}

.error-message {
  background-color: #fef0f0;
  color: #f56c6c;
  padding: 10px;
  border-radius: 4px;
  margin-bottom: 15px;
  font-size: 14px;
  border-left: 4px solid #f56c6c;
}
</style>