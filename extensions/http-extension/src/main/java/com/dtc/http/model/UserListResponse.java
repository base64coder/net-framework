package com.dtc.http.model;

import java.util.List;

/**
 * 用户列表响应模型
 */
public class UserListResponse {
    
    private List<UserResponse> users;
    private int total;
    
    public UserListResponse() {}
    
    public UserListResponse(List<UserResponse> users, int total) {
        this.users = users;
        this.total = total;
    }
    
    // Getters
    public List<UserResponse> getUsers() {
        return users;
    }
    
    public void setUsers(List<UserResponse> users) {
        this.users = users;
    }
    
    public int getTotal() {
        return total;
    }
    
    public void setTotal(int total) {
        this.total = total;
    }
}
