# Design

## Context

当前仓库为空项目，采用 Git main 和 OpenSpec spec-driven。用户指定 Kuikly 三端。首批考区是江苏南京、昆山，规则来源见[调研](../../../../docs/research.md)。本机可执行 JVM 与 Android 验证，其他端按实际工具链验证。

## Goals / Non-Goals

同一份 Kuikly 页面由三个原生宿主加载，考试地选择只在当前页面会话中生效。纯 Kotlin 规则能脱离宿主测试。此轮不引入数据库、网络 API、题库加载器或完整业务导航。

## Decisions

1. **共享实现**。使用 Kuikly 原生声明式 DSL、KSP 和 Kotlin Multiplatform。相比为每端重写 UI，单个共享入口更便于核对行为。采用 `shared`、`androidApp`、`iosApp`、`ohosApp` 四个工程目录。三端启动页标识与 KSP 注册名同步。暂用应用标识 `com.jimmyyuyao.drivinglicensecn`，不上架。
2. **依赖兼容**。以 Kuikly 2.22.0、Kotlin 2.1.21、KSP 2.1.21-2.0.1、JDK 17 为起点，Android 优先使用 Gradle 8.9、AGP 8.7.2、compileSdk 34，按实测锁定。iOS 使用 CocoaPods 和 Xcode。鸿蒙通过单独的 Gradle 入口隔离 Kotlin 2.0.21-KBA-010 与对应 KSP，使用同版本 Kuikly 的 2.0.21-ohos 变体。已核对两种 Maven 元数据可访问，编译兼容性仍需实测。参考[官方工程](https://github.com/Tencent-TDS/KuiklyUI/blob/main/docs/QuickStart/common.md)。不整体引入示例应用及其发布脚本。
3. **小范围模型**。使用明确的枚举描述考试地和适用范围，纯函数返回匹配结果。苏州全市单列，不能把苏州市区限定内容推给昆山。UI 复用同一规则，不根据名称前缀猜测。先用测试矩阵覆盖，待题库阶段再加来源、版本和审核字段。
4. **验证分层**。给共享纯 Kotlin 源码提供独立 JVM 测试入口，复用同一源码，使用 kotlin.test。避免为了测考区而配置 iOS 签名或鸿蒙 SDK。GitHub Actions 在 Linux 使用 Wrapper 运行 JVM 测试、Android Debug 构建及 OpenSpec 严格校验，最小只读权限。原生端另记工具版本、构建产物与启动证据。

## Risks / Trade-offs

- Windows 项目路径含中文。先在原目录构建，必要时仅在本机使用临时 ASCII 路径映射，记录实际操作。不提交绝对路径或改动用户全局配置。
- 当前未发现可用的 macOS/Xcode 或完整 DevEco 环境。检查宿主工程、入口、依赖和资源，并尝试可用的原生构建。缺工具时列出未验证项及复测步骤，不把静态检查记作编译或启动成功。
- 题库暂无可用授权来源。测试只使用地区标签，不附带抓取题目、第三方配图或模拟成绩。

## Migration Plan

首次提交，无旧数据。保留计划与实现的可追溯记录。提交前复核 origin 分支，若远端有新提交则先同步并重新检查。需要回退时使用 git revert 撤销对应实现提交，保留历史和审核记录。
