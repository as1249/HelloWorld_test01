# 实验九 GitHub Issues 缺陷记录

本目录按 GitHub Issue 模板整理了 3 条缺陷记录，对应实验八发现、实验九做跨模块回归验证的问题：

| 编号 | 标题 | 状态 | 回归用例 |
| --- | --- | --- | --- |
| BUG-001 | 阻断原因为空时防火墙残留规则（规则泄漏） | 已修复 | BlockServiceTest、LogAuditFlowIntegrationTest |
| BUG-002 | 通知补发失败后消息被丢弃 | 已修复 | NotifyTest、NotificationIntegrationTest |
| BUG-003 | 同一毫秒内哈希链快照排序不稳定 | 已修复 | LogAuditServiceTest、LogAuditFlowIntegrationTest |

## 在 GitHub 上提交的方法

1. 打开项目仓库 → **Issues → New issue**；
2. 标题分别填三个文件第一行的内容；
3. 正文把对应 `.md` 文件中“复现步骤 / 预期结果 / 实际结果 / 环境 / 修复方案”的内容粘进去；
4. 添加 label `bug`，指派给自己；
5. 修复验证后写一条评论“已修复，回归用例通过”，再 **Close issue**。

> 当前仓库没有单独的项目 GitHub 仓库链接时，可把这些记录保留在本目录并在报告中引用；如已在 GitHub 建仓库，按上述步骤提交即可。
