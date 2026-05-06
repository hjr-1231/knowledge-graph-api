package com.example.knowledgegraphapi.service;

import com.example.knowledgegraphapi.entity.User;
import com.example.knowledgegraphapi.entity.Project;
import com.example.knowledgegraphapi.entity.Node;
import com.example.knowledgegraphapi.entity.Edge;
import com.example.knowledgegraphapi.entity.OperationHistory;
import com.example.knowledgegraphapi.repository.UserRepository;
import com.example.knowledgegraphapi.repository.ProjectRepository;
import com.example.knowledgegraphapi.repository.NodeRepository;
import com.example.knowledgegraphapi.repository.EdgeRepository;
import com.example.knowledgegraphapi.repository.OperationHistoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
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

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private NodeRepository nodeRepository;

    @Autowired
    private EdgeRepository edgeRepository;

    @Autowired
    private OperationHistoryRepository operationHistoryRepository;

    @Autowired
    private MetricsService metricsService;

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

            // 在 return jwtUtil.generateToken(username); 之前添加：
            metricsService.recordUserLogin();
            metricsService.incrementOnlineUser();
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
     * @param phone 手机号
     * @return 用户
     */
    public User register(String username, String password, String email, String phone) {
        // 验证用户名
        if (username == null || username.isEmpty()) {
            throw new RuntimeException("用户名不能为空");
        }
        if (username.length() > 20) {
            throw new RuntimeException("用户名不能超过20位");
        }
        // 检查用户名是否已存在
        if (userRepository.existsByUsername(username)) {
            throw new RuntimeException("用户名已存在");
        }

        // 验证密码
        if (password == null || password.isEmpty()) {
            throw new RuntimeException("密码不能为空");
        }
        if (password.length() < 8 || password.length() > 15) {
            throw new RuntimeException("密码长度必须在8-15位之间");
        }
        if (!password.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$") ) {
            throw new RuntimeException("密码必须包含大小写字母和数字");
        }

        // 检查邮箱是否已存在
        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("邮箱已存在");
        }

        // 验证手机号
        if (phone == null || phone.isEmpty()) {
            throw new RuntimeException("手机号不能为空");
        }
        if (!phone.matches("^1[3-9]\\d{9}$")) {
            throw new RuntimeException("手机号格式不正确");
        }

        // 创建新用户
        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setEmail(email);
        user.setPhone(phone);

        // 在 return userRepository.save(user); 之前添加：
        metricsService.recordUserRegister();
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

    /**
     * 获取当前登录的用户名
     * @return 用户名
     */
    public String getCurrentUsername() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (principal instanceof UserDetails) {
            return ((UserDetails) principal).getUsername();
        } else {
            return principal.toString();
        }
    }

    /**
     * 更新用户头像
     * @param username 用户名
     * @param avatar 头像数据（Base64编码）
     */
    public void updateAvatar(String username, String avatar) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setAvatar(avatar);
        userRepository.save(user);
    }

    /**
     * 注销账号
     * @param username 用户名
     */
    @Transactional
    public void deleteAccount(String username) {
        // 1. 先删除用户的所有项目及其关联数据
        List<Project> projects = projectRepository.findByUserUsername(username);
        for (Project project : projects) {
            // 删除项目的操作历史
            List<OperationHistory> operationHistories = operationHistoryRepository.findByProject_ProjectId(project.getProjectId());
            if (!operationHistories.isEmpty()) {
                operationHistoryRepository.deleteByProjectId(project.getProjectId());
            }
            
            // 删除项目的边
            List<Edge> edges = edgeRepository.findByProject_ProjectId(project.getProjectId());
            if (!edges.isEmpty()) {
                edgeRepository.deleteAll(edges);
            }
            
            // 删除项目的节点
            List<Node> nodes = nodeRepository.findByProject_ProjectId(project.getProjectId());
            if (!nodes.isEmpty()) {
                nodeRepository.deleteAll(nodes);
            }
            
            // 删除项目本身
            projectRepository.delete(project);
        }
        
        // 2. 删除用户
        userRepository.deleteByUsername(username);
    }

    /**
     * 修改密码
     * @param username 用户名
     * @param oldPassword 旧密码
     * @param newPassword 新密码
     */
    public void changePassword(String username, String oldPassword, String newPassword) {
        // 验证旧密码
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // 验证旧密码是否正确
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new RuntimeException("旧密码错误");
        }
        
        // 验证新密码
        if (newPassword == null || newPassword.isEmpty()) {
            throw new RuntimeException("新密码不能为空");
        }
        if (newPassword.length() < 8 || newPassword.length() > 15) {
            throw new RuntimeException("新密码长度必须在8-15位之间");
        }
        if (!newPassword.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$") ) {
            throw new RuntimeException("新密码必须包含大小写字母和数字");
        }
        
        // 更新密码
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    /**
     * 验证用户和手机号
     * @param username 用户名
     * @param phone 手机号
     */
    public void verifyUserAndPhone(String username, String phone) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        if (!user.getPhone().equals(phone)) {
            throw new RuntimeException("手机号与用户名不匹配");
        }
    }

    /**
     * 生成验证码
     * @return 验证码
     */
    public String generateVerificationCode() {
        // 生成6位数字验证码
        return String.format("%06d", (int) (Math.random() * 1000000));
    }

    /**
     * 重置密码
     * @param username 用户名
     * @param verificationCode 验证码
     * @param newPassword 新密码
     */
    public void resetPassword(String username, String verificationCode, String newPassword) {
        // 验证用户
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        // 验证新密码
        if (newPassword == null || newPassword.isEmpty()) {
            throw new RuntimeException("新密码不能为空");
        }
        if (newPassword.length() < 8 || newPassword.length() > 15) {
            throw new RuntimeException("新密码长度必须在8-15位之间");
        }
        if (!newPassword.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$") ) {
            throw new RuntimeException("新密码必须包含大小写字母和数字");
        }
        
        // 这里应该验证验证码，暂时跳过
        
        // 更新密码
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }
}