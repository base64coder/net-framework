package com.dtc.framework.test.aop;

import com.dtc.framework.aop.MethodBeforeAdvice;
import com.dtc.framework.aop.framework.AdvisedSupport;
import com.dtc.framework.aop.framework.DefaultAopProxyFactory;
import com.dtc.framework.aop.support.DefaultPointcutAdvisor;
import com.dtc.framework.aop.support.SingletonTargetSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ByteBuddyAopProxy 字段访问测试
 * 验证代理对象正确委托到目标对象，确保字段访问和依赖注入正常工作
 */
public class ByteBuddyAopProxyFieldAccessTest {

    @Test
    public void testProxyDelegatesToTargetObject() throws Exception {
        // 创建目标对象（有字段和依赖）
        TestServiceWithFields target = new TestServiceWithFields();
        target.setName("Original Name");
        target.setValue(100);
        
        // 创建代理
        AdvisedSupport advised = new AdvisedSupport();
        advised.setTargetSource(new SingletonTargetSource(target));
        
        Object proxy = new DefaultAopProxyFactory().createAopProxy(advised).getProxy();
        TestServiceWithFields proxyService = (TestServiceWithFields) proxy;
        
        // ✅ 验证：代理对象的方法调用应该使用目标对象的字段值
        assertEquals("Original Name", proxyService.getName());
        assertEquals(100, proxyService.getValue());
        
        // ✅ 验证：通过代理修改字段，应该修改目标对象的字段
        proxyService.setName("Modified Name");
        assertEquals("Modified Name", target.getName());
        assertEquals("Modified Name", proxyService.getName());
    }

    @Test
    public void testProxyWithAopInterceptor() throws Exception {
        TestServiceWithFields target = new TestServiceWithFields();
        target.setName("Test");
        
        boolean[] beforeCalled = new boolean[1];
        
        MethodBeforeAdvice before = (method, args, targetObj) -> {
            beforeCalled[0] = true;
            // ✅ 验证：拦截器中的 target 应该是原始目标对象
            assertSame(target, targetObj, "Interceptor should receive original target object");
        };
        
        AdvisedSupport advised = new AdvisedSupport();
        advised.setTargetSource(new SingletonTargetSource(target));
        advised.addAdvisor(new DefaultPointcutAdvisor(
                new com.dtc.framework.aop.aspectj.AspectJExpressionPointcut() {{
                    setExpression("execution(* getName(..))");
                }},
                before
        ));
        
        Object proxy = new DefaultAopProxyFactory().createAopProxy(advised).getProxy();
        TestServiceWithFields proxyService = (TestServiceWithFields) proxy;
        
        // 调用方法，应该触发拦截器
        String name = proxyService.getName();
        
        assertTrue(beforeCalled[0], "Before advice should be called");
        assertEquals("Test", name, "Method should return target object's field value");
    }

    @Test
    public void testProxyMethodInvocationUsesTargetFields() throws Exception {
        TestServiceWithFields target = new TestServiceWithFields();
        target.setName("Field Value");
        target.setValue(42);
        
        AdvisedSupport advised = new AdvisedSupport();
        advised.setTargetSource(new SingletonTargetSource(target));
        
        Object proxy = new DefaultAopProxyFactory().createAopProxy(advised).getProxy();
        TestServiceWithFields proxyService = (TestServiceWithFields) proxy;
        
        // ✅ 验证：方法调用应该使用目标对象的字段
        String result = proxyService.getCombinedInfo();
        assertEquals("Field Value:42", result);
        
        // ✅ 验证：修改后再次调用，应该反映目标对象的最新状态
        proxyService.setName("New Name");
        proxyService.setValue(99);
        result = proxyService.getCombinedInfo();
        assertEquals("New Name:99", result);
    }

    /**
     * 测试服务类（有字段）
     */
    public static class TestServiceWithFields {
        private String name;
        private int value;
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
        
        public int getValue() {
            return value;
        }
        
        public void setValue(int value) {
            this.value = value;
        }
        
        public String getCombinedInfo() {
            // 这个方法访问字段，验证代理对象是否正确委托到目标对象
            return name + ":" + value;
        }
    }
}
