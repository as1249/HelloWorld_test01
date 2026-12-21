# 实验十 综合项目实战

## 项目

Linux 服务器安全监控与审计平台（Java，JDK 8+，运行无第三方依赖）。

- 核心功能：认证与 RBAC、节点监控与阈值告警、日志 SHA-256 哈希链防篡改、告警通知与失败重试、攻击源阻断、审计报表（HTML/CSV）与安全运营看板。
- 代码规模：主代码 53 个文件 / 3,928 行；测试 23 个文件 / 1,960 行；合计 76 个文件 / 5,888 行。
- 代码目录：[linux-security-audit/](linux-security-audit/)
- 最终报告：[report/软件工程-实验报告汇总版-前十章完善版.docx](report/软件工程-实验报告汇总版-前十章完善版.docx)（PDF 同目录）
- 演示结果图：[demo.png](demo.png)

## 演示

```powershell
cd linux-security-audit
javac -encoding UTF-8 --release 17 -d build\classes (Get-ChildItem src -Recurse -Filter *.java | % FullName)
java -cp build\classes com.jnu.sam.app.Main
```

演示账号：`admin / Admin@123`、`auditor / Audit@123`。

演示脚本 11 步：注册节点 → 上报指标并触发 CPU 告警 → 建立日志基线 → 校验一致 → 校验篡改并生成 TamperAlert → 一键阻断来源 IP → 校验哈希链 → 恢复日志后复验 → 导出 HTML/CSV 报表 → 验证 RBAC → 输出安全运营看板。所有断言通过。

## 测试与验收

- 21 个测试类、112 个用例全部通过（91 单元 + 21 集成）
- 整体行覆盖率 80.9%，核心模块（不含 app）86.4%
- 3 个缺陷已修复并回归，记录见 `Lab9_IntegrationTest/issues/`
- 代码级测试命令见 `linux-security-audit/README.md` 第八节

## 交付物

- `report/`：最终实验报告（实验 1–10）docx + pdf
- `linux-security-audit/`：源码、测试、依赖 jar、用例图、数据库脚本、测试报告与覆盖率报告、缺陷记录
- `demo.png`：端到端演示结果

## 不足与改进

- Linux Agent 未真实部署，指标与日志以模拟数据代替
- 目前为内存仓储，未接入 MySQL
- 尚无 Web 页面与 RESTful API
- 报表实现为 HTML/CSV（PDF/Excel 尚未原生导出）
- 钉钉/邮件与防火墙为模拟模式
- 日志篡改告警的来源 IP 当前取被监控节点 IP，后续应改为从日志中提取真实攻击源
