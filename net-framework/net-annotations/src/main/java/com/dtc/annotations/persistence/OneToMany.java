package com.dtc.annotations.persistence;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 一对多关联关系注解
 * 标识实体类之间的一对多关系
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
public @interface OneToMany {
    
    /**
     * 当前实体类的关联字段
     * 如果为空，则使用当前实体类的主键
     * @return 字段名
     */
    String selfField() default "";
    
    /**
     * 目标实体类的关联字段（外键）
     * @return 字段名
     */
    String targetField();
    
    /**
     * 目标实体类对应的表名
     * 如果目标实体类使用了@Table注解，可以省略
     * @return 表名
     */
    String targetTable() default "";
    
    /**
     * 是否立即加载（EAGER）还是延迟加载（LAZY）
     * @return 加载策略
     */
    FetchType fetch() default FetchType.LAZY;
    
    /**
     * 级联操作类型
     * @return 级联类型数组
     */
    CascadeType[] cascade() default {};
    
    /**
     * 查询排序
     * 例如："id DESC" 或 "createTime ASC"
     * @return 排序SQL
     */
    String orderBy() default "";
    
    /**
     * 查询时的额外条件
     * @return SQL条件
     */
    String extraCondition() default "";
    
    /**
     * 当映射为Map时，使用哪个字段作为Key
     * @return 字段名
     */
    String mapKeyField() default "";
    
    /**
     * 是否使用外键关联
     * 如果为true，使用外键关联（目标表包含外键字段）
     * 如果为false，使用中间表关联（需要配置joinTable、joinSelfColumn、joinTargetColumn）
     * 默认为false，使用中间表关联
     * @return 是否使用外键关联
     */
    boolean useForeignKey() default false;
    
    /**
     * 中间表名称（用于通过中间表维护一对多关系）
     * 当useForeignKey为false时，此字段必需
     * @return 中间表名
     */
    String joinTable() default "";
    
    /**
     * 中间表与当前表的关联字段
     * 当useForeignKey为false时，此字段必需
     * @return 字段名
     */
    String joinSelfColumn() default "";
    
    /**
     * 中间表与目标表的关联字段
     * 当useForeignKey为false时，此字段必需
     * @return 字段名
     */
    String joinTargetColumn() default "";
}
