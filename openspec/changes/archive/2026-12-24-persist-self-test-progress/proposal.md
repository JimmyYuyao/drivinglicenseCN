# Proposal

## Why

0.5.0 退出结果后无法回看，页面重建也会丢掉整卷。用户要求第六阶段补齐成绩历史、模考错题归集和跨进程续考，并继续扩充题库。依据[验证与调研](../../../../docs/self-test-progress/research.md)和[需求脑暴](../../../../docs/self-test-progress/brainstorm.md)提出以下待审方案。

## What Changes

- 在原有 20 题和 100 题自测中保留一份本机草稿。限时内可续原卷，超时自动结算，交卷与错题只记一次。
- 两个考区合计保留最近 20 场。支持筛选、分项成绩、复盘错选和漏答以及确认清空成绩。
- 错题本合并已确认的练习和自测错误。可按来源筛选和重练，保持原练习覆盖、反馈和题序独立。
- **BREAKING** 建议升级本机快照格式。自测改为必须先确认本机读写可用。旧应用无法读取升级后的文件。内容换版仍会结束旧练习，原已交题的兼容记录保留。
- 拟按[26 个候选](../../../../docs/self-test-progress/content-research.md)扩到 300 题，首发 Android 0.6.0 构建 7。原题、题图及精选索引保持不变。上述留存、版本与数量待审核。

## Capabilities

### New Capabilities

- `self-test-history` — 成绩留存、筛选、复盘、淘汰和清空。

### Modified Capabilities

- `timed-self-test` — 同卷恢复、退出、到时和失效处理。
- `study-entry` — 挂卷提示、选区确认、可用性与隔离。
- `learning-records` — 双副本迁移、一次结算、统一错题口径。
- `practice` — 错题候选、已交反馈与全国事故专项。
- `recall` — 来源筛选及全国事故分类，背诵不干扰到期结算。
- `question-bank` — 四类全国题与新版本校验。

## Impact

共享 Kotlin 领域、Kuikly 页面、三端私有存储核查、内容脚本与生成文件、自动化、Android 包、文档和[决定](../../../../docs/decisions.md)。拟复用现有宿主与权限。实际可用性须按[平台调研](../../../../docs/self-test-progress/platform-research.md)分别验收。无账号同步、官方成绩对接或后台保活。
