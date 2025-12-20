package com.dtc.http.controller;

import com.dtc.annotations.web.*;
import com.dtc.core.network.ResponseEntity;
import com.dtc.core.web.exception.ApiException;
import com.dtc.core.web.response.BusinessCode;
import com.dtc.http.model.*;
import com.dtc.http.service.UserService;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户 REST 控制器
 */
@RestController
@RequestMapping("/api/users")
@Singleton
public class UserController {
    
    private static final Logger log = LoggerFactory.getLogger(UserController.class);
    
    private final UserService userService;
    
    @Inject
    public UserController(UserService userService) {
        this.userService = userService;
    }
    
    /**
     * GET /api/users/{id}
     * 根据ID获取用户
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUser(@PathVariable Long id) {
        log.info("GET /api/users/{} - Getting user", id);
        User user = userService.findById(id);
        if (user == null) {
            throw new ApiException(BusinessCode.NOT_FOUND, id);
        }
        UserResponse userResponse = new UserResponse(user.getId(), user.getName(), user.getEmail());
        return ResponseEntity.ok(userResponse);
    }
    
    /**
     * GET /api/users?page=0&size=10
     * 分页获取用户列表
     */
    @GetMapping
    public ResponseEntity<UserListResponse> getUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        log.info("GET /api/users - Getting users: page={}, size={}", page, size);
        List<User> users = userService.findAll(page, size);
        List<UserResponse> userResponses = users.stream()
            .map(u -> new UserResponse(u.getId(), u.getName(), u.getEmail()))
            .collect(Collectors.toList());
        UserListResponse listResponse = new UserListResponse(userResponses, userResponses.size());
        return ResponseEntity.ok(listResponse);
    }
    
    /**
     * POST /api/users
     * 创建新用户
     */
    @PostMapping
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody UserRequest request) {
        log.info("POST /api/users - Creating user: {}", request);
        User user = userService.create(request.getName(), request.getEmail());
        UserResponse userResponse = new UserResponse(user.getId(), user.getName(), user.getEmail());
        return new ResponseEntity.Builder<UserResponse>()
            .created()
            .body(userResponse)
            .message("USER_CREATED")
            .build();
    }
    
    /**
     * PUT /api/users/{id}
     * 更新用户
     */
    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UserRequest request) {
        log.info("PUT /api/users/{} - Updating user: {}", id, request);
        User user = userService.update(id, request.getName(), request.getEmail());
        if (user == null) {
            throw new ApiException(BusinessCode.NOT_FOUND, id);
        }
        UserResponse userResponse = new UserResponse(user.getId(), user.getName(), user.getEmail());
        return new ResponseEntity.Builder<UserResponse>()
            .ok()
            .body(userResponse)
            .message("USER_UPDATED")
            .build();
    }
    
    /**
     * DELETE /api/users/{id}
     * 删除用户
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        log.info("DELETE /api/users/{} - Deleting user", id);
        boolean deleted = userService.delete(id);
        if (!deleted) {
            throw new ApiException(BusinessCode.NOT_FOUND, id);
        }
        return new ResponseEntity.Builder<Void>()
            .ok()
            .message("USER_DELETED")
            .build();
    }
}
