package com.dtc.http.model;

import com.dtc.annotations.persistence.Id;
import com.dtc.annotations.persistence.Table;

/**
 * 用户实体类
 */
@Table(value = "users")
public class User {
    
    @Id(keyType = Id.KeyType.AUTO)
    private Long id;
    
    private String name;
    private String email;
    
    // 构造函数
    public User() {}
    
    public User(String name, String email) {
        this.name = name;
        this.email = email;
    }
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getEmail() {
        return email;
    }
    
    public void setEmail(String email) {
        this.email = email;
    }
    
    @Override
    public String toString() {
        return "User{" +
                "id=" + id +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                '}';
    }
}
