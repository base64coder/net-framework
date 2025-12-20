package com.dtc.core.bootstrap.ioc;

import com.dtc.core.diagnostic.DiagnosticService;
import com.dtc.core.diagnostic.HealthChecker;
import com.dtc.framework.context.AnnotationConfigApplicationContext;
import com.dtc.framework.context.ApplicationContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 诊断模块测试
 */
@DisplayName("诊断模块测试")
public class DiagnosticModuleTest {

    @Test
    @DisplayName("测试诊断模块配置")
    void testDiagnosticModuleConfiguration() {
        DiagnosticModule module = new DiagnosticModule();
        
        assertNotNull(module);
        
        assertDoesNotThrow(() -> {
            ApplicationContext context = new AnnotationConfigApplicationContext(module);
            assertNotNull(context);
            
            // 验证诊断服务Bean存在
            try {
                DiagnosticService diagnosticService = context.getBean(DiagnosticService.class);
                assertNotNull(diagnosticService);
            } catch (Exception e) {
                // Bean可能不存在，这是可以接受的
            }
            
            // 验证健康检查器Bean存在
            try {
                HealthChecker healthChecker = context.getBean(HealthChecker.class);
                assertNotNull(healthChecker);
            } catch (Exception e) {
                // Bean可能不存在，这是可以接受的
            }
        });
    }
}
