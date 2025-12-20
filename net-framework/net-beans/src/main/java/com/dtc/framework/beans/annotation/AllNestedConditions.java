package com.dtc.framework.beans.annotation;

/**
 * 所有嵌套条件都匹配时才匹配的组合条件
 * 
 * 使用示例：
 * <pre class="code">
 * static class OnJndiAndProperty extends AllNestedConditions {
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
 * 参考 Spring Boot 的 AllNestedConditions 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public abstract class AllNestedConditions extends AbstractNestedCondition {
    
    @Override
    protected boolean getFinalMatchOutcome(MemberMatchOutcomes memberOutcomes) {
        // 所有嵌套条件都必须匹配
        return memberOutcomes.getMatches().size() == memberOutcomes.getAll().size();
    }
}
