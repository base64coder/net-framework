package com.dtc.framework.web.test;

import com.dtc.framework.context.AnnotationConfigApplicationContext;
import com.dtc.framework.persistent.impl.JdbcRepository;
import com.dtc.framework.persistent.transaction.DataSourceTransactionManager;
import com.dtc.framework.persistent.transaction.annotation.Transactional;
import com.dtc.framework.persistent.transaction.interceptor.TransactionAttributeSourceAdvisor;
import com.dtc.framework.web.bind.annotation.*;
import com.dtc.framework.web.servlet.DispatcherServlet;
import com.dtc.framework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import com.dtc.framework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import com.dtc.framework.beans.annotation.Bean;
import com.dtc.framework.beans.annotation.Configuration;
import com.dtc.framework.beans.annotation.Inject;
import com.dtc.framework.beans.annotation.Component;
import com.dtc.annotations.persistence.Table;
import com.dtc.annotations.persistence.Id;
import com.dtc.annotations.persistence.Column;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.ByteArrayOutputStream;
import java.sql.Connection;
import java.sql.Statement;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class WebPersistenceIntegrationTest {

    @Test
    public void testFullStack() throws Exception {
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.register(AppConfig.class);
        context.register(UserController.class);
        context.register(UserService.class);
        // context.register(UserRepository.class); // UserRepository is registered via @Bean in AppConfig
        context.register(RequestMappingHandlerMapping.class);
        context.register(RequestMappingHandlerAdapter.class);
        context.refresh();
        
        // Init DB
        DataSource ds = context.getBean(DataSource.class);
        try (Connection conn = ds.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE users (id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(255))");
        }
        
        DispatcherServlet servlet = new DispatcherServlet(context);
        servlet.init();
        
        // 1. Create User via POST
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(request.getRequestURI()).thenReturn("/users/create");
        when(request.getContextPath()).thenReturn("");
        when(request.getMethod()).thenReturn("POST");
        when(request.getParameter("name")).thenReturn("Alice");
        
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ServletOutputStream sos = new ServletOutputStream() {
            @Override public void write(int b) { baos.write(b); }
            @Override public boolean isReady() { return true; }
            @Override public void setWriteListener(jakarta.servlet.WriteListener writeListener) {}
        };
        when(response.getOutputStream()).thenReturn(sos);
        
        servlet.service(request, response);
        
        String result = baos.toString();
        assertTrue(result.contains("Created User: Alice"));
    }
    
    @Configuration
    public static class AppConfig {
        @Bean
        public DataSource dataSource() {
            JdbcDataSource ds = new JdbcDataSource();
            ds.setURL("jdbc:h2:mem:testwebdb;DB_CLOSE_DELAY=-1");
            ds.setUser("sa");
            ds.setPassword("");
            return ds;
        }
        
        @Bean
        public DataSourceTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }
        
        @Bean
        public TransactionAttributeSourceAdvisor transactionAdvisor(DataSourceTransactionManager transactionManager) {
            return new TransactionAttributeSourceAdvisor(transactionManager);
        }
        
        @Bean
        public UserRepository userRepository(DataSource dataSource) {
            return new UserRepository(dataSource);
        }
    }
    
    @RestController
    public static class UserController {
        @Inject
        private UserService userService;
        
        @PostMapping("/users/create")
        @ResponseBody
        public String createUser(@RequestParam("name") String name) {
            userService.createUser(name);
            return "Created User: " + name;
        }
    }
    
    @Component
    public static class UserService {
        @Inject
        private UserRepository userRepository;
        
        @Transactional
        public void createUser(String name) {
            User user = new User();
            user.setName(name);
            userRepository.save(user);
        }
    }
    
    public static class UserRepository extends JdbcRepository<User, Integer> {
        public UserRepository(DataSource dataSource) {
            super(dataSource);
        }
    }
    
    @Table("users")
    public static class User {
        @Id
        private Integer id;
        
        @Column
        private String name;
        
        public User() {}
        public User(Integer id, String name) { this.id = id; this.name = name; }
        public Integer getId() { return id; }
        public void setId(Integer id) { this.id = id; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}

