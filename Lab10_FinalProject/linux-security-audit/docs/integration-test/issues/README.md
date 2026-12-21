# 实验九 GitHub Issues 缺陷记录

以下 3 条缺陷已提交到仓库 Issues，修复回归后已评论并关闭：

| 编号 | 标题 | 状态 | Issue 链接 |
| --- | --- | --- | --- |
| BUG-001 | 阻断原因为空时防火墙残留规则（规则泄漏） | Closed（已修复） | [#1](https://github.com/as1249/HelloWorld_test01/issues/1) |
| BUG-002 | 通知补发失败后消息被丢弃 | Closed（已修复） | [#2](https://github.com/as1249/HelloWorld_test01/issues/2) |
| BUG-003 | 同一毫秒内哈希链快照排序不稳定 | Closed（已修复） | [#3](https://github.com/as1249/HelloWorld_test01/issues/3) |

Issue 正文包含复现步骤、预期结果、实际结果、环境、修复方案与回归用例；本目录的 `BUG-*.md` 是内容备份。

## 回归验证

- BUG-001：`BlockServiceTest.blankReasonMustNotLeaveFirewallRule`、`LogAuditFlowIntegrationTest.tamperFlowFromBaselineToBlockAndReport`
- BUG-002：`NotifyTest.compositeQueuesFailedMessageAndRetries`、`NotificationIntegrationTest.highSeverityAlertIsSentAndRetriedAfterChannelRecovers`
- BUG-003：`LogAuditServiceTest.brokenChainIsDetectedAndAlerted`、`LogAuditFlowIntegrationTest.brokenChainAlertIsAggregatedInReport`
