<template>
  <div class="login-container">
    <!-- 背景装饰 -->
    <div class="background-decoration"></div>
    <div class="login-content">
      <div class="login-illustration">
        <!-- 装饰元素 -->
        <div class="decoration">
          <div class="star star-1"></div>
          <div class="star star-2"></div>
          <div class="star star-3"></div>
          <div class="circle-decoration circle-4"></div>
          <div class="circle-decoration circle-5"></div>
        </div>
        <div class="illustration-content">
          <div class="logo-container">
            <img src="../assets/export_2.png" alt="芝士兔" class="side-logo" />
          </div>
          <h2>芝士兔</h2>
          <h3>聚知成网，探智无界</h3>
        </div>
        <!-- 背景动态装饰 -->
        <div class="dynamic-background">
          <div class="circle circle-1"></div>
          <div class="circle circle-2"></div>
          <div class="circle circle-3"></div>
          <div class="circle circle-4"></div>
          <div class="connection connection-1"></div>
          <div class="connection connection-2"></div>
          <div class="connection connection-3"></div>
          <div class="connection connection-4"></div>
        </div>
      </div>
      <div class="login-form">
        <div class="form-header">
          <h2>欢迎回来</h2>
          <p class="subtitle">请登录您的账号</p>
        </div>
        <div class="form-group">
          <label for="username">用户名</label>
          <input
              type="text"
              id="username"
              v-model="username"
              placeholder="请输入用户名"
              class="form-input"
          >
        </div>
        <div class="form-group">
          <label for="password">密码</label>
          <input
              type="password"
              id="password"
              v-model="password"
              placeholder="请输入密码"
              class="form-input"
          >
        </div>
        <div class="form-group captcha-group">
          <label for="captcha">验证码</label>
          <div class="captcha-input-container">
            <input
                type="text"
                id="captcha"
                v-model="captcha"
                placeholder="请输入验证码"
                class="form-input captcha-input"
            >
            <div class="captcha-image-container">
              <img :src="captchaImage" @click="refreshCaptcha" class="captcha-image" alt="验证码">
            </div>
          </div>
        </div>
        <div class="form-options">
          <label class="checkbox-label">
            <input type="checkbox" class="form-checkbox" v-model="rememberMe">
            <span class="checkbox-text">记住我</span>
          </label>
          <router-link to="/forgot-password" class="forgot-password">忘记密码？</router-link>
        </div>
        <div class="form-actions">
          <button @click="login" class="login-btn">登录</button>
          <p class="register-link">
            还没有账号？<router-link to="/register">立即注册</router-link>
          </p>
        </div>
        <div v-if="error" class="error-message">
          {{ error }}
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { useAuthStore } from '../stores/authStore';

const router = useRouter();
const authStore = useAuthStore();

const username = ref('');
const password = ref('');
const captcha = ref('');
const captchaId = ref('');
const captchaImage = ref('');
const error = ref('');
const rememberMe = ref(false);

// 页面加载时检查是否有保存的登录信息
const loadSavedLoginInfo = () => {
  const savedUsername = sessionStorage.getItem('savedUsername');
  const savedPassword = sessionStorage.getItem('savedPassword');
  const savedRememberMe = sessionStorage.getItem('rememberMe');
  if (savedUsername) {
    username.value = savedUsername;
  }
  if (savedPassword) {
    password.value = savedPassword;
  }
  if (savedRememberMe === 'true') {
    rememberMe.value = true;
  }
};

// 调用加载函数
loadSavedLoginInfo();

// 刷新验证码
const refreshCaptcha = async () => {
  try {
    const response = await fetch('http://localhost:8080/api/auth/captcha');
    const data = await response.json();
    captchaId.value = data.captchaId;
    captchaImage.value = data.image;
  } catch (error) {
    console.error('获取验证码失败:', error);
  }
};

// 初始化验证码
refreshCaptcha();

const login = async () => {
  error.value = '';
  try {
    await authStore.login(username.value, password.value, captchaId.value, captcha.value);
    
    // 保存记住我状态
    if (rememberMe.value) {
      sessionStorage.setItem('savedUsername', username.value);
      sessionStorage.setItem('savedPassword', password.value);
      sessionStorage.setItem('rememberMe', 'true');
    } else {
      sessionStorage.removeItem('savedUsername');
      sessionStorage.removeItem('savedPassword');
      sessionStorage.removeItem('rememberMe');
    }
    
    router.push('/home');
  } catch (err: any) {
    error.value = err.message || '登录失败，请检查用户名和密码';
    // 登录失败后刷新验证码
    refreshCaptcha();
  }
};
</script>

<style>
/* 全局背景 */
body {
  margin: 0;
  padding: 0;
  font-family: Arial, sans-serif;
  background: linear-gradient(135deg, #f5f7fa 0%, #c3cfe2 100%);
  min-height: 100vh;
}
</style>

<style scoped>
.login-container {
  display: flex;
  justify-content: center;
  align-items: center;
  width: 100vw;
  height: 100vh;
  position: relative;
  overflow: hidden;
  margin: 0;
  padding: 0;
  background: linear-gradient(135deg, #f0f6ff 0%, #ffffff 100%);
}

/* 斜对角渐变背景与光影效果 */
.background-decoration {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 0;
  background: 
    radial-gradient(circle at 10% 10%, rgba(74, 108, 247, 0.15) 0%, transparent 50%),
    radial-gradient(circle at 30% 20%, rgba(74, 108, 247, 0.12) 0%, transparent 50%),
    radial-gradient(circle at 20% 40%, rgba(74, 108, 247, 0.1) 0%, transparent 50%),
    linear-gradient(135deg, rgba(240, 246, 255, 0.9) 0%, rgba(255, 255, 255, 0.9) 100%);
}

/* 光影效果 */
.login-container::before {
  content: '';
  position: absolute;
  top: -50%;
  left: -50%;
  width: 200%;
  height: 200%;
  background: 
    radial-gradient(circle at 25% 25%, rgba(255, 255, 255, 0.9) 0%, transparent 50%),
    radial-gradient(circle at 75% 75%, rgba(255, 255, 255, 0.7) 0%, transparent 50%);
  animation: lightMove 15s ease-in-out infinite;
  z-index: 0;
}

/* 光影移动动画 */
@keyframes lightMove {
  0%, 100% {
    transform: translate(0, 0) rotate(0deg);
  }
  50% {
    transform: translate(20px, 20px) rotate(5deg);
  }
}

.login-content {
  display: flex;
  background: white;
  border-radius: 20px;
  box-shadow: 0 20px 40px rgba(0, 0, 0, 0.1);
  width: 750px;
  max-width: 95%;
  min-height: 500px;
  overflow: hidden;
  position: relative;
  z-index: 1;
}

.login-illustration {
  flex: 1;
  background: linear-gradient(135deg, #4a6cf7 0%, #3a59d1 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
  position: relative;
  overflow: hidden;
}

.login-illustration::before {
  content: '';
  position: absolute;
  top: -50%;
  left: -50%;
  width: 200%;
  height: 200%;
  background: url('data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" width="100" height="100" viewBox="0 0 100 100"><circle cx="50" cy="50" r="1" fill="rgba(255,255,255,0.1)"/></svg>') repeat;
  animation: float 60s linear infinite;
  opacity: 0.3;
}

.login-illustration::after {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: radial-gradient(circle at 20% 20%, rgba(255, 255, 255, 0.1) 0%, transparent 50%),
              radial-gradient(circle at 80% 80%, rgba(255, 255, 255, 0.1) 0%, transparent 50%),
              radial-gradient(circle at 40% 70%, rgba(255, 255, 255, 0.1) 0%, transparent 50%);
  z-index: 0;
}

/* 装饰元素 */
.decoration {
  position: absolute;
  z-index: 0;
}

.star {
  position: absolute;
  background: rgba(255, 255, 255, 0.8);
  clip-path: polygon(50% 0%, 61% 35%, 98% 35%, 68% 57%, 79% 91%, 50% 70%, 21% 91%, 32% 57%, 2% 35%, 39% 35%);
  animation: twinkle 3s ease-in-out infinite;
}

.star-1 {
  width: 20px;
  height: 20px;
  top: 20%;
  left: 15%;
  animation-delay: 0s;
}

.star-2 {
  width: 16px;
  height: 16px;
  top: 60%;
  right: 20%;
  animation-delay: 1s;
}

.star-3 {
  width: 24px;
  height: 24px;
  bottom: 30%;
  left: 25%;
  animation-delay: 2s;
}

.circle-decoration {
  position: absolute;
  border: 3px solid rgba(255, 255, 255, 0.4);
  border-radius: 50%;
  animation: pulse 4s ease-in-out infinite;
}

.circle-4 {
  width: 80px;
  height: 80px;
  top: 10%;
  right: 10%;
  animation-delay: 0.5s;
}

.circle-5 {
  width: 100px;
  height: 100px;
  bottom: 10%;
  right: 15%;
  animation-delay: 1.5s;
}

/* 动画效果 */
@keyframes twinkle {
  0%, 100% {
    opacity: 0.3;
    transform: scale(1);
  }
  50% {
    opacity: 0.8;
    transform: scale(1.2);
  }
}

.illustration-content {
  text-align: center;
  color: white;
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 100%;
}

.dynamic-background {
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 0;
}

.circle {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.2);
  backdrop-filter: blur(10px);
  border: 1px solid rgba(255, 255, 255, 0.3);
  animation: pulse 3s ease-in-out infinite;
}

.circle-1 {
  width: 80px;
  height: 80px;
  top: 10%;
  left: 10%;
  animation-delay: 0s;
}

.circle-2 {
  width: 60px;
  height: 60px;
  top: 80%;
  right: 15%;
  animation-delay: 1s;
}

.circle-3 {
  width: 40px;
  height: 40px;
  bottom: 15%;
  left: 15%;
  animation-delay: 2s;
}

.circle-4 {
  width: 50px;
  height: 50px;
  bottom: 15%;
  right: 15%;
  animation-delay: 1.5s;
}

.connection {
  position: absolute;
  background: rgba(255, 255, 255, 0.4);
  height: 3px;
  transform-origin: left center;
}

.connection-1 {
  width: 100px;
  top: 20%;
  left: 20%;
  transform: rotate(20deg);
}

.connection-2 {
  width: 80px;
  top: 80%;
  right: 20%;
  transform: rotate(-30deg);
}

.connection-3 {
  width: 100px;
  bottom: 30%;
  left: 20%;
  transform: rotate(45deg);
}

.connection-4 {
  width: 80px;
  bottom: 25%;
  right: 20%;
  transform: rotate(-20deg);
}



.illustration-content h2 {
  font-size: 32px;
  font-weight: 700;
  margin-bottom: 16px;
  text-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
}

.illustration-content h3 {
  font-size: 18px;
  font-weight: 500;
  margin: 0;
  opacity: 0.9;
  text-shadow: 0 1px 2px rgba(0, 0, 0, 0.1);
}

.login-form {
  flex: 1;
  padding: 40px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.form-header {
  margin-bottom: 30px;
}

.logo-container {
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 30px;
  width: 100%;
  height: 250px;
}

.side-logo {
  width: 250px;
  height: 250px;
  object-fit: contain;
  display: block;
  max-width: 100%;
  max-height: 100%;
}

.logo h1 {
  font-size: 24px;
  font-weight: 700;
  color: #333;
  margin: 0;
}

.form-header h2 {
  font-size: 28px;
  font-weight: 600;
  color: #333;
  margin-bottom: 10px;
}

.subtitle {
  font-size: 16px;
  color: #666;
  margin: 0;
}

.form-group {
  margin-bottom: 24px;
}

label {
  display: block;
  margin-bottom: 8px;
  font-weight: 500;
  color: #666;
  font-size: 14px;
}

.form-input {
  width: 100%;
  padding: 16px 20px;
  border: 1px solid #e0e0e0;
  border-radius: 12px;
  font-size: 14px;
  box-sizing: border-box;
  transition: all 0.3s ease;
  background-color: #f9f9f9;
}

.form-input:focus {
  outline: none;
  border-color: #4a6cf7;
  box-shadow: 0 0 0 3px rgba(74, 108, 247, 0.1);
  background-color: white;
}

.form-options {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 30px;
}

.checkbox-label {
  display: flex;
  align-items: center;
  cursor: pointer;
}

.form-checkbox {
  margin-right: 8px;
  accent-color: #4a6cf7;
}

.checkbox-text {
  font-size: 14px;
  color: #666;
}

.forgot-password {
  font-size: 14px;
  color: #4a6cf7;
  text-decoration: none;
  transition: color 0.3s ease;
}

.forgot-password:hover {
  color: #3a59d1;
  text-decoration: underline;
}

/* 验证码样式 */
.captcha-group {
  margin-bottom: 24px;
}

.captcha-input-container {
  display: flex;
  gap: 10px;
}

.captcha-input {
  flex: 1;
}

.captcha-image-container {
  display: flex;
  align-items: center;
}

.captcha-image {
  width: 120px;
  height: 40px;
  cursor: pointer;
  border-radius: 8px;
  border: 1px solid #e0e0e0;
}

.captcha-image:hover {
  border-color: #4a6cf7;
}

.form-actions {
  margin-top: 10px;
}

.login-btn {
  width: 100%;
  padding: 16px;
  background: linear-gradient(135deg, #4a6cf7 0%, #3a59d1 100%);
  color: white;
  border: none;
  border-radius: 12px;
  font-size: 16px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.3s ease;
  position: relative;
  overflow: hidden;
}

.login-btn::before {
  content: '';
  position: absolute;
  top: 0;
  left: -100%;
  width: 100%;
  height: 100%;
  background: linear-gradient(90deg, transparent, rgba(255,255,255,0.2), transparent);
  transition: left 0.5s;
}

.login-btn:hover::before {
  left: 100%;
}

.login-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 8px 20px rgba(74, 108, 247, 0.4);
}

.register-link {
  text-align: center;
  margin-top: 24px;
  font-size: 14px;
  color: #666;
}

.register-link a {
  color: #4a6cf7;
  text-decoration: none;
  transition: color 0.3s ease;
  font-weight: 500;
}

.register-link a:hover {
  color: #3a59d1;
  text-decoration: underline;
}

.error-message {
  margin-top: 20px;
  padding: 14px;
  background-color: #fef0f0;
  color: #f56c6c;
  border-radius: 8px;
  font-size: 14px;
  box-shadow: 0 2px 8px rgba(245, 108, 108, 0.1);
  border-left: 4px solid #f56c6c;
}

/* 动画效果 */
@keyframes float {
  0% {
    transform: translate(0, 0) rotate(0deg);
  }
  100% {
    transform: translate(-50px, -50px) rotate(360deg);
  }
}

@keyframes pulse {
  0%, 100% {
    transform: scale(1);
    opacity: 0.2;
  }
  50% {
    transform: scale(1.1);
    opacity: 0.3;
  }
}

/* 响应式设计 */
@media (max-width: 768px) {
  .login-content {
    flex-direction: column;
    min-height: 800px;
  }
  
  .login-form {
    padding: 40px;
    order: 2;
  }
  
  .login-illustration {
    padding: 40px;
    order: 1;
  }
  
  .graph-illustration {
    width: 200px;
    height: 200px;
  }
  
  .circle-1 {
    width: 80px;
    height: 80px;
  }
  
  .circle-2 {
    width: 60px;
    height: 60px;
  }
  
  .circle-3 {
    width: 50px;
    height: 50px;
  }
}
</style>