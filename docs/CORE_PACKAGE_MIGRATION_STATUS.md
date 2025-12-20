# Core 模块包迁移状态

## 迁移进度

### ✅ 已完成
- [x] 创建新的包结构（network, bootstrap.launcher, bootstrap.config, serialization.protobuf）
- [x] 迁移 http 包到 network.http（15个文件）

### 🔄 进行中
- [ ] 迁移 tcp 包到 network.tcp（5个文件）
- [ ] 迁移 udp 包到 network.udp（3个文件）
- [ ] 迁移 websocket 包到 network.websocket（3个文件）
- [ ] 迁移 mqtt 包到 network.mqtt（3个文件）
- [ ] 迁移 custom 包到 network.custom（6个文件）
- [ ] 迁移 netty 包到 network.netty（11个文件）
- [ ] 迁移 protobuf 包到 serialization.protobuf（4个文件）
- [ ] 迁移启动相关文件到 bootstrap.launcher 和 bootstrap.config
- [ ] 更新所有导入语句和引用

## 迁移策略

由于文件数量较多（约150个文件），采用分批迁移策略：

1. **网络协议包迁移**（优先级最高）
   - 使用 PowerShell 批量替换包名和导入语句
   - 使用 xcopy 复制文件到新位置
   - 保留旧文件直到所有引用更新完成

2. **更新引用**
   - 使用 grep 查找所有引用
   - 批量更新导入语句

3. **清理**
   - 删除旧目录
   - 验证编译

## 注意事项

- 迁移过程中保留旧文件，确保可以回滚
- 所有引用更新完成后才删除旧文件
- 需要更新 extensions 模块中的引用

