import { createRouter, createWebHistory, RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
    {
        path: '/',
        redirect: '/login',
    },
    {
        path: '/login',
        name: 'Login',
        component: () => import('../components/Login.vue'),
        meta: { requiresGuest: true, title: '登录界面' },
    },
    {
        path: '/register',
        name: 'Register',
        component: () => import('../components/Register.vue'),
        meta: { requiresGuest: true, title: '注册界面' },
    },
    {
    path: '/forgot-password',
    name: 'ForgotPassword',
    component: () => import('../components/ForgotPassword.vue'),
    meta: { requiresGuest: true, title: '忘记密码' },
  },
  {
    path: '/reset-password',
    name: 'ResetPassword',
    component: () => import('../components/ResetPassword.vue'),
    meta: { requiresGuest: true, title: '重置密码' },
  },
    {
        path: '/home',
        name: 'Home',
        component: () => import('../components/KnowledgeGraph.vue'),
        meta: { requiresAuth: true, title: '用户界面' },
    },
];

const router = createRouter({
    history: createWebHistory(),
    routes,
});

// 路由守卫
router.beforeEach((to, _from, next) => {
    // 直接从localStorage中检查token，避免使用Pinia store
    const token = localStorage.getItem('token');
    const isAuthenticated = !!token;
    
    // 更新页面标题
    if (to.meta.title) {
        document.title = `芝士兔 - ${to.meta.title}`;
    } else {
        document.title = '芝士兔';
    }
    
    // 检查是否需要认证
    if (to.meta.requiresAuth && !isAuthenticated) {
        next('/login');
    } 
    // 检查是否需要访客状态
    else if (to.meta.requiresGuest && isAuthenticated) {
        next('/home');
    } else {
        next();
    }
});

export default router;