<template>
  <div class="app">
    <KnowledgeGraph />
  </div>
</template>

<script setup lang="ts">
// 路由视图会根据当前路径显示对应的组件
import KnowledgeGraph from "./components/KnowledgeGraph.vue";
</script>

<style>
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

body {
  font-family: Arial, sans-serif;
  background-color: #f5f5f5;
}

.app {
  width: 100vw;
  height: 100vh;
  overflow: hidden;
}
</style>