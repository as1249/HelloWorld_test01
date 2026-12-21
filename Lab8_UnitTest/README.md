# 实验八 单元测试

- 测试框架：JUnit Jupiter 5.11.4（junit-platform-console-standalone-1.11.4.jar）
- 覆盖率工具：JaCoCo 0.8.13
- 测试对象：实验六核心代码（工具类、领域对象、日志审计、监控、阻断、认证、报表、通知）

## 执行结果

- 16 个测试类、91 个单元测试用例，全部通过（0 失败、0 跳过）
- 整体行覆盖率：76.6%（1286/1678）；指令 77.0%；分支 66.7%；方法 76.1%
- 核心模块（不含 app 演示入口）行覆盖率：84.4%
- 分模块：domain 91.2%、service 88.1%、firewall 94.6%、notify 76.1%、repository 77.4%、util 85.5%

## 发现并修复的缺陷

1. 阻断原因为空时防火墙残留规则（规则泄漏）
2. 通知补发失败后消息被丢弃
3. 同一毫秒内哈希链快照排序不稳定

修复后 91 个用例全部通过。详细复现步骤见 `Lab9_IntegrationTest/issues/` 或最终报告实验九。

## 文件

- `junit-summary.png`：16 个测试类、91 个用例全部通过的结果汇总
- `coverage.png`：JaCoCo 覆盖率报告（按包统计）
- `junit-output.txt`：JUnit 控制台输出

## 复现命令

```powershell
cd ..\Lab10_FinalProject\linux-security-audit
javac -encoding UTF-8 --release 17 -d build\classes (Get-ChildItem src -Recurse -Filter *.java | % FullName)
javac -encoding UTF-8 -cp "build\classes;lib\junit-platform-console-standalone-1.11.4.jar" -d build\test-classes (Get-ChildItem test -Recurse -Filter *.java | % FullName)
java -javaagent:lib/org.jacoco.agent-0.8.13-runtime.jar=destfile=build/jacoco.exec -jar lib/junit-platform-console-standalone-1.11.4.jar execute --class-path "build\classes;build\test-classes" --scan-class-path
```

> 当前项目在实验九阶段又新增了 21 个集成测试，答辩前再补充 WebServerIntegrationTest（2 个用例），最新合计为 114 个用例、行覆盖率 81.7%（核心 87.0%），详见 `Lab9_IntegrationTest/`。
