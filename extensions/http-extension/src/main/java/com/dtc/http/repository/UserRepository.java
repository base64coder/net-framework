package com.dtc.http.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.api.annotations.NotNull;
import com.dtc.core.persistence.DataSourceProvider;
import com.dtc.core.persistence.impl.JdbcRepository;
import com.dtc.http.model.User;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * 用户数据访问层
 */
@Singleton
public class UserRepository extends JdbcRepository<User, Long> {
    
    private static final Logger log = LoggerFactory.getLogger(UserRepository.class);
    
    @Inject
    public UserRepository(DataSourceProvider provider) {
        super(provider);
    }
    
    /**
     * 根据邮箱查找用户
     * 注意：这是一个简化实现，实际应该使用更高效的方式
     */
    public User findByEmail(@NotNull String email) {
        // 简化实现：查询所有用户然后过滤（仅用于演示）
        // 实际生产环境应该使用自定义 SQL 查询
        return findAll().stream()
            .filter(user -> email.equals(user.getEmail()))
            .findFirst()
            .orElse(null);
    }
}
