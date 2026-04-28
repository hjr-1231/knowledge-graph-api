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

    <div class="level-filter-wrapper">
      <button class="control-button level-filter-btn" @click="showLevelMenu = !showLevelMenu">
        <span>{{ levelOptions.find(o => o.value === selectedLevel)?.label || '全部层级' }}</span>
        <span class="dropdown-arrow">▼</span>
      </button>
      <div v-if="showLevelMenu" class="level-dropdown-menu">
        <button
            v-for="option in levelOptions"
            :key="option.value"
            class="level-menu-item"
            :class="{ active: selectedLevel === option.value }"
            @click="selectLevel(option.value)"
        >
          {{ option.label }}
        </button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue';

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
const showLevelMenu = ref(false);

const levelOptions = [
  { value: 0, label: '全部层级' },
  { value: 1, label: '1级层级' },
  { value: 2, label: '2级层级' },
  { value: 3, label: '3级层级' },
  { value: 4, label: '4级层级' },
  { value: 5, label: '5级层级' },
  { value: 6, label: '其余节点' }
];

const selectLevel = (level: number) => {
  selectedLevel.value = level;
  showLevelMenu.value = false;
  emit('filter-by-level', level);
};

const handleSearch = () => {
  emit('search-nodes', searchQuery.value);
};

// 点击外部关闭下拉框
const handleClickOutside = (event: MouseEvent) => {
  const levelFilter = document.querySelector('.level-filter-wrapper');
  if (levelFilter && !levelFilter.contains(event.target as Node)) {
    showLevelMenu.value = false;
  }
};

onMounted(() => {
  document.addEventListener('click', handleClickOutside);
});

onUnmounted(() => {
  document.removeEventListener('click', handleClickOutside);
});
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



.level-filter-wrapper {
  position: relative;
}

.level-filter-btn {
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
  min-width: 100px;
  justify-content: space-between;
}

.level-filter-btn:hover {
  background-color: rgba(255, 255, 255, 0.2);
  border-color: rgba(255, 255, 255, 0.5);
}

.dropdown-arrow {
  font-size: 10px;
  opacity: 0.7;
}

.level-dropdown-menu {
  position: absolute;
  top: calc(100% + 4px);
  left: 0;
  background-color: white;
  border-radius: 6px;
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.2);
  width: 140px;
  z-index: 1000;
  overflow: hidden;
}

.level-menu-item {
  display: flex;
  align-items: center;
  padding: 10px 14px;
  width: 100%;
  text-align: left;
  border: none;
  background: none;
  font-size: 14px;
  cursor: pointer;
  transition: background-color 0.3s ease;
  color: #333;
}

.level-menu-item:hover {
  background-color: #f5f5f5;
}

.level-menu-item.active {
  background-color: rgba(102, 126, 234, 0.1);
  color: #667eea;
  font-weight: 500;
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