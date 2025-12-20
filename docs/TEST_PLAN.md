# net-framework 全面测试计划

## 📋 测试目标

在替换 Google Guice 之前，对 `net-framework` 进行全面的测试，确保：
1. 所有核心功能正常工作
2. Guice 兼容性功能完整
3. 性能满足要求
4. 无回归问题

## 🎯 测试范围

### 1. 单元测试（Unit Tests）

#### 1.1 IoC 容器核心功能
- [x] Bean 注册和获取
- [x] 单例和原型作用域
- [x] 依赖注入（构造器、字段、方法）
- [x] 循环依赖处理
- [ ] **Scope 功能（LazySingleton、自定义 Scope）** ⚠️ 缺失
- [ ] **BeanPostProcessor** ⚠️ 部分缺失
- [ ] **条件装配（@Conditional）** ⚠️ 部分缺失

#### 1.2 Module 系统
- [x] Module 安装
- [x] bind().to() 绑定
- [x] toInstance() 绑定
- [x] toProvider() 绑定
- [ ] **bindScope()** ⚠️ 缺失
- [ ] **requestInjection()** ⚠️ 部分缺失
- [ ] **bindInterceptor()** ⚠️ 部分缺失

#### 1.3 多绑定（Multibinding）
- [ ] **Multibinder.newSetBinder()** ⚠️ 缺失
- [ ] **addBinding()** ⚠️ 缺失
- [ ] **Set/Collection 注入** ⚠️ 缺失
- [ ] **唯一性检查（@Named、@Primary）** ⚠️ 缺失

#### 1.4 AOP 集成
- [x] AOP 代理生成
- [ ] **bindInterceptor 完整流程** ⚠️ 部分缺失
- [ ] **Pointcut 匹配** ⚠️ 部分缺失

### 2. 集成测试（Integration Tests）

#### 2.1 Guice 兼容性集成测试
- [x] 基本 Module 绑定
- [ ] **完整 Module 配置（包含所有功能）** ⚠️ 缺失
- [ ] **多个 Module 组合** ⚠️ 缺失
- [ ] **Module 安装顺序** ⚠️ 缺失

#### 2.2 复杂场景集成测试
- [x] 循环依赖
- [ ] **Scope + AOP + 多绑定组合** ⚠️ 缺失
- [ ] **requestInjection + bindInterceptor 组合** ⚠️ 缺失
- [ ] **条件装配 + Module 组合** ⚠️ 缺失

#### 2.3 生命周期集成测试
- [ ] **@PostConstruct / @PreDestroy** ⚠️ 部分缺失
- [ ] **BeanPostProcessor 链** ⚠️ 缺失
- [ ] **ApplicationContext 事件** ⚠️ 部分缺失

### 3. 性能测试（Performance Tests）

#### 3.1 Bean 创建性能
- [ ] **单例 Bean 创建性能** ⚠️ 缺失
- [ ] **原型 Bean 创建性能** ⚠️ 缺失
- [ ] **循环依赖处理性能** ⚠️ 缺失
- [ ] **与 Guice 性能对比** ⚠️ 缺失

#### 3.2 依赖注入性能
- [ ] **构造器注入性能** ⚠️ 缺失
- [ ] **字段注入性能** ⚠️ 缺失
- [ ] **方法注入性能** ⚠️ 缺失

#### 3.3 AOP 代理性能
- [ ] **代理创建性能** ⚠️ 缺失
- [ ] **拦截器执行性能** ⚠️ 缺失

#### 3.4 并发性能
- [ ] **并发 Bean 创建** ⚠️ 缺失
- [ ] **并发依赖注入** ⚠️ 缺失
- [ ] **线程安全性验证** ⚠️ 缺失

## 📝 测试实施计划

### 阶段 1：补充单元测试（优先级：P0）
1. Scope 功能测试
2. Multibinder 测试
3. requestInjection 完整测试
4. bindScope 测试
5. bindInterceptor 完整测试

### 阶段 2：集成测试（优先级：P0）
1. Guice 兼容性完整测试
2. 复杂场景组合测试
3. 生命周期集成测试

### 阶段 3：性能测试（优先级：P1）
1. Bean 创建性能测试
2. 依赖注入性能测试
3. AOP 代理性能测试
4. 并发性能测试

## ✅ 测试通过标准

1. **单元测试覆盖率**：≥ 90%
2. **集成测试**：所有关键场景通过
3. **性能测试**：与 Guice 性能相当或更好
4. **无回归**：所有现有测试通过

## 📊 测试报告

测试完成后将生成：
- 单元测试覆盖率报告（JaCoCo）
- 集成测试结果报告
- 性能测试对比报告
- 测试总结报告

---

_创建时间: 2024 年_

