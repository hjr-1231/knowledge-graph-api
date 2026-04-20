<template>
  <!-- 模板部分保持不变 -->
  <div class="knowledge-graph">
    <!-- 左侧项目栏 -->
    <ProjectSidebar
        :current-project="currentProject"
        @project-change="handleProjectChange"
    />

    <!-- 主内容区 -->
    <div class="main-content">
      <!-- 顶部标题栏 -->
      <div class="header">
        <div class="title-section">
          <h1 class="graph-title">
            {{ projectLoading ? '加载中...' : (currentProject ? currentProject.name : '我的知识图谱') }}
          </h1>
        </div>
        <div class="header-actions">
          <ControlPanel
              @reset-view="resetView"
              @filter-by-level="filterByLevel"
              @search-nodes="searchNodes"
              @export-graph="showExportModal = true"
              @add-node="showAddNodeModal = true"
              @add-relation="showAddRelationModal = true"
              @undo="undo"
              @redo="redo"
              @toggle-layout="toggleLayout"
              :layout-mode="currentLayoutMode"
          />
          <div class="user-profile">
            <button class="user-avatar" @click="toggleUserMenu">
              <img v-if="userAvatar" :src="userAvatar" class="avatar-image" alt="用户头像">
              <span v-else class="avatar-icon">👤</span>
            </button>
            <input type="file" ref="fileInput" class="file-input" accept="image/*" @change="handleFileChange">
            <div v-if="showUserMenu" class="user-menu">
              <div class="menu-header">
                <div class="menu-avatar-container">
                  <img v-if="userAvatar" :src="userAvatar" class="menu-avatar-image" alt="用户头像">
                  <div v-else class="menu-avatar">👤</div>
                </div>
                <div class="menu-username">{{ authStore.currentUser?.username || '未登录' }}</div>
              </div>
              <div class="menu-divider"></div>
              <button class="menu-item" @click="showUserInfo">
                <span class="menu-icon">ℹ️</span>
                <span>查看个人信息</span>
              </button>
              <button class="menu-item" @click="changePassword">
                <span class="menu-icon">🔒</span>
                <span>更改密码</span>
              </button>
              <button class="menu-item" @click="changeAvatar">
                <span class="menu-icon">🖼️</span>
                <span>更换头像</span>
              </button>
              <div class="menu-divider"></div>
              <button class="menu-item danger-item" @click="confirmDeleteAccount">
                <span class="menu-icon">🗑️</span>
                <span>注销账号</span>
              </button>
              <button class="menu-item logout-item" @click="logout">
                <span class="menu-icon">🚪</span>
                <span>退出登录</span>
              </button>
            </div>
          </div>
        </div>
      </div>

      <!-- 节点信息面板 -->
      <div v-if="selectedNode" class="node-info-panel">
        <div class="panel-header">
          <h3>节点信息</h3>
          <button class="close-btn" @click="selectedNode = null">×</button>
        </div>
        <div class="panel-body">
          <div class="info-item">
            <label>节点名称:</label>
            <div v-if="!isEditingNode">
              <span>{{ selectedNode?.name }}</span>
            </div>
            <div v-else>
              <input type="text" v-model="editNodeName" class="edit-input" placeholder="请输入节点名称">
            </div>
          </div>
          <div class="info-item">
            <label>节点层级:</label>
            <span>{{ selectedNode?.level }}</span>
          </div>
          <div class="info-item">
            <label>节点ID:</label>
            <span>{{ selectedNode?.id }}</span>
          </div>
          <div class="info-section">
            <h4>直接关系:</h4>
            <ul class="relation-list">
              <li v-for="(relation, index) in nodeRelations" :key="index">
                <span class="relation-type">{{ relation.type }}:</span>
                <span class="relation-node">{{ relation.nodeName }}</span>
                <span class="relation-label">({{ relation.relation }})</span>
              </li>
              <li v-if="nodeRelations.length === 0" class="no-relations">
                无直接关系
              </li>
            </ul>
          </div>
          <div class="info-actions">
            <div v-if="!isEditingNode">
              <div class="button-row">
                <button class="action-button edit-button" @click="showEditRelationsModal = true">
                  修改关系
                </button>
                <button class="action-button edit-node-button" @click="startEditNode">
                  修改节点
                </button>
                <button class="action-button delete-button" @click="openDeleteNodeModal(selectedNode?.id)">
                  删除节点
                </button>
              </div>
              <div class="button-row">
                <button class="action-button add-node-button" @click="showAddNodeWithRelationModal = true">
                  创建子节点
                </button>
                <button class="action-button add-parent-button" @click="showAddParentNodeModal = true">
                  创建父节点
                </button>
              </div>
            </div>
            <div v-else class="edit-actions">
              <button class="action-button cancel-button" @click="cancelEditNode">
                取消
              </button>
              <button class="action-button save-button" @click="saveEditNode">
                保存
              </button>
            </div>
          </div>
        </div>
      </div>

      <!-- 图谱画布 -->
      <div class="graph-content">
        <GraphCanvas
            :elements="graphElements"
            :layout-mode="currentLayoutMode"
            @node-click="handleNodeClick"
            @layout-mode-change="handleLayoutModeChange"
            ref="graphCanvasRef"
        />
      </div>

      <!-- 添加节点模态框 -->
      <AddNodeModal
          v-if="showAddNodeModal"
          :projectId="currentProject?.id"
          @close="showAddNodeModal = false"
          @node-added="handleNodeAdded"
      />

      <!-- 添加关系模态框 -->
      <AddRelationModal
          v-if="showAddRelationModal"
          :project-id="currentProject?.id"
          @close="showAddRelationModal = false"
          @relation-added="handleRelationAdded"
      />

      <!-- 导出模态框 -->
      <ExportModal
          v-if="showExportModal"
          @close="showExportModal = false"
          @export="exportGraph"
      />

      <!-- 修改关系模态框 -->
      <div v-if="showEditRelationsModal" class="modal-overlay" @click="showEditRelationsModal = false">
        <div class="modal-content" @click.stop>
          <div class="modal-header">
            <h2>修改关系</h2>
            <button class="close-button" @click="showEditRelationsModal = false">×</button>
          </div>
          <div class="modal-body">
            <h3>节点: {{ selectedNode?.name }}</h3>

            <div class="relation-section">
              <h4>出边关系:</h4>
              <ul class="relation-list">
                <li v-for="(relation, index) in nodeRelations.filter(r => r.type === '出边')" :key="index">
                  <span class="relation-node">{{ relation.nodeName }}</span>
                  <span class="relation-label">({{ relation.relation }})</span>
                  <button class="remove-relation-btn" @click="removeRelation(selectedNode?.id, relation.nodeId, relation.relation)">
                    删除
                  </button>
                </li>
                <li v-if="nodeRelations.filter(r => r.type === '出边').length === 0" class="no-relations">
                  无出边关系
                </li>
              </ul>
            </div>

            <div class="relation-section">
              <h4>入边关系:</h4>
              <ul class="relation-list">
                <li v-for="(relation, index) in nodeRelations.filter(r => r.type === '入边')" :key="index">
                  <span class="relation-node">{{ relation.nodeName }}</span>
                  <span class="relation-label">({{ relation.relation }})</span>
                  <button class="remove-relation-btn" @click="removeRelation(relation.nodeId, selectedNode?.id, relation.relation)">
                    删除
                  </button>
                </li>
                <li v-if="nodeRelations.filter(r => r.type === '入边').length === 0" class="no-relations">
                  无入边关系
                </li>
              </ul>
            </div>

            <div class="add-relation-form">
              <h4>添加新关系:</h4>
              <div class="form-group">
                <label for="target-node">目标节点:</label>
                <div class="search-container">
                  <input
                      type="text"
                      v-model="targetNodeSearch"
                      placeholder="搜索目标节点..."
                      class="search-input"
                  >
                  <select id="target-node" v-model="newRelation.targetId" required class="node-select">
                    <option value="" disabled>请选择目标节点</option>
                    <option v-for="node in filteredTargetNodes" :key="node.id" :value="node.id" :disabled="node.id === selectedNode?.id">
                      {{ node.name }} (ID: {{ node.id }})
                    </option>
                  </select>
                </div>
              </div>
              <div class="form-group">
                <label for="relation-type">关系类型:</label>
                <input type="text" id="relation-type" v-model="newRelation.relation" placeholder="请输入关系类型" required>
              </div>
              <button class="action-button add-relation-btn" @click="addNewRelation">
                添加关系
              </button>
            </div>
          </div>
        </div>
      </div>

      <!-- 删除节点模态框 -->
      <div v-if="showDeleteNodeModal" class="modal-overlay" @click="cancelDeleteNode">
        <div class="modal-content delete-modal" @click.stop>
          <div class="modal-header">
            <h2>删除节点</h2>
            <button class="close-button" @click="cancelDeleteNode">×</button>
          </div>
          <div class="modal-body">
            <div class="delete-confirm">
              <h3>确定要删除这个节点吗？</h3>
              <p class="delete-note">删除后将无法恢复，与该节点相关的所有关系也会被删除。</p>
            </div>
            <div class="form-actions">
              <button class="action-button cancel-button" @click="cancelDeleteNode">取消</button>
              <button class="action-button delete-button" @click="confirmDeleteNode">确认删除</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 创建子节点模态框 -->
      <div v-if="showAddNodeWithRelationModal" class="modal-overlay" @click="showAddNodeWithRelationModal = false">
        <div class="modal-content" @click.stop>
          <div class="modal-header">
            <h2>创建子节点</h2>
            <button class="close-button" @click="showAddNodeWithRelationModal = false">×</button>
          </div>
          <div class="modal-body">
            <h3>父节点: {{ selectedNode?.name }}</h3>
            <div class="form-group">
              <label for="child-node-name">子节点名称:</label>
              <input type="text" id="child-node-name" v-model="newChildNode.name" placeholder="请输入子节点名称" required>
            </div>
            <div class="form-group">
              <label for="child-relation-type">关系类型:</label>
              <input type="text" id="child-relation-type" v-model="newChildNode.relation" placeholder="请输入关系类型" required>
            </div>
            <div class="form-actions">
              <button class="action-button cancel-button" @click="showAddNodeWithRelationModal = false">取消</button>
              <button class="action-button save-button" @click="createChildNode">创建子节点</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 创建父节点模态框 -->
      <div v-if="showAddParentNodeModal" class="modal-overlay" @click="showAddParentNodeModal = false">
        <div class="modal-content" @click.stop>
          <div class="modal-header">
            <h2>创建父节点</h2>
            <button class="close-button" @click="showAddParentNodeModal = false">×</button>
          </div>
          <div class="modal-body">
            <h3>子节点: {{ selectedNode?.name }}</h3>
            <div class="form-group">
              <label for="parent-node-name">父节点名称:</label>
              <input type="text" id="parent-node-name" v-model="newParentNode.name" placeholder="请输入父节点名称" required>
            </div>
            <div class="form-group">
              <label for="parent-relation-type">关系类型:</label>
              <input type="text" id="parent-relation-type" v-model="newParentNode.relation" placeholder="请输入关系类型" required>
            </div>
            <div class="form-actions">
              <button class="action-button cancel-button" @click="showAddParentNodeModal = false">取消</button>
              <button class="action-button save-button" @click="createParentNode">创建父节点</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 更换头像模态框 -->
      <div v-if="showAvatarModal" class="modal-overlay" @click="cancelChangeAvatar">
        <div class="modal-content" @click.stop>
          <div class="modal-header">
            <h2>更换头像</h2>
            <button class="close-button" @click="cancelChangeAvatar">×</button>
          </div>
          <div class="modal-body">
            <div class="avatar-preview">
              <img v-if="selectedImage" :src="selectedImage" class="preview-image" alt="预览头像">
              <div v-else class="preview-placeholder">请选择图片</div>
            </div>
            <div class="form-actions">
              <button class="action-button cancel-button" @click="cancelChangeAvatar">取消</button>
              <button class="action-button save-button" @click="confirmChangeAvatar">确认更换</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 用户信息模态框 -->
      <div v-if="showUserInfoModal" class="modal-overlay" @click="showUserInfoModal = false">
        <div class="modal-content" @click.stop>
          <div class="modal-header">
            <h2>个人信息</h2>
            <button class="close-button" @click="showUserInfoModal = false">×</button>
          </div>
          <div class="modal-body">
            <div class="user-info-container">
              <div class="user-info-avatar" @click="viewAvatar">
                <img v-if="userAvatar" :src="userAvatar" class="info-avatar-image" alt="用户头像">
                <div v-else class="info-avatar-placeholder">👤</div>
                <div class="avatar-view-hint">点击查看大图</div>
              </div>
              <div class="user-info-details">
                <div class="info-item">
                  <label>用户名:</label>
                  <span>{{ authStore.currentUser?.username || '未登录' }}</span>
                </div>
                <div class="info-item">
                  <label>邮箱:</label>
                  <span>{{ authStore.currentUser?.email || '未设置' }}</span>
                </div>
                <div class="info-item">
                  <label>手机号:</label>
                  <span>{{ formatPhoneNumber(authStore.currentUser?.phone) }}</span>
                </div>
              </div>
            </div>
            <div class="form-actions">
              <button class="action-button save-button" @click="showUserInfoModal = false">关闭</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 头像查看模态框 -->
      <div v-if="showAvatarViewModal" class="modal-overlay" @click="closeAvatarView">
        <div class="modal-content avatar-view-modal" @click.stop>
          <div class="modal-header">
            <h2>查看头像</h2>
            <button class="close-button" @click="closeAvatarView">×</button>
          </div>
          <div class="modal-body">
            <div class="avatar-view-container">
              <img v-if="currentAvatar" :src="currentAvatar" class="avatar-view-image" alt="用户头像">
              <div v-else class="avatar-view-placeholder">无头像</div>
            </div>
            <div class="form-actions">
              <button class="action-button save-button" @click="closeAvatarView">关闭</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 注销账号确认模态框 -->
      <div v-if="showDeleteAccountModal" class="modal-overlay" @click="cancelDeleteAccount">
        <div class="modal-content delete-account-modal" @click.stop>
          <div class="modal-header">
            <h2>注销账号</h2>
            <button class="close-button" @click="cancelDeleteAccount">×</button>
          </div>
          <div class="modal-body">
            <div class="delete-account-warning">
              <div class="warning-content">
                <h3>确认注销账号</h3>
                <p class="warning-text">您确定要注销您的账号吗？此操作不可恢复，所有数据将被永久删除，包括：</p>
                <ul class="warning-list">
                  <li>您的用户信息</li>
                  <li>所有项目数据</li>
                  <li>所有节点和关系</li>
                  <li>操作历史记录</li>
                </ul>
                <p class="danger-text">请谨慎操作，此操作无法撤销！</p>
              </div>
            </div>
            <div class="form-actions delete-actions">
              <button class="action-button cancel-button" @click="cancelDeleteAccount">取消</button>
              <button class="action-button danger-button" @click="confirmDeleteAccountAction">确认注销</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 修改密码模态框 -->
      <div v-if="showChangePasswordModal" class="modal-overlay">
        <div class="modal-content">
          <div class="modal-header">
            <h2>修改密码</h2>
            <button class="close-button" @click="cancelChangePassword">×</button>
          </div>
          <div class="modal-body">
            <div v-if="changePasswordError" class="error-message">{{ changePasswordError }}</div>
            <div v-if="changePasswordSuccess" class="success-message">{{ changePasswordSuccess }}</div>
            <div class="form-group">
              <label for="old-password">旧密码</label>
              <input type="password" id="old-password" v-model="oldPassword" placeholder="请输入旧密码" class="form-input">
            </div>
            <div class="form-group">
              <label for="new-password">新密码</label>
              <input type="password" id="new-password" v-model="newPassword" placeholder="请输入新密码（8-15位，包含大小写字母和数字）" class="form-input">
            </div>
            <div class="form-group">
              <label for="confirm-password">确认新密码</label>
              <input type="password" id="confirm-password" v-model="confirmPassword" placeholder="请再次输入新密码" class="form-input">
            </div>
            <div class="form-actions">
              <button class="action-button cancel-button" @click="cancelChangePassword">取消</button>
              <button class="action-button save-button" @click="confirmChangePassword">确认修改</button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted, computed, watch } from 'vue';
import axios from 'axios';
import { useRouter } from 'vue-router';
import { useAuthStore } from '../stores/authStore';
import ProjectSidebar from './ProjectSidebar.vue';
import GraphCanvas from './GraphCanvas.vue';
import ControlPanel from './ControlPanel.vue';
import AddNodeModal from './AddNodeModal.vue';
import AddRelationModal from './AddRelationModal.vue';
import ExportModal from './ExportModal.vue';

const graphCanvasRef = ref<any>(null);
const router = useRouter();
const authStore = useAuthStore();
const showUserMenu = ref(false);

// 状态管理
const currentProject = ref<any>(null);
const graphElements = ref<any[]>([]);
const selectedNode = ref<any>(null);
const nodeRelations = ref<any[]>([]);
const allNodes = ref<any[]>([]); // 所有节点列表，用于选择目标节点
const showAddNodeModal = ref(false);
const showAddRelationModal = ref(false);
const showExportModal = ref(false);
const showEditRelationsModal = ref(false); // 修改关系模态框
const showDeleteNodeModal = ref(false); // 删除节点模态框
const loading = ref(false);
const projectLoading = ref(true); // 项目加载状态
const error = ref('');
const isEditingNode = ref(false); // 节点编辑状态
const editNodeName = ref(''); // 编辑节点名称
const showAddNodeWithRelationModal = ref(false); // 创建子节点模态框
const newChildNode = ref({
  name: '',
  relation: '包含'
});
const showAddParentNodeModal = ref(false); // 创建父节点模态框
const newParentNode = ref({
  name: '',
  relation: '包含'
});

// 头像相关
// 优先从localStorage加载用户信息，避免刷新时头像闪烁
const loadInitialAvatar = () => {
  try {
    const storedUserInfo = localStorage.getItem('userInfo');
    if (storedUserInfo) {
      const userInfo = JSON.parse(storedUserInfo);
      return userInfo.avatar || null;
    }
  } catch (error) {
    console.error('解析localStorage用户信息失败:', error);
  }
  return authStore.currentUser?.avatar || null;
};

const userAvatar = ref<string | null>(loadInitialAvatar());
const showAvatarModal = ref(false);
const fileInput = ref<HTMLInputElement | null>(null);
const selectedImage = ref<string | null>(null);

// 格式化手机号
const formatPhoneNumber = (phone: any) => {
  if (!phone || typeof phone !== 'string' || phone.length < 7) {
    return '未设置';
  }
  return phone.substring(0, 3) + '****' + phone.substring(7);
};



// 用户信息模态框
const showUserInfoModal = ref(false);
const showAvatarViewModal = ref(false);
const showDeleteAccountModal = ref(false);
const showChangePasswordModal = ref(false);
const currentLayoutMode = ref<'auto' | 'physics'>('auto');
const toggleLayout = () => {
  graphCanvasRef.value?.toggleLayoutMode();
};
const handleLayoutModeChange = (mode: 'auto' | 'physics') => {
  currentLayoutMode.value = mode;
};
const currentAvatar = ref<string | null>(null);

// 修改密码相关
const oldPassword = ref('');
const newPassword = ref('');
const confirmPassword = ref('');
const changePasswordError = ref('');
const changePasswordSuccess = ref('');

// 显示用户信息
const showUserInfo = () => {
  showUserMenu.value = false;
  showUserInfoModal.value = true;
};

// 查看头像
const viewAvatar = () => {
  currentAvatar.value = userAvatar.value;
  showAvatarViewModal.value = true;
};

// 关闭头像查看
const closeAvatarView = () => {
  showAvatarViewModal.value = false;
  currentAvatar.value = null;
};

// 新关系数据
const newRelation = ref<{ targetId: string; relation: string }>({
  targetId: '',
  relation: ''
});

// 搜索相关
const targetNodeSearch = ref('');

// 过滤目标节点
const filteredTargetNodes = computed(() => {
  if (!targetNodeSearch.value) {
    return allNodes.value;
  }
  return allNodes.value.filter(node => 
    node.name.toLowerCase().includes(targetNodeSearch.value.toLowerCase())
  );
});

// 标记是否正在执行撤销操作
let isUndoing = false;

// 加载图谱数据（根据项目ID加载对应数据）
const loadGraphData = async () => {
  loading.value = true;
  error.value = '';

  try {
    console.log('开始加载图谱数据');
    const projectId = currentProject.value?.id;
    console.log('当前项目:', currentProject.value);
    console.log('加载图谱数据，项目ID:', projectId);

    let elements: any[] = [];
    let nodes: any[] = [];
    let edges: any[] = [];

    if (projectId) {
      // 测试后端连接
      console.log('测试后端连接...');
      const testResponse = await axios.get('http://localhost:8080/api/test');
      console.log('后端连接测试:', testResponse.data);

      // 加载指定项目的数据
      const url = `http://localhost:8080/api/graph?projectId=${projectId}`;
      console.log('请求URL:', url);
      const response = await axios.get(url, {
        timeout: 60000 // 增加超时时间到60秒
      });

      console.log('响应状态:', response.status);
      console.log('响应数据:', response.data);

      ({ nodes, edges } = response.data);
      console.log('加载到数据 - 节点数:', nodes.length, '边数:', edges.length);

      // 保存所有节点列表
      allNodes.value = nodes;

      // 确保转换所有节点/边到Cytoscape格式
      const cyNodes = nodes.map(node => ({
        group: 'nodes',
        data: node
      }));

      const cyEdges = edges.map(edge => ({
        group: 'edges',
        data: edge
      }));

      elements = [...cyNodes, ...cyEdges];
    } else {
      // 没有项目时清空数据
      console.log('没有选中项目，清空图谱数据');
      allNodes.value = [];
      elements = [];
    }

    // 如果正在撤销操作，不更新graphElements，保持撤销后的状态
    if (!isUndoing) {
      graphElements.value = elements;
    }

    // 验证最终渲染的元素数量
    console.log('最终渲染元素数 - 总:', elements.length, '节点:', nodes.length, '边:', edges.length);



    // 注释掉更新项目时间的代码，避免覆盖操作历史
    if (projectId) {
      try {
        const updateResponse = await axios.put(`http://localhost:8080/api/project/${projectId}`, {
          name: currentProject.value.name,
          description: currentProject.value.description
        });
        if (updateResponse.data.success) {
                // 更新当前项目的updatedAt字段
                currentProject.value = updateResponse.data;
                console.log('项目更新时间成功');

          // 重新加载项目列表，确保ProjectSidebar显示最新的updatedAt字段
          axios.get('http://localhost:8080/api/project')
              .then(response => {
                if (response.data && response.data.length > 0) {
                  // 找到当前项目并更新
                  const updatedProject = response.data.find((p: any) => p.id === projectId);
                  if (updatedProject) {
                    currentProject.value = updatedProject;
                  }
                }
              })
              .catch(error => {
                console.error('加载项目列表失败:', error);
              });
        }
      } catch (updateError) {
        console.error('更新项目时间失败:', updateError);
      }
    }
  } catch (err: any) {
    console.error('加载图谱数据失败:', err);
    error.value = '加载图谱数据失败: ' + (err.message || '未知错误');
  } finally {
    loading.value = false;
    isUndoing = false; // 重置撤销标记
  }
};

// 将数据关联到项目的函数已移除，因为未使用

// 处理项目切换
const handleProjectChange = (project: any) => {
  currentProject.value = project;
  loadGraphData();

};

// 处理节点点击
const handleNodeClick = (nodeData: any, relations: any[]) => {
  selectedNode.value = nodeData;
  nodeRelations.value = relations;
};

// 处理节点添加
const handleNodeAdded = () => {

  loadGraphData();
  showAddNodeModal.value = false;
};

// 处理关系添加
const handleRelationAdded = () => {

  loadGraphData();
  showAddRelationModal.value = false;
};

// 打开删除节点模态框
const openDeleteNodeModal = (nodeId: string | undefined) => {
  if (!nodeId) return;
  showDeleteNodeModal.value = true;
};

// 取消删除节点
const cancelDeleteNode = () => {
  showDeleteNodeModal.value = false;
};

// 确认删除节点
const confirmDeleteNode = async () => {
  if (!selectedNode.value?.id) return;

  try {
    const projectId = currentProject.value?.id;
    const deleteResponse = await axios.delete(`http://localhost:8080/api/node/${selectedNode.value.id}`, {
      params: { projectId } // 传递项目ID
    });
    if (deleteResponse.data.success) {
      // 关闭模态框
      showDeleteNodeModal.value = false;
      // 重新加载数据
      loadGraphData();
      // 清除选中状态
      selectedNode.value = null;
    } else {
      alert(deleteResponse.data.message);
    }
  } catch (error) {
    console.error('删除节点失败:', error);
    alert('删除节点失败，请重试');
  }
};



// 开始编辑节点
const startEditNode = () => {
  if (!selectedNode.value) return;
  editNodeName.value = selectedNode.value.name;
  isEditingNode.value = true;
};

// 保存节点编辑
const saveEditNode = async () => {
  if (!editNodeName.value.trim()) {
    alert('请输入节点名称');
    return;
  }

  try {
    const projectId = currentProject.value?.id;
    const updateResponse = await axios.put(`http://localhost:8080/api/node/${selectedNode.value?.id}`, {
      name: editNodeName.value.trim(),
      projectId: projectId
    });
    if (updateResponse.data.success) {
      loadGraphData();
      selectedNode.value = null;
      isEditingNode.value = false;
    } else {
      alert(updateResponse.data.message);
    }
  } catch (error) {
    console.error('修改节点失败:', error);
    alert('修改节点失败，请重试');
  }
};

// 取消节点编辑
const cancelEditNode = () => {
  isEditingNode.value = false;
  editNodeName.value = selectedNode.value?.name;
};

// 创建子节点
const createChildNode = async () => {
  if (!newChildNode.value.name.trim() || !newChildNode.value.relation.trim()) {
    alert('请填写完整的子节点信息');
    return;
  }

  try {
    const projectId = currentProject.value?.id;
    
    // 1. 创建新节点
    const addNodeResponse = await axios.post('http://localhost:8080/api/node', {
      name: newChildNode.value.name.trim(),
      projectId: projectId
    });
    
    if (!addNodeResponse.data.success) {
      alert(addNodeResponse.data.message);
      return;
    }
    
    // 2. 建立与父节点的关系
    // 传递父节点作为source，子节点作为target，这样箭头会从父节点指向子节点
    const addRelationResponse = await axios.post('http://localhost:8080/api/relation', {
      source: selectedNode.value?.id, // 父节点
      target: addNodeResponse.data.id, // 子节点（使用实际生成的节点ID）
      relation: newChildNode.value.relation.trim(),
      projectId: projectId
    });
    
    if (addRelationResponse.data.success) {
      loadGraphData();
      showAddNodeWithRelationModal.value = false;
      // 重置表单
      newChildNode.value = {
        name: '',
        relation: '包含'
      };
    } else {
      alert(addRelationResponse.data.message);
    }
  } catch (error) {
    console.error('创建子节点失败:', error);
    alert('创建子节点失败，请重试');
  }
};

// 创建父节点
const createParentNode = async () => {
  if (!newParentNode.value.name.trim() || !newParentNode.value.relation.trim()) {
    alert('请填写完整的父节点信息');
    return;
  }

  try {
    const projectId = currentProject.value?.id;
    
    // 1. 创建新节点
    const addNodeResponse = await axios.post('http://localhost:8080/api/node', {
      name: newParentNode.value.name.trim(),
      projectId: projectId
    });
    
    if (!addNodeResponse.data.success) {
      alert(addNodeResponse.data.message);
      return;
    }
    
    // 2. 建立与子节点的关系
    // 传递新父节点作为source，原节点作为target，这样箭头会从父节点指向子节点
    const addRelationResponse = await axios.post('http://localhost:8080/api/relation', {
      source: addNodeResponse.data.id, // 新父节点（使用实际生成的节点ID）
      target: selectedNode.value?.id, // 原节点（子节点）
      relation: newParentNode.value.relation.trim(),
      projectId: projectId
    });
    
    if (addRelationResponse.data.success) {
      loadGraphData();
      showAddParentNodeModal.value = false;
      // 重置表单
      newParentNode.value = {
        name: '',
        relation: '包含'
      };
    } else {
      alert(addRelationResponse.data.message);
    }
  } catch (error) {
    console.error('创建父节点失败:', error);
    alert('创建父节点失败，请重试');
  }
};

// 删除关系
const removeRelation = async (sourceId: string | undefined, targetId: string | undefined, relation: string | undefined) => {
  if (!sourceId || !targetId || !relation) return;
  if (!confirm(`确定要删除 ${relation} 关系吗？`)) {
    return;
  }

  try {
    // 构建关系ID
    const relationId = `edge-${currentProject.value?.id}-${sourceId}-${targetId}-${relation}`;
    console.log('删除关系，ID:', relationId);
    console.log('当前项目:', currentProject.value);
    
    // 发送删除请求，包含项目ID
    const deleteResponse = await axios.delete(`http://localhost:8080/api/relation/${relationId}`, {
      params: { projectId: currentProject.value?.id }
    });
    
    console.log('删除关系响应:', deleteResponse);
    console.log('删除关系响应数据:', deleteResponse.data);
    
    if (deleteResponse.data.success) {
      console.log('删除关系成功，重新加载数据');
      // 重新加载数据
      loadGraphData();
      // 关闭模态框
      console.log('关闭修改关系模态框');
      showEditRelationsModal.value = false;
    } else {
      console.log('删除关系失败:', deleteResponse.data.message);
      alert(deleteResponse.data.message);
    }
  } catch (error) {
    console.error('删除关系失败:', error);
    alert('删除关系失败，请重试');
  }
};

// 添加新关系
const addNewRelation = async () => {
  if (!selectedNode.value || !newRelation.value.targetId || !newRelation.value.relation) {
    alert('请填写完整的关系信息');
    return;
  }

  try {
    const addResponse = await axios.post('http://localhost:8080/api/relation', {
      source: selectedNode.value?.id,
      target: newRelation.value.targetId,
      relation: newRelation.value.relation,
      projectId: currentProject.value?.id
    });

    if (addResponse.data.success) {
      // 重新加载数据
      loadGraphData();
      // 重置表单
      newRelation.value = {
        targetId: '',
        relation: ''
      };
      // 关闭模态框
      showEditRelationsModal.value = false;
    } else {
      alert(addResponse.data.message);
    }
  } catch (error) {
    console.error('添加关系失败:', error);
    alert('添加关系失败，请重试');
  }
};

// 重置视图
const resetView = () => {
  graphCanvasRef.value?.resetView();
  selectedNode.value = null;
};

// 按层级过滤
const filterByLevel = (level: number) => {
  graphCanvasRef.value?.filterByLevel(level);
};

// 搜索节点
const searchNodes = (query: string) => {
  graphCanvasRef.value?.searchNodes(query);
};

// 导出图谱
const exportGraph = (exportType: string) => {
  graphCanvasRef.value?.exportGraph(exportType);
  showExportModal.value = false;
};

// 撤销操作
const undo = async () => {
  try {
    const projectId = currentProject.value?.id;
    if (!projectId) {
      alert('请选择项目');
      return;
    }

    const response = await axios.post('http://localhost:8080/api/operation/undo', null, {
      params: { projectId }
    });

    if (response.data.success) {
      console.log('撤销操作成功');
      loadGraphData();
    } else {
      alert(response.data.message);
    }
  } catch (error) {
    console.error('撤销操作失败:', error);
    alert('撤销操作失败，请重试');
  }
};

// 重做操作
const redo = async () => {
  try {
    const projectId = currentProject.value?.id;
    if (!projectId) {
      alert('请选择项目');
      return;
    }

    const response = await axios.post('http://localhost:8080/api/operation/redo', null, {
      params: { projectId }
    });

    if (response.data.success) {
      console.log('重做操作成功');
      loadGraphData();
    } else {
      alert(response.data.message);
    }
  } catch (error) {
    console.error('重做操作失败:', error);
    alert('重做操作失败，请重试');
  }
};

// 退出登录
const logout = async () => {
  try {
    await authStore.logout();
    router.push('/login');
  } catch (error) {
    console.error('退出登录失败:', error);
  }
};

// 打开注销账号确认模态框
const confirmDeleteAccount = () => {
  showUserMenu.value = false;
  showDeleteAccountModal.value = true;
};

// 取消注销账号
const cancelDeleteAccount = () => {
  showDeleteAccountModal.value = false;
};

// 确认注销账号操作
const confirmDeleteAccountAction = async () => {
  try {
    await authStore.deleteAccount();
    router.push('/login');
  } catch (error: any) {
    console.error('注销账号失败:', error);
    alert('注销账号失败: ' + (error.message || '未知错误'));
  } finally {
    showDeleteAccountModal.value = false;
  }
};

// 切换用户菜单
const toggleUserMenu = () => {
  showUserMenu.value = !showUserMenu.value;
};

// 更改密码
const changePassword = () => {
  showUserMenu.value = false;
  // 重置表单
  oldPassword.value = '';
  newPassword.value = '';
  confirmPassword.value = '';
  changePasswordError.value = '';
  changePasswordSuccess.value = '';
  // 打开修改密码模态框
  showChangePasswordModal.value = true;
};

// 确认修改密码
const confirmChangePassword = async () => {
  // 表单验证
  if (!oldPassword.value) {
    changePasswordError.value = '请输入旧密码';
    return;
  }
  if (!newPassword.value) {
    changePasswordError.value = '请输入新密码';
    return;
  }
  if (newPassword.value.length < 8 || newPassword.value.length > 15) {
    changePasswordError.value = '新密码长度必须在8-15位之间';
    return;
  }
  if (!/^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).+$/.test(newPassword.value)) {
    changePasswordError.value = '新密码必须包含大小写字母和数字';
    return;
  }
  if (newPassword.value !== confirmPassword.value) {
    changePasswordError.value = '两次输入的密码不一致';
    return;
  }
  
  try {
    await authStore.changePassword(oldPassword.value, newPassword.value);
    changePasswordSuccess.value = '密码修改成功';
    // 3秒后关闭模态框
    setTimeout(() => {
      showChangePasswordModal.value = false;
    }, 3000);
  } catch (error: any) {
    changePasswordError.value = error.message || '密码修改失败';
  }
};

// 取消修改密码
const cancelChangePassword = () => {
  showChangePasswordModal.value = false;
  // 重置表单
  oldPassword.value = '';
  newPassword.value = '';
  confirmPassword.value = '';
  changePasswordError.value = '';
  changePasswordSuccess.value = '';
};

// 更换头像
const changeAvatar = () => {
  showUserMenu.value = false;
  // 触发文件输入框的点击
  fileInput.value?.click();
};

// 处理文件选择
const handleFileChange = (event: Event) => {
  const target = event.target as HTMLInputElement;
  if (target.files && target.files[0]) {
    const file = target.files[0];
    const reader = new FileReader();
    reader.onload = (e) => {
      selectedImage.value = e.target?.result as string;
      showAvatarModal.value = true;
    };
    reader.readAsDataURL(file);
  }
};

// 确认更换头像
const confirmChangeAvatar = async () => {
  // 上传头像到后端
  if (selectedImage.value) {
    try {
      await axios.post('http://localhost:8080/api/auth/avatar', {
        avatar: selectedImage.value
      });
      // 更新本地状态
      userAvatar.value = selectedImage.value;
      // 更新authStore中的用户信息
      if (authStore.currentUser) {
        authStore.currentUser.avatar = selectedImage.value;
      }
    } catch (error) {
      console.error('上传头像失败', error);
      alert('上传头像失败');
    }
  }
  showAvatarModal.value = false;
  // 重置文件输入
  if (fileInput.value) {
    fileInput.value.value = '';
  }
};

// 取消更换头像
const cancelChangeAvatar = () => {
  showAvatarModal.value = false;
  selectedImage.value = null;
  // 重置文件输入
  if (fileInput.value) {
    fileInput.value.value = '';
  }
};

// 处理点击页面其他地方的事件
const handleClickOutside = (event: MouseEvent) => {
  const userProfile = document.querySelector('.user-profile');
  if (userProfile && !userProfile.contains(event.target as Node)) {
    showUserMenu.value = false;
  }
};

// 初始加载
onMounted(() => {
  // 加载项目列表
  const loadUserProjects = async () => {
    projectLoading.value = true;
    try {
      if (authStore.currentUser && authStore.currentUser.id) {
        const projectResponse = await axios.get(`http://localhost:8080/api/project/user?userId=${Number(authStore.currentUser.id)}`);
        const projects = projectResponse.data;
        
        if (projects && projects.length > 0) {
          // 使用第一个项目
          const targetProject = projects[0];
          console.log('使用项目:', targetProject.name);
          currentProject.value = targetProject;
          // 加载图谱数据
          await loadGraphData();
        } else {
          // 如果没有项目，不自动创建，让用户手动创建
          console.log('没有项目，请手动创建');
          currentProject.value = null;
        }
      } else {
        console.log('用户未登录或用户ID不存在');
        currentProject.value = null;
      }
    } catch (error: any) {
      console.error('加载项目失败:', error);
      currentProject.value = null;
    } finally {
      projectLoading.value = false;
    }
  };

  // 等待authStore初始化完成后再加载项目
  setTimeout(() => {
    loadUserProjects();
  }, 100);

  // 添加点击事件监听器，点击页面其他地方关闭下拉菜单
  document.addEventListener('click', handleClickOutside);
});

// 监听用户信息变化，更新头像和项目列表
watch(() => authStore.currentUser, async (newUser) => {
  if (newUser) {
    userAvatar.value = newUser.avatar || null;
    // 用户信息变化时重新加载项目列表
    projectLoading.value = true;
    try {
      if (newUser.id) {
        const projectResponse = await axios.get(`http://localhost:8080/api/project/user?userId=${Number(newUser.id)}`);
        const projects = projectResponse.data;
        
        if (projects && projects.length > 0) {
          // 使用第一个项目
          const targetProject = projects[0];
          console.log('使用项目:', targetProject.name);
          currentProject.value = targetProject;
          // 加载图谱数据
          await loadGraphData();
        } else {
          // 如果没有项目，不自动创建，让用户手动创建
          console.log('没有项目，请手动创建');
          currentProject.value = null;
        }
      }
    } catch (error: any) {
      console.error('加载项目失败:', error);
      currentProject.value = null;
    } finally {
      projectLoading.value = false;
    }
  }
}, { deep: true });

// 组件卸载时移除事件监听器
onUnmounted(() => {
  document.removeEventListener('click', handleClickOutside);
});
</script>

<style scoped>

/* 样式部分保持不变 */
.knowledge-graph {
  width: 100vw;
  height: 100vh;
  display: flex;
  overflow: hidden;
  margin: 0;
  padding: 0;
  font-family: Arial, sans-serif;
}

.main-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  background-color: #f5f5f5;
  position: relative;
  overflow: hidden;
}

.header {
  background-color: #667eea;
  color: white;
  padding: 15px 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
  position: relative;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 15px;
}

.user-profile {
  position: relative;
}

.user-avatar {
  width: 40px;
  height: 40px;
  border: 1px solid rgba(255, 255, 255, 0.3);
  border-radius: 50%;
  background-color: rgba(255, 255, 255, 0.1);
  color: white;
  font-size: 20px;
  cursor: pointer;
  transition: all 0.3s ease;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0;
  overflow: hidden;
  outline: none;
}

.user-avatar:focus {
  outline: none;
  box-shadow: 0 0 0 2px rgba(255, 255, 255, 0.5);
}

.avatar-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
}

.file-input {
  display: none;
}

.menu-avatar-image {
  width: 48px;
  height: 48px;
  object-fit: cover;
  border-radius: 50%;
  margin-bottom: 8px;
}

.avatar-preview {
  display: flex;
  justify-content: center;
  align-items: center;
  margin-bottom: 20px;
  min-height: 200px;
  border: 2px dashed #ddd;
  border-radius: 8px;
  padding: 20px;
}

.preview-image {
  max-width: 100%;
  max-height: 200px;
  border-radius: 8px;
  object-fit: contain;
}

.preview-placeholder {
  color: #999;
  font-size: 16px;
}

.user-info-container {
  display: flex;
  gap: 20px;
  margin-bottom: 30px;
  padding: 20px;
  background-color: #f9f9f9;
  border-radius: 8px;
}

.user-info-avatar {
  width: 100px;
  height: 100px;
  border: 2px solid #667eea;
  border-radius: 50%;
  background-color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;
  cursor: pointer;
  position: relative;
  transition: all 0.3s ease;
}

.user-info-avatar:hover {
  transform: scale(1.05);
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.3);
}

.avatar-view-hint {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  background-color: rgba(0, 0, 0, 0.6);
  color: white;
  font-size: 12px;
  text-align: center;
  padding: 4px;
  opacity: 0;
  transition: opacity 0.3s ease;
}

.user-info-avatar:hover .avatar-view-hint {
  opacity: 1;
}

.avatar-view-modal {
  max-width: 500px;
}

.avatar-view-container {
  display: flex;
  justify-content: center;
  align-items: center;
  margin-bottom: 20px;
  min-height: 300px;
  background-color: #f9f9f9;
  border-radius: 8px;
  padding: 20px;
}

.avatar-view-image {
  max-width: 100%;
  max-height: 300px;
  border-radius: 8px;
  object-fit: contain;
}

.avatar-view-placeholder {
  color: #999;
  font-size: 18px;
}

/* 注销账号模态框 */
.delete-account-modal {
  max-width: 500px;
}

.delete-account-warning {
  margin-bottom: 30px;
  padding: 20px;
  background-color: #f8f9fa;
  border-radius: 8px;
  border-left: 4px solid #667eea;
}

.warning-content {
  flex: 1;
}

.warning-content h3 {
  color: #333;
  margin-top: 0;
  margin-bottom: 10px;
}

.warning-text {
  color: #666;
  margin-bottom: 15px;
  line-height: 1.5;
}

.warning-list {
  margin-bottom: 15px;
  padding-left: 20px;
  color: #666;
}

.warning-list li {
  margin-bottom: 5px;
}

.danger-text {
  color: #667eea;
  font-weight: 600;
  margin-bottom: 0;
}

.delete-actions {
  justify-content: flex-end;
  gap: 10px;
}

.danger-button {
  background-color: #667eea;
  color: white;
}

.danger-button:hover {
  background-color: #5a6fd8;
  box-shadow: 0 2px 8px rgba(102, 126, 234, 0.3);
}

.info-avatar-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
}

.info-avatar-placeholder {
  font-size: 48px;
  color: #667eea;
}

.user-info-details {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.user-info-details .info-item {
  display: flex;
  align-items: center;
  gap: 15px;
}

.user-info-details .info-item label {
  font-weight: 600;
  color: #666;
  width: 80px;
  flex-shrink: 0;
}

.user-info-details .info-item span {
  color: #333;
  font-size: 14px;
  flex: 1;
}

.user-info-container {
  display: flex;
  gap: 20px;
  margin-bottom: 30px;
  padding: 20px;
  background-color: #f9f9f9;
  border-radius: 8px;
}

.user-info-avatar {
  width: 100px;
  height: 100px;
  border: 2px solid #667eea;
  border-radius: 50%;
  background-color: #ffffff;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;
}

.info-avatar-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
}

.info-avatar-placeholder {
  font-size: 48px;
  color: #667eea;
}

.user-info-details {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.user-info-details .info-item {
  display: flex;
  align-items: center;
  gap: 15px;
}

.user-info-details .info-item label {
  font-weight: 600;
  color: #666;
  width: 80px;
  flex-shrink: 0;
}

.user-info-details .info-item span {
  color: #333;
  font-size: 14px;
  flex: 1;
}

.user-avatar:hover {
  background-color: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.5);
  transform: scale(1.05);
  box-shadow: 0 2px 8px rgba(102, 126, 234, 0.3);
}

.avatar-icon {
  font-size: 20px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.menu-header {
  padding: 16px;
  text-align: center;
}

.menu-avatar-container {
  width: 60px;
  height: 60px;
  border: 2px solid rgba(102, 126, 234, 0.3);
  border-radius: 50%;
  background-color: rgba(102, 126, 234, 0.1);
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 12px;
  overflow: hidden;
}

.menu-avatar {
  font-size: 32px;
  color: #667eea;
}

.menu-avatar-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
  border-radius: 50%;
}

.menu-username {
  font-size: 16px;
  font-weight: 600;
  color: #333;
  margin-top: 8px;
}

.username {
  font-weight: 500;
}

.user-menu {
  position: absolute;
  top: 100%;
  right: 0;
  margin-top: 8px;
  background-color: white;
  border-radius: 6px;
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.2);
  width: 200px;
  z-index: 1000;
  overflow: hidden;
}

.menu-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 12px 16px;
  width: 100%;
  text-align: left;
  border: none;
  background: none;
  font-size: 14px;
  cursor: pointer;
  transition: background-color 0.3s ease;
  color: #333;
}

.menu-item:hover {
  background-color: #f5f5f5;
}

.menu-icon {
  font-size: 16px;
}

.menu-divider {
  height: 1px;
  background-color: #e0e0e0;
  margin: 4px 0;
}

.logout-item {
  color: #333;
}

.logout-item:hover {
  background-color: #f5f5f5;
}

.danger-item {
  color: #333;
  background-color: transparent;
}

.danger-item:hover {
  background-color: #f5f5f5;
}

.title-section {
  display: flex;
  align-items: center;
}

.graph-title {
  margin: 0;
  font-size: 24px;
  font-weight: 600;
  cursor: pointer;
  display: flex;
  align-items: center;
  gap: 10px;
}

.edit-icon {
  font-size: 16px;
  opacity: 0.7;
  transition: opacity 0.3s ease;
}

.graph-title:hover .edit-icon {
  opacity: 1;
}

.graph-content {
  flex: 1;
  position: relative;
  overflow: hidden;
}

.node-info-panel {
  position: absolute;
  top: 80px;
  left: 20px;
  width: 420px;
  background-color: white;
  border-radius: 8px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.15);
  z-index: 1000;
  max-height: 550px;
  overflow-y: auto;
}

.panel-header {
  padding: 15px;
  border-bottom: 1px solid #e0e0e0;
  display: flex;
  justify-content: space-between;
  align-items: center;
  background-color: #f9f9f9;
  border-radius: 8px 8px 0 0;
}

.panel-header h3 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: #333;
}

.close-btn {
  background: none;
  border: none;
  font-size: 20px;
  cursor: pointer;
  color: #999;
  transition: color 0.3s ease;
}

.close-btn:hover {
  color: #333;
}

.panel-body {
  padding: 15px;
}

.info-item {
  margin-bottom: 10px;
  display: flex;
  align-items: center;
}

.info-item label {
  font-weight: 500;
  width: 80px;
  color: #666;
}

.info-item span {
  flex: 1;
  color: #333;
}

.info-section {
  margin-top: 20px;
  padding-top: 15px;
  border-top: 1px solid #e0e0e0;
}

.info-section h4 {
  margin: 0 0 10px 0;
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.relation-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.relation-list li {
  padding: 8px 0;
  border-bottom: 1px solid #f0f0f0;
}

.relation-list li:last-child {
  border-bottom: none;
}

.relation-type {
  font-weight: 500;
  color: #667eea;
  margin-right: 5px;
}

.relation-node {
  font-weight: 500;
  color: #333;
  margin-right: 5px;
}

.relation-label {
  font-size: 12px;
  color: #999;
}

.no-relations {
  color: #999;
  font-style: italic;
}

.info-actions {
  margin-top: 24px;
  padding-top: 15px;
  border-top: 1px solid #e0e0e0;
  display: flex;
  flex-direction: column;
  width: 100%;
}

.button-row {
  display: flex;
  gap: 16px;
  width: 100%;
  justify-content: space-between;
  margin-bottom: 20px;
}



.button-row:last-child {
  margin-bottom: 0;
}

.edit-actions {
  display: flex;
  gap: 15px;
  justify-content: flex-end;
  width: 100%;
}

.button-row button {
  flex: 1;
  text-align: center;
  padding: 12px 16px;
  font-size: 14px;
  font-weight: 500;
  border-radius: 6px;
  transition: all 0.3s ease;
}

.button-row button:hover {
  transform: translateY(-2px);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15);
}

.action-button {
  padding: 10px 20px;
  border: none;
  border-radius: 6px;
  cursor: pointer;
  font-size: 14px;
  font-weight: 500;
  transition: all 0.3s ease;
  margin-right: 0;
}

.action-button:hover {
  transform: translateY(-2px);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15);
}

.edit-button {
  background-color: #4CAF50;
  color: white;
}

.edit-node-button {
  background-color: #2196F3;
  color: white;
}

.add-node-button {
  background-color: #FF9800;
  color: white;
}

.add-parent-button {
  background-color: #9C27B0;
  color: white;
}

.save-button {
  background-color: #4CAF50;
  color: white;
}

.cancel-button {
  background-color: #9E9E9E;
  color: white;
}

.delete-button {
  background-color: #f44336;
  color: white;
}

.edit-input {
  padding: 6px 10px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 14px;
  margin-left: 10px;
  width: 150px;
}

.delete-button {
  background-color: #f56c6c !important;
  color: white !important;
}

.delete-button:hover {
  background-color: #f34b4b !important;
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

.modal-content.delete-modal {
  width: 390px;
  max-width: 90%;
}

.delete-confirm {
  margin-bottom: 15px;
}

.delete-confirm h3 {
  margin: 0 0 10px 0;
  font-size: 16px;
  font-weight: 600;
  color: #333;
}

.delete-confirm p {
  margin: 0;
  font-size: 13px;
  color: #666;
  line-height: 1.3;
}

/* 修改关系模态框样式 */
.modal-overlay {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  display: flex;
  justify-content: center;
  align-items: center;
  z-index: 1000;
}

.modal-content {
  background-color: white;
  border-radius: 8px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.15);
  width: 90%;
  max-width: 600px;
  max-height: 80vh;
  overflow-y: auto;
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
  font-size: 24px;
  color: white;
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
  background-color: rgba(255, 255, 255, 0.2);
}

.modal-body {
  padding: 20px;
}

.relation-section {
  margin-bottom: 20px;
  padding-bottom: 15px;
  border-bottom: 1px solid #e0e0e0;
}

.relation-section h4 {
  margin: 0 0 10px 0;
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.relation-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.relation-list li {
  padding: 8px 0;
  border-bottom: 1px solid #f0f0f0;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.relation-list li:last-child {
  border-bottom: none;
}

.remove-relation-btn {
  background-color: #f44336;
  color: white;
  border: none;
  border-radius: 4px;
  padding: 4px 8px;
  font-size: 12px;
  cursor: pointer;
  transition: background-color 0.3s ease;
}

.remove-relation-btn:hover {
  background-color: #d32f2f;
}

.add-relation-form {
  margin-top: 20px;
}

.add-relation-form h4 {
  margin: 0 0 15px 0;
  font-size: 14px;
  font-weight: 600;
  color: #333;
}

.form-group {
  margin-bottom: 15px;
}

.form-group label {
  display: block;
  margin-bottom: 8px;
  font-weight: 500;
  color: #666;
}

.form-group input,
.form-group select {
  width: 100%;
  padding: 10px 15px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 14px;
  box-sizing: border-box;
}

.search-container {
  position: relative;
  width: 100%;
}

.search-input {
  margin-bottom: 8px;
  width: 100%;
  padding: 8px 12px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 14px;
  box-sizing: border-box;
}

.node-select {
  max-height: 200px;
  overflow-y: auto;
  width: 100%;
  padding: 8px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 14px;
  box-sizing: border-box;
}

.form-group input:focus,
.form-group select:focus {
  outline: none;
  border-color: #667eea;
  box-shadow: 0 0 0 2px rgba(102, 126, 234, 0.2);
}

.add-relation-btn {
  background-color: #667eea;
  color: white;
  border: none;
  border-radius: 4px;
  padding: 10px 20px;
  font-size: 14px;
  cursor: pointer;
  transition: background-color 0.3s ease;
  margin-top: 10px;
}

.add-relation-btn:hover {
  background-color: #5a6fd8;
}

.form-actions {
  margin-top: 20px;
  display: flex;
  gap: 15px;
  justify-content: flex-end;
}

@media (max-width: 768px) {
  .knowledge-graph {
    flex-direction: column;
  }

  .project-sidebar {
    width: 100%;
    height: 200px;
  }

  .main-content {
    flex: 1;
  }
}
</style>