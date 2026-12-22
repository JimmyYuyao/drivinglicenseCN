# Proposal

## Why

项目从空仓库起步，需要先验证 Kuikly 三端能共用同一份页面和考区规则，再开发学习功能。[调研](../../../../docs/research.md)显示两地存在共用的江苏考点，[需求脑暴](../../../../docs/brainstorm.md)据此把考试地与内容适用范围分开。

## What Changes

- 建立 Android、iOS、HarmonyOS 宿主与共享首页，展示 C1/C2 初次申领范围，允许在当前会话预览南京、昆山两种考区。
- 用纯 Kotlin 描述适用范围，只用测试数据验证地区匹配。首页明确题库未接入，不展示虚构成绩、可用题量或可点击的未实现功能。
- 建立可复现的构建、共享逻辑单测、Android 调试包检查、GitHub Actions 和三端验证文档。记录计划审核及各端验证证据。
- 本次不导入题库、不实现作答、解析、错题管理、模考和背诵，不接入账号、服务器、广告或上架签名。

## Capabilities

### New Capabilities

- `study-entry` — 学员可以识别学习范围、切换考试地并了解当前内容可用性。后续内容模块可据此检查适用地区。

### Modified Capabilities

无。初始规格清单为空。

## Impact

新增共享源码、三端工程、Gradle Wrapper、自动检查和开发文档。构建依赖 Kuikly 及各端工具链。Git 目标为 [JimmyYuyao/drivinglicenseCN](https://github.com/JimmyYuyao/drivinglicenseCN) 的 main 分支，不涉及线上服务、用户数据或数据库迁移。
