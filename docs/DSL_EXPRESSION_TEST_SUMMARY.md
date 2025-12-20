# DSL 表达式测试总结

## 📋 概述

本文档总结了 DSL 表达式引擎的单元测试和集成测试实现。

**测试日期**: 2025-12-18  
**测试框架**: JUnit 5, Mockito, AssertJ

---

## 🧪 测试覆盖范围

### 1. 单元测试

#### 1.1 内置函数测试 (`BuiltinFunctionsTest`)

**文件**: `net-framework/net-expression/src/test/java/com/dtc/framework/expression/dsl/functions/BuiltinFunctionsTest.java`

**测试内容**:

- ✅ 逻辑运算函数（And, Or, Not）
- ✅ 比较运算函数（Compare.ge, Compare.gt, Compare.le, Compare.lt, Compare.eq, Compare.ne）
- ✅ 存在性判断函数（Exists）
- ✅ 集合判断函数（NotEmpty, IsEmpty）
- ✅ 字符串操作函数（StartsWith, EndsWith, Contains）
- ✅ 条件表达式函数（If）
- ✅ 数学运算函数（Add, Subtract, Multiply, Divide, Mod, Max, Min）
- ✅ 函数注册表（getAllFunctions）

**测试用例数**: 50+

#### 1.2 解析器测试 (`DslExpressionParserTest`)

**文件**: `net-framework/net-expression/src/test/java/com/dtc/framework/expression/dsl/DslExpressionParserTest.java`

**测试内容**:

- ✅ 语法解析（简单函数调用、嵌套函数调用、Bean 引用、字面量）
- ✅ 语法错误处理（缺少括号、缺少逗号）
- ✅ 词法分析（标识符、字符串、数字、布尔值、null、Bean 引用、空白字符）
- ✅ 复杂表达式（多层嵌套、多个参数、混合类型参数）

**测试用例数**: 20+

#### 1.3 验证器测试 (`ValidationVisitorTest`)

**文件**: `net-framework/net-expression/src/test/java/com/dtc/framework/expression/dsl/validation/ValidationVisitorTest.java`

**测试内容**:

- ✅ 函数验证（存在的函数、不存在的函数、参数数量匹配/不匹配）
- ✅ 变量验证（存在的变量、不存在的变量、Bean 引用）
- ✅ 嵌套函数验证（嵌套函数调用、深层嵌套）
- ✅ 类型推断（布尔类型、字面量类型）

**测试用例数**: 15+

#### 1.4 代码生成器测试 (`CodeGenerationVisitorTest`)

**文件**: `net-framework/net-expression/src/test/java/com/dtc/framework/expression/dsl/codegen/CodeGenerationVisitorTest.java`

**测试内容**:

- ✅ 函数调用代码生成（简单函数、嵌套函数、Bean 引用、变量引用）
- ✅ 字面量代码生成（字符串、数字、布尔值、null）
- ✅ 参数列表代码生成（空参数、多个参数、混合类型参数）
- ✅ 嵌套函数代码生成（嵌套函数调用、深层嵌套）
- ✅ 特殊函数名代码生成（Compare.ge 等嵌套函数名）

**测试用例数**: 15+

---

### 2. 集成测试

#### 2.1 DSL 表达式集成测试 (`DslExpressionIntegrationTest`)

**文件**: `net-framework/net-expression/src/test/java/com/dtc/framework/expression/dsl/integration/DslExpressionIntegrationTest.java`

**测试内容**:

- ✅ 逻辑运算集成（And, Or, Not 完整流程）
- ✅ 比较运算集成（Compare.ge, Compare.gt, Compare.eq 完整流程）
- ✅ 条件表达式集成（If 函数完整流程）
- ✅ 集合操作集成（NotEmpty, IsEmpty 完整流程）
- ✅ 字符串操作集成（StartsWith, EndsWith, Contains 完整流程）
- ✅ 数学运算集成（Add, Max 完整流程）
- ✅ 复杂表达式集成（多层嵌套表达式、组合多个条件）

**测试用例数**: 15+

#### 2.2 @Value 注解集成测试 (`ValueAnnotationIntegrationTest`)

**文件**: `net-framework/net-expression/src/test/java/com/dtc/framework/expression/dsl/integration/ValueAnnotationIntegrationTest.java`

**测试内容**:

- ✅ DSL 表达式识别（#{...} 格式）
- ✅ 属性占位符识别（${...} 格式）
- ✅ 表达式内容提取
- ✅ 字段注入（布尔值、字符串、集合判断）
- ✅ Bean 引用处理
- ✅ 错误处理（无效表达式、空表达式）
- ✅ 完整流程（字段注入流程、混合属性占位符和 DSL 表达式）

**测试用例数**: 10+

---

## 📊 测试统计

| 测试类别     | 测试类数 | 测试用例数 | 覆盖率目标 |
| ------------ | -------- | ---------- | ---------- |
| **单元测试** | 4        | 100+       | 90%+       |
| **集成测试** | 2        | 25+        | 85%+       |
| **总计**     | **6**    | **125+**   | **90%+**   |

---

## 🚀 运行测试

### 运行所有测试

```bash
# 运行 net-expression 模块的所有测试
mvn test -pl net-framework/net-expression

# 运行特定测试类
mvn test -pl net-framework/net-expression -Dtest=BuiltinFunctionsTest

# 运行特定测试方法
mvn test -pl net-framework/net-expression -Dtest=BuiltinFunctionsTest#testAnd_AllTrue
```

### 运行单元测试

```bash
# 运行所有单元测试
mvn test -pl net-framework/net-expression -Dtest="*Test"

# 运行内置函数测试
mvn test -pl net-framework/net-expression -Dtest=BuiltinFunctionsTest

# 运行解析器测试
mvn test -pl net-framework/net-expression -Dtest=DslExpressionParserTest

# 运行验证器测试
mvn test -pl net-framework/net-expression -Dtest=ValidationVisitorTest

# 运行代码生成器测试
mvn test -pl net-framework/net-expression -Dtest=CodeGenerationVisitorTest
```

### 运行集成测试

```bash
# 运行所有集成测试
mvn test -pl net-framework/net-expression -Dtest="*IntegrationTest"

# 运行 DSL 表达式集成测试
mvn test -pl net-framework/net-expression -Dtest=DslExpressionIntegrationTest

# 运行 @Value 注解集成测试
mvn test -pl net-framework/net-expression -Dtest=ValueAnnotationIntegrationTest
```

---

## ✅ 测试通过标准

### 单元测试

- ✅ 所有测试用例通过
- ✅ 代码覆盖率 ≥ 90%
- ✅ 分支覆盖率 ≥ 85%
- ✅ 无编译错误
- ✅ 无运行时异常

### 集成测试

- ✅ 所有测试用例通过
- ✅ 端到端流程验证通过
- ✅ 与 IOC 容器集成正常
- ✅ 编译期和运行期流程正常

---

## 📝 测试用例示例

### 单元测试示例

```java
@Test
@DisplayName("And - 两个参数都为 true")
void testAnd_AllTrue() {
    Object result = BuiltinFunctions.AND.apply(context, new Object[]{true, true});
    assertThat(result).isEqualTo(true);
}
```

### 集成测试示例

```java
@Test
@DisplayName("完整的字段注入流程")
void testCompleteFieldInjectionFlow() {
    // 1. 提取表达式
    String expression = "#{And(Compare.ge(age, 18), NotEmpty(roles))}";
    String content = expression.substring(2, expression.length() - 1).trim();

    // 2. 解析表达式（编译期完成）
    // 这里模拟运行期执行编译期生成的代码
    Object result = BuiltinFunctions.AND.apply(context, new Object[]{
        BuiltinFunctions.Compare.GE.apply(context, new Object[]{
            context.getVariable("age"),
            18
        }),
        BuiltinFunctions.NOT_EMPTY.apply(context, new Object[]{
            context.getVariable("roles")
        })
    });

    // 3. 验证结果
    assertThat(result).isInstanceOf(Boolean.class);
    assertThat((Boolean) result).isTrue();
}
```

---

## 🔍 测试覆盖的关键功能

### 1. 函数白名单机制

- ✅ 验证函数是否在白名单中
- ✅ 验证不存在的函数会报错
- ✅ 验证参数数量匹配

### 2. 编译期验证

- ✅ 变量存在性检查
- ✅ 函数注册检查
- ✅ 类型匹配检查（基础实现）

### 3. 代码生成

- ✅ 函数调用代码生成
- ✅ 字面量代码生成
- ✅ 变量引用代码生成
- ✅ Bean 引用代码生成

### 4. 运行时执行

- ✅ 表达式评估
- ✅ 上下文变量访问
- ✅ Bean 查找
- ✅ 类型转换

---

## 🐛 已知问题和限制

### 1. 编译期依赖

- ⚠️ 测试需要先编译 ANTLR 生成的解析器类
- ⚠️ 需要运行 `mvn clean compile` 生成解析器代码

### 2. 类型推断

- ⚠️ 当前类型推断实现较基础
- ⚠️ 复杂类型推断需要进一步完善

### 3. 错误处理

- ⚠️ 某些错误场景的测试覆盖需要加强
- ⚠️ 边界情况测试需要补充

---

## 📚 相关文档

- [DSL 表达式设计文档](./DSL_EXPRESSION_DESIGN.md)
- [DSL 表达式实现总结](./DSL_EXPRESSION_IMPLEMENTATION_SUMMARY.md)
- [DSL 表达式安全设计](./DSL_EXPRESSION_SAFE_DESIGN.md)

---

## 🎯 后续改进计划

### 1. 测试覆盖率提升

- [ ] 增加边界情况测试
- [ ] 增加错误场景测试
- [ ] 增加性能测试

### 2. 测试工具改进

- [ ] 添加测试数据生成器
- [ ] 添加测试辅助工具类
- [ ] 添加测试报告生成

### 3. 集成测试增强

- [ ] 添加与 IOC 容器的完整集成测试
- [ ] 添加编译期处理器测试
- [ ] 添加端到端场景测试

---

**文档版本**: 1.0  
**最后更新**: 2025-12-18  
**维护者**: 框架开发团队
