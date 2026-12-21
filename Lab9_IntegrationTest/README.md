# 实验九 集成测试

- 测试框架：JUnit 5.11.4；覆盖率工具：JaCoCo 0.8.13
- 集成对象：真实内存仓储 + 真实 Service；外部边界使用 MockFirewallGateway（防火墙）与 RecordingNotifier/CompositeNotifier（通知）

## 测试范围

新增 5 个集成测试类、21 个集成测试用例：

| 测试类 | 用例数 | 覆盖链路 |
| --- | --- | --- |
| LogAuditFlowIntegrationTest | 4 | 日志审计 → 告警 → 阻断 → 报表 |
| MonitorFlowIntegrationTest | 4 | 指标上报 → 规则判定 → 通知 → 报表 |
| AuthRbacIntegrationTest | 7 | 认证 + RBAC 对注册、审计、阻断的跨服务约束 |
| NotificationIntegrationTest | 4 | 告警 → 通知渠道，失败重试/低级别过滤/多渠道 |
| ApplicationContextIntegrationTest | 2 | 真实装配 ApplicationContext、种子账号/规则 |

项目没有 Web 模块，接口测试直接针对 Service 公共接口，覆盖正常返回、参数异常、权限异常、资源冲突与跨模块副作用。

## 执行结果

- 与实验八 91 个单元测试合计：21 个测试类、112 个用例全部通过（0 失败、0 跳过），约 1.9 秒
- 整体行覆盖率：80.9%（1358/1678）；指令 81.6%；分支 69.1%；方法 79.8%
- 核心模块（不含 app 演示入口）行覆盖率：86.4%
- 分模块：service 92.7%、domain 91.6%、firewall 94.6%、util 85.5%、repository 80.6%、notify 76.1%、app 27.3%
- 首轮 111/112 通过，1 个失败是集成用例对操作日志条数预期写少一条，修正测试预期后全部通过（不涉及业务代码）

## 缺陷记录（GitHub Issues，已关闭）

以下 3 条缺陷已提交到仓库 Issues，修复回归后已评论并关闭；本地 Markdown 作为内容备份：

- [#1 BUG-001 阻断原因为空时防火墙残留规则](https://github.com/as1249/HelloWorld_test01/issues/1)（本地备份：[BUG-001-firewall-leak.md](issues/BUG-001-firewall-leak.md)）
- [#2 BUG-002 通知补发失败后消息被丢弃](https://github.com/as1249/HelloWorld_test01/issues/2)（本地备份：[BUG-002-notify-retry.md](issues/BUG-002-notify-retry.md)）
- [#3 BUG-003 同一毫秒内哈希链快照排序不稳定](https://github.com/as1249/HelloWorld_test01/issues/3)（本地备份：[BUG-003-chain-order.md](issues/BUG-003-chain-order.md)）

## 文件

- `junit-summary.png`：21 个测试类、112 个用例全部通过的结果汇总
- `coverage.png`：JaCoCo 覆盖率报告
- `junit-output.txt`：JUnit 控制台输出

## 复现命令

见 `Lab10_FinalProject/linux-security-audit/README.md` 第八节。
