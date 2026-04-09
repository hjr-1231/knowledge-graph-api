package com.example.knowledgegraphapi.controller;

import com.example.knowledgegraphapi.entity.User;
import com.example.knowledgegraphapi.service.AuthService;
import com.example.knowledgegraphapi.service.CaptchaService;
import com.example.knowledgegraphapi.service.CacheKeyManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.redis.core.RedisTemplate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private CaptchaService captchaService;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    /**
     * 登录
     * @param loginData 登录数据
     * @return token
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> loginData) {
        String username = loginData.get("username");
        String password = loginData.get("password");
        String captchaId = loginData.get("captchaId");
        String captcha = loginData.get("captcha");

        try {
            // 验证验证码
            if (captchaId == null || captcha == null) {
                return ResponseEntity.badRequest().body("验证码不能为空");
            }

            // 从Redis获取验证码
            String actualCaptcha = redisTemplate.opsForValue().get(CacheKeyManager.getCaptchaKey(captchaId));
            if (actualCaptcha == null) {
                return ResponseEntity.badRequest().body("验证码已过期");
            }

            // 验证验证码
            if (!captcha.equalsIgnoreCase(actualCaptcha)) {
                return ResponseEntity.badRequest().body("验证码错误");
            }

            // 验证码验证通过后删除
            redisTemplate.delete(CacheKeyManager.getCaptchaKey(captchaId));

            // 登录验证
            String token = authService.login(username, password);
            Map<String, String> response = new HashMap<>();
            response.put("token", token);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("用户名或密码错误");
        }
    }

    /**
     * 注册
     * @param registerData 注册数据
     * @return 用户信息
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestBody Map<String, String> registerData) {
        String username = registerData.get("username");
        String password = registerData.get("password");
        String email = registerData.get("email");
        String phone = registerData.get("phone");

        try {
            User user = authService.register(username, password, email, phone);
            return ResponseEntity.ok(user);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    /**
     * 获取当前用户信息
     * @param username 用户名
     * @return 用户信息
     */
    @GetMapping("/user")
    public ResponseEntity<?> getUser(@RequestParam String username) {
        return authService.getUserByUsername(username)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * 上传头像
     * @param avatarData 头像数据
     * @return 成功信息
     */
    @PostMapping("/avatar")
    public ResponseEntity<?> uploadAvatar(@RequestBody Map<String, String> avatarData) {
        try {
            String avatar = avatarData.get("avatar");
            // 从JWT中获取当前用户
            String username = authService.getCurrentUsername();
            authService.updateAvatar(username, avatar);
            return ResponseEntity.ok().body("Avatar updated successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to update avatar: " + e.getMessage());
        }
    }

    /**
     * 注销账号
     * @return 成功信息
     */
    @DeleteMapping("/delete")
    public ResponseEntity<?> deleteAccount() {
        try {
            // 从JWT中获取当前用户
            String username = authService.getCurrentUsername();
            authService.deleteAccount(username);
            return ResponseEntity.ok().body("Account deleted successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to delete account: " + e.getMessage());
        }
    }

    /**
     * 获取验证码
     * @return 验证码图片和验证码ID
     */
    @GetMapping("/captcha")
    public ResponseEntity<?> getCaptcha() {
        try {
            // 生成验证码
            String[] captchaData = captchaService.generateCaptcha();
            String captchaText = captchaData[0];
            String imageBase64 = captchaData[1];

            // 生成验证码ID
            String captchaId = UUID.randomUUID().toString();

            // 将验证码存储到Redis，设置过期时间
            redisTemplate.opsForValue().set(CacheKeyManager.getCaptchaKey(captchaId), captchaText, CacheKeyManager.CAPTCHA_EXPIRY_SECONDS, TimeUnit.SECONDS);

            // 返回验证码图片和ID
            Map<String, String> response = new HashMap<>();
            response.put("captchaId", captchaId);
            response.put("image", "data:image/png;base64," + imageBase64);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to generate captcha: " + e.getMessage());
        }
    }

    /**
     * 修改密码
     * @param passwordData 密码数据
     * @return 成功信息
     */
    @PostMapping("/change-password")
    public ResponseEntity<?> changePassword(@RequestBody Map<String, String> passwordData) {
        String oldPassword = passwordData.get("oldPassword");
        String newPassword = passwordData.get("newPassword");

        try {
            // 从JWT中获取当前用户
            String username = authService.getCurrentUsername();
            authService.changePassword(username, oldPassword, newPassword);
            return ResponseEntity.ok().body("Password changed successfully");
        } catch (Exception e) {
            return ResponseEntity.badRequest().body("Failed to change password: " + e.getMessage());
        }
    }

    /**
     * 忘记密码
     * @param forgotPasswordData 忘记密码数据
     * @return 成功信息
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody Map<String, String> forgotPasswordData) {
        String username = forgotPasswordData.get("username");
        String phone = forgotPasswordData.get("phone");
        String captchaId = forgotPasswordData.get("captchaId");
        String captcha = forgotPasswordData.get("captcha");

        try {
            // 验证验证码
            if (captchaId == null || captcha == null) {
                return ResponseEntity.badRequest().body("验证码不能为空");
            }

            // 从Redis获取验证码
            String actualCaptcha = redisTemplate.opsForValue().get(CacheKeyManager.getCaptchaKey(captchaId));
            if (actualCaptcha == null) {
                return ResponseEntity.badRequest().body("验证码已过期");
            }

            // 验证验证码
            if (!captcha.equalsIgnoreCase(actualCaptcha)) {
                return ResponseEntity.badRequest().body("验证码错误");
            }

            // 验证码验证通过后删除
            redisTemplate.delete(CacheKeyManager.getCaptchaKey(captchaId));

            // 验证用户和手机号
            authService.verifyUserAndPhone(username, phone);

            // 生成并发送验证码到手机
            String verificationCode = authService.generateVerificationCode();
            
            // 将验证码存储到Redis，设置过期时间
            redisTemplate.opsForValue().set(CacheKeyManager.getVerificationKey(username), verificationCode, CacheKeyManager.VERIFICATION_EXPIRY_SECONDS, TimeUnit.SECONDS);
            
            // 这里应该调用短信服务发送验证码，暂时模拟
            System.out.println("验证码: " + verificationCode + " 已发送到手机: " + phone);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "验证码已发送到您的手机，请查收");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }

    /**
     * 重置密码
     * @param resetPasswordData 重置密码数据
     * @return 成功信息
     */
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody Map<String, String> resetPasswordData) {
        String username = resetPasswordData.get("username");
        String phone = resetPasswordData.get("phone");
        String newPassword = resetPasswordData.get("newPassword");

        try {
            // 验证用户和手机号
            authService.verifyUserAndPhone(username, phone);

            // 重置密码
            authService.resetPassword(username, null, newPassword);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "密码重置成功");
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", e.getMessage());
            return ResponseEntity.badRequest().body(response);
        }
    }
}