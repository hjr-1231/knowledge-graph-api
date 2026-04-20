<template>
  <div class="control-panel">
    <div class="search-box">
      <input
          type="text"
          v-model="searchQuery"
          placeholder="搜索节点..."
          class="search-input"
          @keyup.enter="handleSearch"
      >
      <button class="search-button" @click="handleSearch">
        <span class="icon">🔍</span>
      </button>
    </div>

    <div class="control-buttons">
      <button class="control-button" @click="$emit('add-node')">
        <span class="icon">➕</span>
        <span class="text">添加节点</span>
      </button>
      <button class="control-button" @click="$emit('add-relation')">
        <span class="icon">🔗</span>
        <span class="text">添加关系</span>
      </button>
      <button class="control-button" @click="$emit('reset-view')">
        <span class="icon">🔄</span>
        <span class="text">重置视图</span>
      </button>
      <button class="control-button" @click="$emit('undo')">
        <span class="icon">↩️</span>
        <span class="text">撤销</span>
      </button>
      <button class="control-button" @click="$emit('redo')">
        <span class="icon">↪️</span>
        <span class="text">重做</span>
      </button>
      <button class="control-button" @click="$emit('export-graph')">
        <span class="icon">📤</span>
        <span class="text">导出</span>
      </button>
      <!-- 布局切换按钮 -->
      <button class="control-button layout-toggle-btn" @click="$emit('toggle-layout')">
        <span class="icon">⚡</span>
        <span class="text">{{ layoutMode === 'physics' ? '物理布局' : '自动布局' }}</span>
      </button>
    </div>

    <div class="level-filter">
      <h4 class="filter-title">层级过滤</h4>
      <div class="level-buttons">
        <button
            v-for="level in 6"
            :key="level"
            class="level-button"
            :class="{ active: selectedLevel === level }"
            @click="handleFilterByLevel(level)"
        >
          {{ level }}级
        </button>
        <button
            class="level-button"
            :class="{ active: selectedLevel === 0 }"
            @click="handleFilterByLevel(0)"
        >
          全部
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue';

defineProps<{
  layoutMode?: 'auto' | 'physics';
}>();

const emit = defineEmits<{
  'reset-view': [];
  'filter-by-level': [level: number];
  'search-nodes': [query: string];
  'export-graph': [];
  'add-node': [];
  'add-relation': [];
  'undo': [];
  'redo': [];
  'toggle-layout': [];
}>();

const searchQuery = ref('');
const selectedLevel = ref(0);

const handleSearch = () => {
  emit('search-nodes', searchQuery.value);
};

const handleFilterByLevel = (level: number) => {
  selectedLevel.value = level;
  emit('filter-by-level', level);
};
</script>

<style scoped>
.control-panel {
  display: flex;
  align-items: center;
  gap: 15px;
  flex-wrap: wrap;
}

.search-box {
  position: relative;
}

.search-input {
  padding: 8px 12px;
  border: 1px solid rgba(255, 255, 255, 0.3);
  border-radius: 20px;
  background-color: rgba(255, 255, 255, 0.1);
  color: white;
  font-size: 14px;
  width: 200px;
  transition: all 0.3s ease;
}

.search-input::placeholder {
  color: rgba(255, 255, 255, 0.7);
}

.search-input:focus {
  outline: none;
  background-color: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.5);
  width: 250px;
}

.search-button {
  position: absolute;
  right: 5px;
  top: 50%;
  transform: translateY(-50%);
  background: none;
  border: none;
  color: white;
  cursor: pointer;
  padding: 5px;
  border-radius: 50%;
  transition: background-color 0.3s ease;
}

.search-button:hover {
  background-color: rgba(255, 255, 255, 0.2);
}

.control-buttons {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.control-button {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 8px 12px;
  border: 1px solid rgba(255, 255, 255, 0.3);
  border-radius: 4px;
  background-color: rgba(255, 255, 255, 0.1);
  color: white;
  font-size: 14px;
  cursor: pointer;
  transition: all 0.3s ease;
}

.control-button:hover {
  background-color: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.5);
}



.level-filter {
  display: flex;
  align-items: center;
  gap: 10px;
}

.filter-title {
  color: white;
  font-size: 14px;
  font-weight: 500;
  margin: 0;
}

.level-buttons {
  display: flex;
  gap: 5px;
}

.level-button {
  padding: 5px 10px;
  border: 1px solid rgba(255, 255, 255, 0.3);
  border-radius: 4px;
  background-color: rgba(255, 255, 255, 0.1);
  color: white;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.3s ease;
}

.level-button:hover {
  background-color: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.5);
}

.level-button.active {
  background-color: rgba(255, 255, 255, 0.3);
  border-color: rgba(255, 255, 255, 0.7);
  font-weight: 600;
}

.icon {
  font-size: 16px;
}

.text {
  font-size: 14px;
}

@media (max-width: 768px) {
  .control-panel {
    flex-direction: column;
    align-items: flex-start;
    gap: 10px;
  }

  .control-buttons {
    flex-wrap: wrap;
  }

  .level-filter {
    flex-wrap: wrap;
  }
}
</style>