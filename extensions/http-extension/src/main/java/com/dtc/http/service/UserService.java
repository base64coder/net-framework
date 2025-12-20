package com.dtc.http.service;

import com.dtc.annotations.transaction.Transactional;
import com.dtc.http.model.User;
import com.dtc.http.repository.UserRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 用户业务服务层
 */
@Singleton
public class UserService {
    
    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    
    private final UserRepository userRepository;
    
    @Inject
    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }
    
    /**
     * 根据ID查找用户（只读事务）
     */
    @Transactional(readOnly = true)
    public User findById(Long id) {
        log.debug("Finding user by id: {}", id);
        return userRepository.findById(id);
    }
    
    /**
     * 查找所有用户（只读事务）
     * 注意：这是一个简化实现，实际应该使用数据库分页
     */
    @Transactional(readOnly = true)
    public List<User> findAll(int page, int size) {
        log.debug("Finding all users: page={}, size={}", page, size);
        List<User> allUsers = userRepository.findAll();
        int offset = page * size;
        int end = Math.min(offset + size, allUsers.size());
        if (offset >= allUsers.size()) {
            return new java.util.ArrayList<>();
        }
        return allUsers.subList(offset, end);
    }
    
    /**
     * 创建用户（写事务）
     */
    @Transactional(readOnly = false)
    public User create(String name, String email) {
        log.info("Creating user: name={}, email={}", name, email);
        User user = new User(name, email);
        return userRepository.save(user);
    }
    
    /**
     * 更新用户（写事务）
     */
    @Transactional(readOnly = false)
    public User update(Long id, String name, String email) {
        log.info("Updating user: id={}, name={}, email={}", id, name, email);
        User user = userRepository.findById(id);
        if (user == null) {
            throw new RuntimeException("User not found: " + id);
        }
        user.setName(name);
        user.setEmail(email);
        return userRepository.update(user);
    }
    
    /**
     * 删除用户（写事务）
     * 
     * @return true 如果用户存在且删除成功，false 如果用户不存在
     */
    @Transactional(readOnly = false)
    public boolean delete(Long id) {
        log.info("Deleting user: id={}", id);
        User user = userRepository.findById(id);
        if (user == null) {
            return false;
        }
        userRepository.deleteById(id);
        return true;
    }
}
