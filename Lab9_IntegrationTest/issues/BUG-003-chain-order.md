# BUG-003 同一毫秒内哈希链快照排序不稳定

- 类型：Bug
- 优先级：高
- 状态：已修复 / Closed
- 发现阶段：单元测试（实验八），集成测试回归（实验九）
- 回归用例：`LogAuditServiceTest.brokenChainIsDetectedAndAlerted`、`LogAuditFlowIntegrationTest.brokenChainAlertIsAggregatedInReport`

## 复现步骤

1. 为同一节点、同一日志文件建立基线；
2. 在极短时间内连续执行两次 `LogAuditService.verify`，生成两条捕获快照；
3. 删除中间一条捕获快照；
4. 调用 `verifyChain` / `verify` 检查哈希链状态。

## 预期结果

删除中间快照后链校验稳定返回 false，并在 `verify` 时产生“日志哈希链校验失败”告警。

## 实际结果

连续采集落在同一毫秒时，`LogSnapshotRepository.findChain` 只按 `capturedAt` 排序，同一毫秒内的顺序取决于 `ConcurrentHashMap` 的遍历顺序，链校验结果不稳定，偶发误判。

## 环境

Windows 11 / JDK 24 / JUnit 5.11.4 / 内存仓储

## 修复方案

查询快照链时，时间相同则按快照主键（`SNAP-日期-递增序号`）排序，保证与创建顺序一致：

```java
int byTime = left.getCapturedAt().compareTo(right.getCapturedAt());
return byTime != 0 ? byTime : left.getId().compareTo(right.getId());
```

## 验证结果

修复后删除中间快照的用例稳定失败（链校验为 false），未删除时链校验稳定为 true。
