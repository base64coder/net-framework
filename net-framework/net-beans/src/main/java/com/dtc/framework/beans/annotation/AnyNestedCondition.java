package com.dtc.framework.beans.annotation;

/**
 * 任意一个嵌套条件匹配时就匹配的组合条件
 * 
 * 使用示例：
 * <pre class="code">
 * static class OnJndiOrProperty extends AnyNestedCondition {
 * 
 *    &#064;ConditionalOnJndi()
 *    static class OnJndi {
 *    }
 * 
 *    &#064;ConditionalOnProperty("something")
 *    static class OnProperty {
 *    }
 * }
 * </pre>
 * 
 * 参考 Spring Boot 的 AnyNestedCondition 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public abstract class AnyNestedCondition extends AbstractNestedCondition {
    
    @Override
    protected boolean getFinalMatchOutcome(MemberMatchOutcomes memberOutcomes) {
        // 至少有一个嵌套条件匹配即可
        return !memberOutcomes.getMatches().isEmpty();
    }
}
