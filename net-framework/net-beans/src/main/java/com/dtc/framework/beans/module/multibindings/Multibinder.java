package com.dtc.framework.beans.module.multibindings;

import com.dtc.framework.beans.module.Binder;
import com.dtc.framework.beans.module.binder.LinkedBindingBuilder;
import java.lang.annotation.Annotation;

/**
 * 多绑定 API
 * 
 * 参照 Google Guice 的 Multibinder 设计
 * 允许绑定多个相同类型的值，然后作为完整的集合注入。
 * 
 * <p>使用示例：
 * <pre><code>
 * public class SnacksModule extends AbstractModule {
 *   protected void configure() {
 *     Multibinder&lt;Snack&gt; multibinder
 *         = Multibinder.newSetBinder(binder(), Snack.class);
 *     multibinder.addBinding().toInstance(new Twix());
 *     multibinder.addBinding().toProvider(SnickersProvider.class);
 *     multibinder.addBinding().to(Skittles.class);
 *   }
 * }
 * </code></pre>
 * 
 * <p>然后可以注入 Set&lt;Snack&gt;：
 * <pre><code>
 * class SnackMachine {
 *   {@literal @}Inject
 *   public SnackMachine(Set&lt;Snack&gt; snacks) { ... }
 * }
 * </code></pre>
 * 
 * <p><strong>重要：注入时必须能唯一定位</strong>
 * <ul>
 *   <li>如果只有一个 Bean 匹配，直接注入</li>
 *   <li>如果有多个 Bean 匹配，必须使用 @Named、@Qualifier 或 @Primary 来区分</li>
 *   <li>如果注入 Set&lt;T&gt; 或 Collection&lt;T&gt;，则注入所有匹配的 Bean</li>
 * </ul>
 * 
 * @Author Jun Liu
 * @Date 2025.12.15
 */
public class Multibinder<T> {
    
    private final RealMultibinder<T> delegate;
    
    private Multibinder(RealMultibinder<T> delegate) {
        this.delegate = delegate;
    }
    
    /**
     * 创建一个新的 Multibinder，收集指定类型的实例到 Set 中
     * 
     * @param binder Binder 实例
     * @param type 元素类型
     * @return Multibinder 实例
     */
    public static <T> Multibinder<T> newSetBinder(Binder binder, Class<T> type) {
        return newSetBinder(binder, type, null);
    }
    
    /**
     * 创建一个新的 Multibinder，使用指定的注解限定
     * 
     * @param binder Binder 实例
     * @param type 元素类型
     * @param annotationType 注解类型
     * @return Multibinder 实例
     */
    public static <T> Multibinder<T> newSetBinder(
            Binder binder, Class<T> type, Class<? extends Annotation> annotationType) {
        RealMultibinder<T> realMultibinder = RealMultibinder.newRealSetBinder(binder, type, annotationType);
        // 安装 Multibinder 作为 Module，但 configure() 会在所有绑定完成后才真正执行
        binder.install(realMultibinder);
        return new Multibinder<>(realMultibinder);
    }
    
    /**
     * 配置绑定的 Set 允许重复元素
     * 
     * @return this
     */
    public Multibinder<T> permitDuplicates() {
        delegate.permitDuplicates();
        return this;
    }
    
    /**
     * 返回一个绑定构建器，用于向 Set 中添加新元素
     * 
     * @return 绑定构建器
     */
    public LinkedBindingBuilder<T> addBinding() {
        return delegate.addBinding();
    }
}

