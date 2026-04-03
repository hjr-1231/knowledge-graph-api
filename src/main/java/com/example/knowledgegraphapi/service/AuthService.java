package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.entity.User;
import com.example.knowledgegraphapi.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class AuthService {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * 登录
     * @param username 用户名
     * @param password 密码
     * @return token
     * @throws AuthenticationException 认证失败时抛出异常
     */
    public String login(String username, String password) throws AuthenticationException {
        try {
            // 认证用户
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password)
            );

            // 生成token
            return jwtUtil.generateToken(username);
        } catch (Exception e) {
            e.printStackTrace();
            throw e;
        }
    }

    /**
     * 注册
     * @param username 用户名
     * @param password 密码
     * @param email 邮箱
     * @return 用户
     */
    public User register(String username, String password, String email) {
        // 检查用户名是否已存在
        if (userRepository.existsByUsername(username)) {
            throw new RuntimeException("Username already exists");
        }

        // 检查邮箱是否已存在
        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("Email already exists");
        }

        // 创建新用户
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setEmail(email);

        // 保存用户
        return userRepository.save(user);
    }

    /**
     * 根据用户名获取用户
     * @param username 用户名
     * @return 用户
     */
    public Optional<User> getUserByUsername(String username) {
        return userRepository.findByUsername(username);
    }
}