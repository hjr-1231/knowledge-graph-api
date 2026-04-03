import { createRouter, createWebHistory, RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
    {
        path: '/login',
        name: 'Login',
        component: () => import('../components/Login.vue'),
        meta: { requiresGuest: true },
    },
    {
        path: '/register',
        name: 'Register',
        component: () => import('../components/Register.vue'),
        meta: { requiresGuest: true },
    },
    {
        path: '/',
        name: 'Home',
        component: () => import('../components/KnowledgeGraph.vue'),
        meta: { requiresAuth: true },
    },
];

const router = createRouter({
    history: createWebHistory(),
    routes,
});

// 路由守卫
router.beforeEach((to, from, next) => {
    // 直接从localStorage中检查token，避免使用Pinia store
    const token = localStorage.getItem('token');
    const isAuthenticated = !!token;
    
    // 检查是否需要认证
    if (to.meta.requiresAuth && !isAuthenticated) {
        next('/login');
    } 
    // 检查是否需要访客状态
    else if (to.meta.requiresGuest && isAuthenticated) {
        next('/');
    } else {
        next();
    }
});

export default router;