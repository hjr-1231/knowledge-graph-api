import { createApp } from 'vue';
import { createPinia } from 'pinia';
import App from './App.vue';
import router from './router';
import './style.css';
import axios from 'axios';
import { useAuthStore } from './stores/authStore';

const app = createApp(App);

// 初始化Pinia
const pinia = createPinia();
app.use(pinia);

// 初始化路由
app.use(router);

// 设置axios默认配置
axios.defaults.baseURL = 'http://localhost:8080/api';

// 初始化authStore
const authStore = useAuthStore();
authStore.init();

app.mount('#app');