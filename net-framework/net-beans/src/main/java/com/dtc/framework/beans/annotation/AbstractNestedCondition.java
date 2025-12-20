package com.dtc.framework.beans.annotation;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.dtc.framework.beans.context.ConditionContext;

/**
 * 抽象嵌套条件基类
 * 用于创建组合条件，支持嵌套类的条件评估
 * 
 * 参考 Spring Boot 的 AbstractNestedCondition 设计
 * 
 * @author Network Service Template
 * @since 1.0.0
 */
public abstract class AbstractNestedCondition implements Condition {
    
    private static final Logger log = LoggerFactory.getLogger(AbstractNestedCondition.class);
    
    /**
     * 评估嵌套条件
     * 子类需要实现此方法，决定如何组合嵌套条件的结果
     * 
     * @param memberOutcomes 嵌套条件的评估结果
     * @return 最终条件是否匹配
     */
    protected abstract boolean getFinalMatchOutcome(MemberMatchOutcomes memberOutcomes);
    
    @Override
    public boolean matches(ConditionContext context, AnnotatedElement metadata) {
        // 获取嵌套类（内部类）
        Class<?> conditionClass = (Class<?>) metadata;
        Class<?>[] memberClasses = conditionClass.getDeclaredClasses();
        
        if (memberClasses.length == 0) {
            log.warn("No nested classes found in {}", conditionClass.getName());
            return false;
        }
        
        // 评估所有嵌套类的条件
        List<Boolean> outcomes = new ArrayList<>();
        for (Class<?> memberClass : memberClasses) {
            boolean matched = evaluateMemberCondition(context, memberClass);
            outcomes.add(matched);
        }
        
        // 创建结果对象
        MemberMatchOutcomes memberOutcomes = new MemberMatchOutcomes(outcomes);
        
        // 由子类决定如何组合结果
        return getFinalMatchOutcome(memberOutcomes);
    }
    
    /**
     * 评估单个嵌套类的条件
     */
    private boolean evaluateMemberCondition(ConditionContext context, Class<?> memberClass) {
        try {
            // 检查嵌套类是否有 @Conditional 注解
            if (!memberClass.isAnnotationPresent(Conditional.class)) {
                log.debug("Nested class {} has no @Conditional annotation", memberClass.getName());
                return false;
            }
            
            Conditional conditional = memberClass.getAnnotation(Conditional.class);
            Class<? extends Condition> conditionClass = conditional.value();
            
            // 实例化条件并评估
            Condition condition = conditionClass.getDeclaredConstructor().newInstance();
            return condition.matches(context, memberClass);
        } catch (Exception e) {
            log.warn("Failed to evaluate nested condition: {}", memberClass.getName(), e);
            return false;
        }
    }
    
    /**
     * 嵌套条件评估结果
     */
    protected static class MemberMatchOutcomes {
        private final List<Boolean> all;
        private final List<Boolean> matches;
        private final List<Boolean> nonMatches;
        
        public MemberMatchOutcomes(List<Boolean> all) {
            this.all = new ArrayList<>(all);
            this.matches = new ArrayList<>();
            this.nonMatches = new ArrayList<>();
            
            for (Boolean outcome : all) {
                if (outcome) {
                    matches.add(outcome);
                } else {
                    nonMatches.add(outcome);
                }
            }
        }
        
        public List<Boolean> getAll() {
            return all;
        }
        
        public List<Boolean> getMatches() {
            return matches;
        }
        
        public List<Boolean> getNonMatches() {
            return nonMatches;
        }
    }
}
