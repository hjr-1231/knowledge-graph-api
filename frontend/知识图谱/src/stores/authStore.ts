import { defineStore } from 'pinia';
import axios from 'axios';

// 设置axios拦截器，确保每次请求都带上token
axios.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (token) {
      config.headers['Authorization'] = `Bearer ${token}`;
    }
    return config;
  },
  (error) => {
    return Promise.reject(error);
  }
);

// 设置axios响应拦截器，处理token过期等情况
axios.interceptors.response.use(
  (response) => {
    return response;
  },
  (error) => {
    if (error.response && error.response.status === 401) {
      // 清除token和用户信息
      localStorage.removeItem('token');
      delete axios.defaults.headers.common['Authorization'];
      // 可以在这里跳转到登录页面
      console.log('Token过期，需要重新登录');
    }
    return Promise.reject(error);
  }
);

interface User {
    id: string;
    username: string;
    email: string;
    phone?: string;
    avatar?: string;
}

export const useAuthStore = defineStore('auth', {
    state: () => ({
        user: null as User | null,
        token: localStorage.getItem('token') || null,
        loading: false,
    }),

    getters: {
        isAuthenticated: (state) => !!state.token,
        currentUser: (state) => state.user,
    },

    actions: {
        async login(username: string, password: string, captchaId: string, captcha: string) {
            this.loading = true;
            try {
                const response = await axios.post('http://localhost:8080/api/auth/login', {
                    username,
                    password,
                    captchaId,
                    captcha
                });
                const token = response.data.token;
                this.token = token;
                // 存储token到localStorage
                localStorage.setItem('token', token);
                // 设置axios默认请求头
                axios.defaults.headers.common['Authorization'] = `Bearer ${token}`;
                // 获取用户信息
                await this.fetchUser(username);
                return token;
            } catch (error: any) {
                throw new Error(error.response?.data || '登录失败');
            } finally {
                this.loading = false;
            }
        },

        async register(username: string, password: string, email: string, phone: string) {
            this.loading = true;
            try {
                await axios.post('http://localhost:8080/api/auth/register', {
                    username,
                    password,
                    email,
                    phone
                });
            } catch (error: any) {
                throw new Error(error.response?.data || '注册失败');
            } finally {
                this.loading = false;
            }
        },

        async fetchUser(username: string) {
            try {
                const response = await axios.get(`http://localhost:8080/api/auth/user?username=${username}`);
                this.user = response.data;
                // 存储用户信息到localStorage，包括头像
                if (this.user) {
                    localStorage.setItem('userInfo', JSON.stringify(this.user));
                }
            } catch (error) {
                console.error('获取用户信息失败', error);
            }
        },

        logout() {
            this.user = null;
            this.token = null;
            // 从localStorage清除token和用户信息
            localStorage.removeItem('token');
            localStorage.removeItem('userInfo');
            // 从axios请求头中清除token
            delete axios.defaults.headers.common['Authorization'];
        },

        async deleteAccount() {
            try {
                await axios.delete('http://localhost:8080/api/auth/delete');
                // 清除本地状态
                this.logout();
            } catch (error: any) {
                // 正确处理错误信息
                let errorMessage = '注销账号失败';
                if (error.response?.data) {
                    if (typeof error.response.data === 'string') {
                        errorMessage = error.response.data;
                    } else if (typeof error.response.data === 'object') {
                        errorMessage = JSON.stringify(error.response.data);
                    }
                } else if (error.message) {
                    errorMessage = error.message;
                }
                throw new Error(errorMessage);
            }
        },

        async changePassword(oldPassword: string, newPassword: string) {
            try {
                await axios.post('http://localhost:8080/api/auth/change-password', {
                    oldPassword,
                    newPassword
                });
            } catch (error: any) {
                // 正确处理错误信息
                let errorMessage = '修改密码失败';
                if (error.response?.data) {
                    if (typeof error.response.data === 'string') {
                        errorMessage = error.response.data;
                    } else if (typeof error.response.data === 'object') {
                        errorMessage = JSON.stringify(error.response.data);
                    }
                } else if (error.message) {
                    errorMessage = error.message;
                }
                throw new Error(errorMessage);
            }
        },

        // 初始化用户状态
        async init() {
            console.log('开始初始化authStore');
            const token = localStorage.getItem('token');
            console.log('从localStorage获取token:', token);
            if (token) {
                this.token = token;
                console.log('设置token到store:', token);
                axios.defaults.headers.common['Authorization'] = `Bearer ${token}`;
                console.log('设置axios请求头');
                
                // 首先尝试从localStorage加载用户信息，包括头像
                const storedUserInfo = localStorage.getItem('userInfo');
                if (storedUserInfo) {
                    try {
                        const userInfo = JSON.parse(storedUserInfo);
                        this.user = userInfo;
                        console.log('从localStorage加载用户信息成功:', userInfo);
                    } catch (error) {
                        console.error('解析localStorage用户信息失败:', error);
                    }
                }
                
                // 尝试从token中提取用户名
                try {
                    // 解析JWT token获取用户名
                    const payload = JSON.parse(atob(token.split('.')[1]));
                    console.log('解析token payload:', payload);
                    if (payload.sub) {
                        const username = payload.sub;
                        console.log('从token中提取用户名:', username);
                        // 获取用户信息（即使有本地缓存，也重新获取最新信息）
                        const response = await axios.get('http://localhost:8080/api/auth/user', {
                            params: { username: username }
                        });
                        // 确保id是字符串类型
                        if (response.data) {
                            response.data.id = String(response.data.id);
                        }
                        this.user = response.data;
                        console.log('获取用户信息成功:', response.data);
                        // 更新localStorage中的用户信息
                        localStorage.setItem('userInfo', JSON.stringify(this.user));
                    } else {
                        console.error('token中没有sub字段');
                        this.logout();
                    }
                } catch (error) {
                    console.error('解析token或获取用户信息失败:', error);
                    // 如果获取失败，不清除token，保持登录状态
                    // 这样至少可以保持token，避免频繁登录
                    console.log('初始化失败，但保持token');
                }
            } else {
                console.log('localStorage中没有token');
            }
        },
    },
});