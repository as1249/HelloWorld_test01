# BUG-002 通知补发失败后消息被丢弃

- 类型：Bug
- 优先级：高
- 状态：已修复 / Closed
- 发现阶段：单元测试（实验八），集成测试回归（实验九）
- 回归用例：`NotifyTest.compositeQueuesFailedMessageAndRetries`、`NotificationIntegrationTest.highSeverityAlertIsSentAndRetriedAfterChannelRecovers`

## 复现步骤

1. 构造一个发送恒失败的 `NotificationService` 替身；
2. 用 `CompositeNotifier` 包装它，调用 `send(message)`，消息进入重试队列；
3. 在渠道仍失败时调用 `retryFailed()`；
4. 再让渠道恢复，调用 `retryFailed()`。

## 预期结果

第 3 步补发失败后消息仍留在重试队列（最多重试 3 次）；第 4 步渠道恢复后补发成功。

## 实际结果

`retryFailed()` 每次 `poll` 后无论成功与否都不再入队，第 3 步后消息被直接丢弃，第 4 步无法再补发；`MAX_RETRY` 常量未被使用。

## 环境

Windows 11 / JDK 24 / JUnit 5.11.4

## 修复方案

引入 `RetryEntry`（消息 + 已重试次数）：补发失败时 `attempts++` 并重新入队，超过 `MAX_RETRY`（3 次）才放弃；补发成功则出队并计入 recovered。

## 验证结果

- 初始失败消息进入队列，`pendingRetry()==1`；
- 渠道仍失败时重试一次，队列仍为 1；
- 渠道恢复后 `retryFailed()==1`，队列清零；
- 告警仍可在告警中心查询。
