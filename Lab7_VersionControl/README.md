# 实验七 版本控制与团队协作

## 团队与仓库

- 团队仓库：[lvguaaa/team-grade-system](https://github.com/lvguaaa/team-grade-system)
- 组长：傅星尘（GitHub：lvguaaa）
- 组员：王森（GitHub：as1249）

## 分工与分支

| 成员 | 负责模块 | feature 分支 |
| --- | --- | --- |
| 傅星尘 | 仓库初始化、主程序入口与菜单 | feature/main-menu、feature/main-menu-conflict |
| 王森 | 学生信息增删改查 | feature/student-crud |

分支策略：`master`（稳定）← `dev`（集成）← `feature/*`；`master`、`dev` 设为保护分支，合并前需另一名成员在 PR 中 Approve。

## 协作过程

1. 组长创建仓库，初始化 `README.md`、`src/main.py`，提交 `b5b0188`，建立 `master`、`dev` 并设置保护，邀请组员。
2. 两人分别从 `dev` 拉出 feature 分支：王森 `feature/student-crud`，傅星尘 `feature/main-menu`。
3. 王森实现 `src/student.py`（add/list/update/delete），提交 `c9dddba`，推送并创建 PR #1。
4. 傅星尘在 PR 中审查通过后合并进 `dev`；随后将 `feature/main-menu` 合并进 `dev`（`2ccb3a3`）。
5. 新建 `feature/main-menu-conflict` 修改 `main.py` 菜单与 import，与 `dev` 上已有改动冲突；解决后生成合并提交 `affafc9`。
6. 在合并提交 `affafc9` 上创建 `v0.1.0` 标签并推送。

## 冲突说明

- 冲突文件：`src/main.py`
- 原因：`dev` 与 `feature/main-menu-conflict` 都修改了 `menu()` 附近代码，方向不同
- 现象：`Merging is not possible because you have unmerged files`
- 解决：手工合并双方意图，统一使用 `list_students()`，保留“查看学生”菜单与 `show_students()`，删除冲突标记后提交

## 协作规范（摘要）

- 分支：`master` 只接收 `dev` 合并；`dev` 集成；每人一条 `feature/模块名`，合并后删除
- 提交：每完成一个小功能提交一次，格式 `type(scope): 描述`
- 审查：feature 合入 `dev` 前由另一人在 PR 中 Approve，合并前先 `git pull` 同步
- 冲突：由后合并者解决，解决后本地运行验证再提交
- 发布：`dev` 验证通过后合入 `master`，并打版本标签

## 过程截图

- `images/7-1-branches.jpg`：远程分支与保护分支
- `images/7-2-pr-approved.jpg`：PR 审查通过
- `images/7-3-push.jpg`：feature 分支提交与推送
- `images/7-4-conflict-error.jpg`：合并冲突提示
- `images/7-5-commit.jpg`：冲突解决后的合并提交
- `images/7-6-tag.jpg`：创建并推送 v0.1.0 标签
- `images/7-7-graph.jpg`：最终提交与分支历史
