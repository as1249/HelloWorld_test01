# BUG-001 阻断原因为空时防火墙残留规则（规则泄漏）

- 类型：Bug
- 优先级：高
- 状态：已修复 / Closed
- 发现阶段：单元测试（实验八），集成测试回归（实验九）
- 回归用例：`BlockServiceTest.blankReasonMustNotLeaveFirewallRule`、`LogAuditFlowIntegrationTest.tamperFlowFromBaselineToBlockAndReport`

## 复现步骤

1. 以管理员身份调用 `BlockService.block("203.0.113.10", " ", admin, null)`；
2. 捕获抛出的 `BizException`；
3. 调用 `MockFirewallGateway.isBlocked("203.0.113.10")` 查看防火墙状态。

## 预期结果

参数校验失败，抛出 `ErrorCode.PARAM_INVALID`；防火墙不应新增任何规则。

## 实际结果

`BlockService.block` 先调用 `firewall.block` 生成规则，再在 `BlockRecord.create` 中校验 reason 时抛异常，导致防火墙残留规则、`isBlocked` 返回 true。

## 环境

Windows 11 / JDK 24 / linux-security-audit 实验六版本 / MockFirewallGateway

## 修复方案

在调用防火墙之前完成参数校验：

```java
String cause = Checks.requireText(reason, "阻断原因");
String ruleId = firewall.block(address, DEFAULT_DURATION_SECONDS);
BlockRecord record = BlockRecord.create(address, cause, operator, alertId,
        ruleId, DEFAULT_DURATION_SECONDS);
```

修复后回归通过：原因为空不生成规则、不产生阻断记录，操作日志不新增。
