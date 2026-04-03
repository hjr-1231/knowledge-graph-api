<template>
  <div class="project-sidebar">
    <div class="sidebar-header">
      <h2>知识图谱项目</h2>
      <button class="create-project-btn" @click="createProject">
        <span class="icon">➕</span>
        <span>创建项目</span>
      </button>
    </div>

    <div class="project-list">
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
          <button class="action-btn edit-btn" @click.stop="editProject(project)">
            <span class="icon">✏️</span>
          </button>
          <button class="action-btn delete-btn" @click.stop="deleteProject(project.id)">
            <span class="icon">🗑️</span>
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue';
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

// 加载项目列表
const loadProjects = async () => {
  try {
    if (authStore.currentUser) {
      // 已登录用户，获取自己的项目
      const response = await axios.get('http://localhost:8080/api/project/user', {
        params: { userId: authStore.currentUser.id }
      });
      projects.value = response.data;
    } else {
      // 未登录用户，获取所有项目（临时方案，实际应该跳转到登录页面）
      const response = await axios.get('http://localhost:8080/api/project');
      projects.value = response.data;
    }
  } catch (error) {
    console.error('加载项目失败:', error);
  }
};

// 创建项目
const createProject = () => {
  const projectName = prompt('请输入项目名称:');
  if (projectName && projectName.trim()) {
    const projectDescription = prompt('请输入项目备注:') || '';
    // 使用any类型来避免TypeScript类型检查错误
    const projectData: any = {
      name: projectName,
      description: projectDescription
    };
    
    // 如果用户已登录，添加用户ID
    if (authStore.currentUser) {
      projectData.userId = authStore.currentUser.id;
    }
    
    axios.post('http://localhost:8080/api/project/create', projectData)
      .then(response => {
        if (response.data.success) {
          loadProjects();
        } else {
          alert(response.data.message);
        }
      })
      .catch(error => {
        console.error('创建项目失败:', error);
        alert('创建项目失败，请重试');
      });
  }
};

// 选择项目
const selectProject = (project: any) => {
  emit('project-change', project);
};

// 编辑项目
const editProject = (project: any) => {
  const newName = prompt('请输入新的项目名称:', project.name);
  if (newName && newName.trim()) {
    const newDescription = prompt('请输入项目备注:', project.description || '') || '';
    axios.post('http://localhost:8080/api/project/update', {
      projectId: project.id,
      name: newName,
      description: newDescription
    }).then(response => {
      if (response.data.success) {
        loadProjects();
      } else {
        alert(response.data.message);
      }
    }).catch(error => {
      console.error('更新项目失败:', error);
      alert('更新项目失败，请重试');
    });
  }
};

// 删除项目
const deleteProject = (projectId: string) => {
  if (confirm('确定要删除这个项目吗？')) {
    axios.delete('http://localhost:8080/api/project/delete', {
      params: { projectId }
    })
        .then(response => {
          if (response.data.success) {
            loadProjects();
            // 如果删除的是当前项目，切换到第一个项目
            if (props.currentProject && props.currentProject.id === projectId) {
              if (projects.value.length > 0) {
                emit('project-change', projects.value[0]);
              } else {
                emit('project-change', null);
              }
            }
          } else {
            alert(response.data.message);
          }
        })
        .catch(error => {
          console.error('删除项目失败:', error);
          alert('删除项目失败，请重试');
        });
  }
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
  loadProjects();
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

.icon {
  font-size: 14px;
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
}
</style>