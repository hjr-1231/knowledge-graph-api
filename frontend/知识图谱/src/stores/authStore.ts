import { defineStore } from 'pinia';
import axios from 'axios';

interface User {
    id: number;
    username: string;
    email: string;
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
        async login(username: string, password: string) {
            this.loading = true;
            try {
                const response = await axios.post('http://localhost:8080/api/auth/login', {
                    username,
                    password,
                });
                const token = response.data.token;
                this.token = token;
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

        async register(username: string, password: string, email: string) {
            this.loading = true;
            try {
                await axios.post('http://localhost:8080/api/auth/register', {
                    username,
                    password,
                    email,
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
            } catch (error) {
                console.error('获取用户信息失败', error);
            }
        },

        logout() {
            this.user = null;
            this.token = null;
            localStorage.removeItem('token');
            delete axios.defaults.headers.common['Authorization'];
        },
    },
});