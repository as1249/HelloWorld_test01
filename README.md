# 软件工程实验 —— Linux 服务器安全监控与审计平台

- 姓名：王森
- 学号：2024100249
- 课程：《软件工程实验》
- 指导教师：甘文生

本仓库按实验整理课程设计材料。`Lab2_requirements/`、`Lab6_Design/`、`helloworld.c` 为原有内容，保持未改动；本次新增根导航、`Lab7_VersionControl/`、`Lab8_UnitTest/`、`Lab9_IntegrationTest/`、`Lab10_FinalProject/`。

## 快速入口

| 内容 | 位置 |
| --- | --- |
| 最终实验报告（实验 1–10，42 页） | [Lab10_FinalProject/report/软件工程-实验报告汇总版-前十章完善版.docx](Lab10_FinalProject/report/软件工程-实验报告汇总版-前十章完善版.docx) |
| 最终报告 PDF | [Lab10_FinalProject/report/软件工程-实验报告汇总版-前十章完善版.pdf](Lab10_FinalProject/report/软件工程-实验报告汇总版-前十章完善版.pdf) |
| 最终项目源码 | [Lab10_FinalProject/linux-security-audit/](Lab10_FinalProject/linux-security-audit/) |
| 端到端演示结果 | [Lab10_FinalProject/demo.png](Lab10_FinalProject/demo.png) |
| 团队协作仓库（实验七） | [lvguaaa/team-grade-system](https://github.com/lvguaaa/team-grade-system) |
| 理论课汇报视频（2 分 40 秒，无声） | [Theory_Presentation/Linux服务器安全监控与审计平台-课程汇报.mp4](Theory_Presentation/Linux服务器安全监控与审计平台-课程汇报.mp4) |

## 实验导航

| 实验 | 位置 | 主要内容 |
| --- | --- | --- |
| 实验 1 课程基础与实验环境搭建 | `helloworld.c` | Hello World 程序；工具链与环境说明见最终报告 |
| 实验 2 需求分析 | `Lab2_requirements/` | 需求规格说明书 PDF、需求清单、SRS V0.1、总体用例图 |
| 实验 3 UML 建模 | 最终报告 + `linux-security-audit/docs/CoreModule.png` | 总体用例图、核心模块用例图、用例描述 |
| 实验 4 系统概要设计 | 最终报告 | 三层架构、五大模块、接口定义、系统结构图 |
| 实验 5 系统详细设计 | `Lab6_Design/` + 最终报告 | 类图、时序图、E-R 图 |
| 实验 6 编码规范与模块化编程 | `Lab10_FinalProject/linux-security-audit/` | 53 个主代码文件、3,928 行；README、数据库脚本 |
| 实验 7 版本控制与团队协作 | `Lab7_VersionControl/` | 分支策略、PR 审查、冲突解决、协作规范、过程截图 |
| 实验 8 单元测试 | `Lab8_UnitTest/` | 91 个单元测试全部通过、JaCoCo 覆盖率 76.6%（核心 84.4%） |
| 实验 9 集成测试 | `Lab9_IntegrationTest/` | 21 个集成测试 + 91 个单元测试共 112 个全部通过；3 条缺陷记录（[#1](https://github.com/as1249/HelloWorld_test01/issues/1)、[#2](https://github.com/as1249/HelloWorld_test01/issues/2)、[#3](https://github.com/as1249/HelloWorld_test01/issues/3)） |
| 实验 10 综合项目实战 | `Lab10_FinalProject/` | 最终报告、演示结果、完整源项目 |

## 最终项目概况

- 项目：Linux 服务器安全监控与审计平台（Java，JDK 8+，运行无第三方依赖）
- 代码：主代码 53 个文件 / 3,928 行；测试 23 个文件 / 1,960 行；合计 76 个文件 / 5,888 行
- 测试：21 个测试类、112 个用例全部通过；整体行覆盖率 80.9%，核心模块 86.4%
- 核心功能：认证与 RBAC、节点监控与阈值告警、日志 SHA-256 哈希链防篡改、告警通知与重试、攻击源阻断、审计报表与安全看板
- 演示账号：`admin / Admin@123`（管理员）、`auditor / Audit@123`（安全审计员）

## 运行方法

```powershell
cd Lab10_FinalProject\linux-security-audit
javac -encoding UTF-8 --release 17 -d build\classes (Get-ChildItem src -Recurse -Filter *.java | % FullName)
java -cp build\classes com.jnu.sam.app.Main
```

单元测试与覆盖率复现命令见 `Lab10_FinalProject/linux-security-audit/README.md` 第八节。

## 说明

- 原有实验内容（`Lab2_requirements/`、`Lab6_Design/`、`helloworld.c`）未做修改。
- 实验七的团队仓库为独立仓库，详见 [Lab7_VersionControl/README.md](Lab7_VersionControl/README.md)。
- 实验八、九的测试报告、覆盖率截图与缺陷记录均已整理到对应目录。
