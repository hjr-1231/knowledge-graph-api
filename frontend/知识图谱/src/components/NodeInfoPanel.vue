<template>
  <div class="node-info-panel">
    <div class="panel-header">
      <h3>节点信息</h3>
      <button @click="close" class="close-button">×</button>
    </div>
    <div class="panel-content">
      <div v-if="!isEditing" class="info-item">
        <strong>名称:</strong> {{ node.name }}
      </div>
      <div v-else class="info-item">
        <strong>名称:</strong>
        <input type="text" v-model="editName" class="edit-input" placeholder="请输入节点名称">
      </div>
      <div class="info-item">
        <strong>层级:</strong> {{ node.level }}
      </div>
      <div class="info-item">
        <strong>ID:</strong> {{ node.id }}
      </div>
      
      <!-- 直接关系 -->
      <div class="relations-section">
        <h4>直接关系</h4>
        <div v-if="relations.length > 0" class="relations-list">
          <div v-for="(relation, index) in relations" :key="index" class="relation-item">
            <div><strong>{{ relation.type }}:</strong> {{ relation.nodeName }}</div>
            <div v-if="relation.relation" class="relation-type">关系: {{ relation.relation }}</div>
          </div>
        </div>
        <div v-else class="no-relations">无直接关系</div>
      </div>
    </div>
    <div class="panel-footer">
      <div v-if="!isEditing">
        <button @click="editNode" class="edit-button">
          修改节点
        </button>
        <button @click="deleteNode" class="delete-button">
          删除节点
        </button>
      </div>
      <div v-else>
        <button @click="saveNode" class="save-button">
          保存
        </button>
        <button @click="cancelEdit" class="cancel-button">
          取消
        </button>
      </div>
      <button @click="close" class="close-button-primary">
        关闭
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">

import { ref } from 'vue';

const props = defineProps<{
  node: {
    id: string;
    name: string;
    level: number;
  };
  relations: Array<{
    type: string;
    nodeName: string;
    relation: string;
  }>;
}>();

const emit = defineEmits<{
  'close': [];
  'delete-node': [nodeId: string];
  'update-node': [nodeId: string, newName: string];
}>();

const isEditing = ref(false);
const editName = ref(props.node.name);

const close = () => emit('close');
const deleteNode = () => emit('delete-node', props.node.id);

const editNode = () => {
  isEditing.value = true;
  editName.value = props.node.name;
};

const saveNode = () => {
  if (editName.value.trim()) {
    emit('update-node', props.node.id, editName.value.trim());
    isEditing.value = false;
  }
};

const cancelEdit = () => {
  isEditing.value = false;
  editName.value = props.node.name;
};
</script>

<style scoped>
.node-info-panel {
  position: absolute;
  top: 20px;
  left: 20px;
  background: white;
  padding: 15px;
  border-radius: 8px;
  box-shadow: 0 3px 10px rgba(0,0,0,0.2);
  z-index: 100;
  min-width: 300px;
  max-width: 400px;
}

.panel-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 15px;
}

.panel-header h3 {
  margin: 0;
  color: #333;
  font-size: 16px;
}

.close-button {
  background: none;
  border: none;
  font-size: 18px;
  cursor: pointer;
  color: #999;
}

.panel-content {
  margin-bottom: 20px;
}

.info-item {
  margin-bottom: 10px;
  font-size: 14px;
}

.edit-input {
  margin-left: 10px;
  padding: 4px 8px;
  border: 1px solid #ddd;
  border-radius: 4px;
  font-size: 14px;
  width: 200px;
}

.relations-section {
  margin-top: 15px;
}

.relations-section h4 {
  margin: 0 0 10px 0;
  color: #555;
  font-size: 14px;
}

.relations-list {
  max-height: 200px;
  overflow-y: auto;
  font-size: 13px;
}

.relation-item {
  margin-bottom: 8px;
  padding: 8px;
  background: #f9f9f9;
  border-radius: 4px;
}

.relation-type {
  color: #666;
  font-size: 12px;
}

.no-relations {
  color: #999;
  font-size: 13px;
}

.panel-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  align-items: center;
}

.edit-button {
  padding: 8px 16px;
  background: #3498db;
  color: white;
  border: none;
  border-radius: 5px;
  cursor: pointer;
}

.delete-button {
  padding: 8px 16px;
  background: #e74c3c;
  color: white;
  border: none;
  border-radius: 5px;
  cursor: pointer;
}

.save-button {
  padding: 8px 16px;
  background: #27ae60;
  color: white;
  border: none;
  border-radius: 5px;
  cursor: pointer;
}

.cancel-button {
  padding: 8px 16px;
  background: #95a5a6;
  color: white;
  border: none;
  border-radius: 5px;
  cursor: pointer;
}

.close-button-primary {
  padding: 8px 16px;
  background: #667eea;
  color: white;
  border: none;
  border-radius: 5px;
  cursor: pointer;
}
</style>