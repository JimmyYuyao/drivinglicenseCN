# 仓库工作流程

先读 [AGENTS.md](AGENTS.md)。重要决定必须随变更写入[决策记录](docs/decisions.md)，并在自审和归档前复核。

本项目使用 Git、OpenSpec 2.2.0 和中文变更文档。已安装 CLI 时可直接运行 `openspec`，Windows PowerShell 可用 `openspec.cmd`。也可用 Node.js 24 执行 `npx --yes @fission-ai/openspec@2.2.0` 代替命令名。

1. 查看 `git status`、`openspec list` 与 `openspec list --specs`。调研原始资料，记录适用范围、未知项、可能的学习路径和取舍。遵守题目、解析与素材授权范围。
2. 用 `openspec new change <名称>` 建立变更。根据 `openspec instructions <产物> --change <名称>` 依次写 proposal、specs、design 和 tasks。另写 plan.md，说明代码、单测、文档、验收环境和延期范围。
3. 计划自审并运行 `openspec validate <名称> --strict`。把计划交用户人工审核，记录版本与结论。用户明确批准后开始实现。重大变更需更新计划并重新审核。
4. 运行 `openspec instructions apply --change <名称>`，逐项落实任务、单测及文档，同步勾选 tasks.md。执行 [README 中的检查](README.md#快速验证)和涉及的平台构建，验证正常路径及失败场景。
5. 对照规格自审实现。记录每个环境实测结果、失败与限制，检查敏感信息、授权、文档和链接。修复后重新测试。
6. 完成后运行 `openspec archive <名称> --yes`，检查同步后的主规格及归档内相对链接，执行 `openspec validate --all --strict`。核对 `git diff --cached --check` 与暂存清单再提交，确认远端未冲突后正常推送，核对提交与持续集成结果。

[持续集成](.github/workflows/verify.yml)检查 OpenSpec、三端入口、共享逻辑与 Android 调试构建。iOS、HarmonyOS 和设备实测需在各自的验证记录中说明。
