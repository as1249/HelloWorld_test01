# Linux 服务器安全监控与审计平台（核心模块）

《软件工程实验》课程设计 —— Linux 服务器安全监控与审计平台（Java 实现，命令行 + Web 演示）

本仓库基于实验二的需求、实验三的用例模型与实验五的详细设计，实现了平台的核心业务：
**服务器资源监控、日志防篡改审计、告警处置、攻击源阻断与审计报表导出**。
项目不依赖任何第三方库，使用 JDK 8+ 即可编译运行。

---

## 一、与实验报告的对应关系

| 实验 | 产物 | 本仓库对应内容 |
| --- | --- | --- |
| 实验 3 UML 建模 | 总体用例图、核心模块用例图 | `docs/CoreModule.png`、`docs/CoreModule.puml` |
| 实验 4 概要设计 | 三层架构、五大模块、接口定义 | `service` 层接口与 `app/ApplicationContext` 装配 |
| 实验 5 详细设计 | 类图（Alert/TamperAlert/ServerNode 等）、时序图、E-R 图 | `domain` 包、`docs/schema.sql` |
| 实验 6 编码实现 | 核心模块代码、模块接口、README | 本仓库全部源码 |

核心模块用例图覆盖了「查看日志篡改告警（include 哈希指纹详情）」「一键阻断攻击源 IP
（extend 查看告警）」「生成审计报表（泛化 PDF / Excel）」等关系，与代码中的
`LogAuditService`、`TamperAlert`、`BlockService`、`ReportService` 一一对应。

---

## 二、系统架构

采用 B/S 场景下的经典三层架构，另设独立的采集层（Agent）：

```
┌──────────────────────────────────────────────────────────┐
│ 表现层  Main / DemoScenario / WebServer（本地网页演示）        │
├──────────────────────────────────────────────────────────┤
│ 业务层  AuthService  MonitorService  LogAuditService      │
│         AlertService BlockService    ReportService        │
├──────────────────────────────────────────────────────────┤
│ 数据层  *Repository（内存实现，可替换为 MyBatis/JPA）        │
├──────────────────────────────────────────────────────────┤
│ 采集层  Linux Agent（定时上报指标与日志摘要，本仓库以模拟数据代替）│
└──────────────────────────────────────────────────────────┘
```

模块之间只通过 Service 接口与领域对象通信：

- `MonitorService` 依赖 `AlertService` 产生阈值告警；
- `LogAuditService` 依赖 `AlertService` 产生 `TamperAlert`；
- `BlockService` 依赖 `FirewallGateway`（接口）与 `AlertService`；
- `AlertService` 依赖 `NotificationService`（接口），可插拔钉钉、邮件、控制台渠道。

---

## 三、目录结构

```
linux-security-audit/
├─ docs/
│  ├─ CoreModule.png          # 核心模块用例图（高清，2400×1680）
│  ├─ CoreModule.puml         # 同一张图的 PlantUML 源码
│  ├─ generate_usecase.py     # 用例图生成脚本（可复现）
│  ├─ schema.sql              # 数据库 DDL（服务器/日志快照/告警等）
│  ├─ test-report/            # 实验八/九：JUnit 输出与 JaCoCo 覆盖率报告
│  ├─ integration-test/       # 实验九：集成测试说明与 GitHub Issues 缺陷记录
├─ output/                    # 运行时生成的 HTML/CSV 报表
├─ src/com/jnu/sam/
│  ├─ common/                 # 错误码、异常、校验、ID、时间、JSON
│  ├─ domain/                 # 实体与枚举（17 个类）
│  ├─ repository/             # 仓储（接口 + 内存实现）
│  ├─ service/                # 业务服务（6 个核心服务）
│  │  ├─ notify/              # 通知渠道（钉钉/邮件/控制台/组合）
│  │  └─ firewall/            # 防火墙网关（接口 + 模拟实现）
│  ├─ util/                   # 哈希、口令散列
│  └─ app/                    # 装配上下文、端到端演示、命令行入口、Web 演示入口
├─ lib/                       # JUnit 5 / JaCoCo 依赖 jar
├─ test/com/jnu/sam/          # JUnit 5 单元测试 + 集成测试（24 个文件，114 个用例）
├─ build/                     # 测试编译产物与覆盖率报告（可重新生成）
└─ README.md
```

---

## 四、核心设计说明

### 1. 日志防篡改（核心模块）

每个被审计的日志文件在建立基线时计算 SHA-256 内容摘要，并与前序链值一起构成哈希链：

```
chainHash(n) = SHA-256( chainHash(n-1) | serverId | filePath | contentHash | capturedAt )
```

- 基线快照的 `prevHash = "GENESIS"`；
- 每次校验都会追加一条「捕获快照」，形成完整审计轨迹；
- 内容与基线不一致 → 生成 `TamperAlert`（严重级别）；
- 链值不连续或不可自洽 → 判定哈希链断裂（可能有人删除/重排快照）。

对应代码：`domain/LogSnapshot.java`、`service/LogAuditService.java`、`util/HashUtils.java`。

### 2. 告警与状态机

`Alert` 为父类，`TamperAlert` 继承并扩展文件路径、期望/实际摘要等字段。
状态流转：`OPEN → ACKNOWLEDGED → RESOLVED`，`OPEN/ACKNOWLEDGED` 也可 `IGNORED`；
终态不可再次变更，非法流转抛出 `BizException(ErrorCode.ILLEGAL_STATE)`。

### 3. 告警风暴抑制

`MonitorService` 以「规则 + 冷却窗口」控制重复告警：同一节点同一规则在
`cooldownSeconds` 内只产生一条告警，冷却状态保存在 `lastAlertAt` 中。

### 4. RBAC 权限模型

`Role` 持有权限集合，`SysUser` 仅关联角色：

- 系统管理员：全部权限；
- 安全审计员：监控查看、告警处置、日志审计、IP 阻断、报表导出。

所有写操作在服务层调用 `AuthService.checkPermission`，防止绕过界面直接调用。

### 5. 通知与重试

`NotificationService` 定义渠道契约，`CompositeNotifier` 组合多渠道：任一渠道成功即视为
通知成功；全部失败进入重试队列，由 `retryFailed()` 补发（对应概要设计中的重试队列）。
钉钉渠道默认模拟模式，打印将发送的 JSON 报文，配置 Webhook 后可真实推送。

### 6. 防火墙抽象

`FirewallGateway` 隔离业务与操作系统命令；`MockFirewallGateway` 打印等价的
`iptables` 命令并维护内存规则表，便于在 Windows 环境演示。

---

## 五、编译与运行

环境要求：JDK 8 及以上（开发验证使用 JDK 24），无需 Maven / Gradle。

```bash
# 1. 编译（在项目根目录执行）
mkdir out
javac -encoding UTF-8 -d out $(find src -name "*.java")
# Windows PowerShell:
# javac -encoding UTF-8 -d out (Get-ChildItem src -Recurse -Filter *.java | % FullName)

# 2. 运行端到端演示（命令行）
java -cp out com.jnu.sam.app.Main

# 3. 启动 Web 演示（浏览器访问 http://localhost:8080）
java -cp out com.jnu.sam.app.WebServer
```

命令行演示会自动完成：登录鉴权 → 注册节点 → 上报指标 → 建立日志基线 → 检测篡改 →
一键阻断 → 哈希链校验 → 导出 HTML/CSV 报表，并对关键结果做断言。

Web 演示启动后打开 `http://localhost:8080`，可在浏览器里逐步操作：
登录 → 节点管理（注册节点、上报指标）→ 日志审计（建立基线、校验、模拟篡改）→
告警中心（确认、解决、一键阻断）→ 审计报表（HTML 预览、CSV 下载）→ 操作日志。
页面使用 JDK 自带的 `com.sun.net.httpserver`，不引入第三方运行依赖。

演示账号：

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `Admin@123` | 系统管理员 |
| `auditor` | `Audit@123` | 安全审计员 |

运行后在 `output/` 下生成：

- `audit-report-<起>_<止>.html`：可在浏览器直接打开；
- `audit-report-<起>_<止>.csv`：带 BOM，Excel 打开中文不乱码。

---

## 六、编码规范

1. **命名**：类名 UpperCamelCase，方法/变量 lowerCamelCase，常量全大写；
   领域对象不使用 `DTO/VO` 后缀，按业务语义命名。
2. **分层**：表现层不写业务判断；服务层不直接操作 `Scanner`/`System.out` 之外的 IO；
   仓储层不感知业务规则。
3. **参数校验**：统一使用 `Checks`，失败抛 `BizException`，避免 `NullPointerException`。
4. **异常**：可预期错误用 `ErrorCode` 分类；外部依赖失败包装为 `EXTERNAL_FAILURE`。
5. **安全**：口令使用 PBKDF2-HMAC-SHA256 加盐散列；日志摘要使用 SHA-256；
   常量时间比较散列值。
6. **注释**：类头说明职责与设计取舍；复杂算法（哈希链、状态机）在代码旁解释原因。
7. **提交信息**：`feat(log-audit): 增加哈希链校验`、`fix(alert): 修复重复确认`
   —— 采用 Conventional Commits，按模块划分 scope。

---

## 七、代码规模

| 范围 | 文件数 | 行数（含注释与空行） |
| --- | --- | --- |
| 核心业务（domain + repository + service 及通知/防火墙适配） | 42 | 约 3,100 |
| 基础设施（common + util） | 8 | 约 500 |
| 装配、演示与 Web（app） | 4 | 1,229 |
| 主代码合计 | 54 | 4,853 |
| 测试代码（test，单元 + 集成 + Web 集成） | 24 | 2,090 |
| **全部 Java 代码** | **78** | **6,943** |

核心业务约 3,100 行，符合"聚焦一个核心模块、两三千行"的实验要求；
其余约 800 行为通用工具与端到端演示程序。

---

## 八、单元测试与集成测试

环境：JUnit Platform Console Standalone 1.11.4、JaCoCo 0.8.13、JDK 24（测试编译使用 `--release 17`）。

```powershell
javac -encoding UTF-8 --release 17 -d build/classes (Get-ChildItem src -Recurse -Filter *.java | % FullName)
javac -encoding UTF-8 -cp "build/classes;lib/junit-platform-console-standalone-1.11.4.jar" -d build/test-classes (Get-ChildItem test -Recurse -Filter *.java | % FullName)
java -javaagent:lib/org.jacoco.agent-0.8.13-runtime.jar=destfile=build/jacoco.exec -jar lib/junit-platform-console-standalone-1.11.4.jar execute --class-path "build/classes;build/test-classes" --scan-class-path
java -jar lib/org.jacoco.cli-0.8.13-nodeps.jar report build/jacoco.exec --classfiles build/classes --sourcefiles src --html build/coverage/html --xml build/coverage/jacoco.xml --csv build/coverage/jacoco.csv
```

结果：22 个测试类（16 个单元测试 + 6 个集成测试，其中 1 个为 Web 集成测试）、114 个用例全部通过；整体行覆盖率 81.7%，核心模块（不含 app 演示入口）87.0%，其中 service 93.7%、domain 92.7%、firewall 94.6%。

测试中发现并修复 3 个缺陷：阻断参数校验顺序导致防火墙残留规则；通知重试失败后消息被丢弃；同一毫秒快照排序不稳定导致哈希链误判。单元测试报告见 `docs/test-report/`，集成测试与 Web 测试报告见 `docs/test-report/exp9/`、GitHub Issues 缺陷记录（#1/#2/#3）见 `docs/integration-test/`。

---

## 九、可扩展方向

- 将 `*Repository` 替换为 MyBatis + MySQL 实现（DDL 见 `docs/schema.sql`）；
- 将现有本地 Web 演示升级为 Spring Boot RESTful API，复用现有 Service；
- 接入真实 Agent（Go/Python 采集端）与 iptables/firewalld；
- 增加集成测试与 CI（GitHub Actions 自动编译、测试、生成覆盖率）；
- 报表导出 PDF（可用 HTML 模板 + 无头浏览器打印）。

---

## 十、附：核心用例图

![核心模块用例图](docs/CoreModule.png)

包含关系：查看告警 → 展示哈希指纹详情、一键阻断 → 记录操作日志、自动校验 → 计算哈希指纹；
扩展关系：一键阻断扩展查看告警、推送通知扩展自动校验；泛化关系：导出 PDF / Excel 继承生成审计报表。
