<template>
  <div class="modal-overlay" @click="closeModal">
    <div class="modal-content" @click.stop>
      <div class="modal-header">
        <h2>添加关系</h2>
        <button class="close-button" @click="closeModal">×</button>
      </div>
      <div class="modal-body">
        <form @submit.prevent="addRelation">
          <div class="form-group">
            <label for="source-node">源节点:</label>
            <div class="search-container">
              <input
                  type="text"
                  v-model="sourceSearch"
                  placeholder="搜索源节点..."
                  class="search-input"
              >
              <select
                  id="source-node"
                  v-model="sourceId"
                  required
                  class="node-select"
              >
                <option value="" disabled>请选择源节点</option>
                <option v-for="node in filteredSourceNodes" :key="node.id" :value="node.id">
                  {{ node.name }} (ID: {{ node.id }})
                </option>
              </select>
            </div>
          </div>
          <div class="form-group">
            <label for="target-node">目标节点:</label>
            <div class="search-container">
              <input
                  type="text"
                  v-model="targetSearch"
                  placeholder="搜索目标节点..."
                  class="search-input"
              >
              <select
                  id="target-node"
                  v-model="targetId"
                  required
                  class="node-select"
              >
                <option value="" disabled>请选择目标节点</option>
                <option v-for="node in filteredTargetNodes" :key="node.id" :value="node.id">
                  {{ node.name }} (ID: {{ node.id }})
                </option>
              </select>
            </div>
          </div>
          <div class="form-group">
            <label for="relation">关系类型:</label>
            <input
                type="text"
                id="relation"
                v-model="relation"
                placeholder="请输入关系类型"
                required
            >
          </div>
          <div class="form-actions">
            <button type="button" class="cancel-button" @click="closeModal">取消</button>
            <button type="submit" class="submit-button">添加</button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, computed } from 'vue';
import axios from 'axios';

const props = defineProps<{
  projectId?: string;
}>();

const emit = defineEmits<{
  'close': [];
  'relation-added': [];
}>();

const sourceId = ref('');
const targetId = ref('');
const relation = ref('');
const nodes = ref<any[]>([]);
const sourceSearch = ref('');
const targetSearch = ref('');

const closeModal = () => {
  emit('close');
};

// 过滤源节点
const filteredSourceNodes = computed(() => {
  if (!sourceSearch.value) {
    return nodes.value;
  }
  return nodes.value.filter(node => 
    node.name.toLowerCase().includes(sourceSearch.value.toLowerCase())
  );
});

// 过滤目标节点
const filteredTargetNodes = computed(() => {
  if (!targetSearch.value) {
    return nodes.value;
  }
  return nodes.value.filter(node => 
    node.name.toLowerCase().includes(targetSearch.value.toLowerCase())
  );
});

// 加载节点列表
const loadNodes = async () => {
  try {
    let response;
    if (props.projectId) {
      response = await axios.get(`http://localhost:8080/api/graph?projectId=${props.projectId}`);
    } else {
      response = await axios.get('http://localhost:8080/api/graph');
    }
    nodes.value = response.data.nodes;
  } catch (error) {
    console.error('加载节点失败:', error);
  }
};

const addRelation = async () => {
  try {
    const response = await axios.post('http://localhost:8080/api/relation', {
      source: sourceId.value,
      target: targetId.value,
      relation: relation.value,
      projectId: props.projectId
    });

    if (response.data.success) {
      emit('relation-added');
      closeModal();
    } else {
      alert(response.data.message);
    }
  } catch (error) {
    console.error('添加关系失败:', error);
    alert('添加关系失败，请重试');
  }
};

// 组件挂载时加载节点列表
onMounted(() => {
  loadNodes();
});
</script>

<style scoped>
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
  max-width: 400px;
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

.form-group {
  margin-bottom: 20px;
}

.form-group label {
  display: block;
  margin-bottom: 8px;
  font-weight: 500;
  color: #333;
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
  padding: 10px 15px;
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

.form-actions {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
  margin-top: 30px;
}

.cancel-button, .submit-button {
  padding: 10px 20px;
  border: none;
  border-radius: 4px;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.3s ease;
}

.cancel-button {
  background-color: #f0f0f0;
  color: #333;
  border: 1px solid #ddd;
}

.cancel-button:hover {
  background-color: #e0e0e0;
}

.submit-button {
  background-color: #667eea;
  color: white;
}

.submit-button:hover {
  background-color: #5a6fd8;
}
</style>