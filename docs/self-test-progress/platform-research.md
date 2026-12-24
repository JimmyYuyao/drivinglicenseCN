# 自测进度能在关闭后恢复到哪一步

2026-12-24 · 第六阶段调研 · 基线 [Android 0.5.0，3a778ed](https://github.com/JimmyYuyao/drivinglicenseCN/commit/3a778edf99d3451a63dd045ac535825f3be38459)。本页只记录资料核查、源码观察和待审选项。未新增存储，未操作设备。

**建议把续考范围限定在能从本机读回并核验的进度。** 学员刚点了选项就关闭应用，重开时可能读到新选择，也可能只剩上一次已保存的选择。界面应区分「已选择」「保存中」「已保存」和「保存结果待核对」。仅凭收到点击或开始退出，无法证明文件已经保存。

现行 [D021](../decisions.md) 和[首页规格](../../openspec/specs/study-entry/spec.md)明确自测仅在当前会话内运行。若采纳续考或历史成绩，需在新变更中说明与 D021 的关系，更新准备页、退出提示、验证口径和规格。仍以单机单学习者为限，不新增账号、云同步或后台常驻服务。

## 官方资料能支持什么

### 何时还能保存

| 来源 | 平台行为 | 对续考的影响 |
| --- | --- | --- |
| Kuikly [Pager 生命周期](https://kuikly.tds.qq.com/DevGuide/pager-lifecycle.html)与[扩展原生 API](https://kuikly.tds.qq.com/DevGuide/expand-native-api.html) | `pageDidAppear` 与 `pageDidDisappear` 表示页面可见性。`pageWillDestroy` 内已经不能通过 Module 调原生方法。异步模块入口可能在 UI 线程执行 | 页面存活时发起保存，原生侧串行异步读写。销毁时解绑，不能等最后一次回调才把草稿交给宿主 |
| Android [Activity 生命周期](https://developer.android.com/guide/components/activities/activity-lifecycle)与[进程生命周期](https://developer.android.com/guide/components/activities/process-lifecycle) | `onPause` 时间很短，缓存进程可被系统回收，`onDestroy` 可能不触发 | 分开测试页面重建、后台存活、系统回收和主动强停。后台定时器不能承担交卷职责 |
| Apple [场景生命周期](https://developer.apple.com/documentation/uikit/managing-your-app-s-life-cycle)与[进入后台](https://developer.apple.com/documentation/uikit/preparing-your-ui-to-run-in-the-background) | 场景进后台后可挂起、断开，系统可终止后台应用。UIKit 会为任务切换器截取画面 | 不假设挂起期间队列会跑完。恢复时重新核对时钟和持久化状态。评估是否在任务预览中隐藏作答与成绩 |
| 华为 [UIAbility 生命周期](https://developer.huawei.com/consumer/cn/doc/harmonyos-guides/uiability-lifecycle/) | API 13 起，最近任务中的一键清理可直接终止没有实况窗的应用。调试应用移除任务时也可能收不到 `onDestroy` | 区分正常返回、切后台和清理任务。调试模式和普通运行需分别标明 |

### 文件、备份与隐私

**Android。** [AtomicFile](https://developer.android.com/reference/android/util/AtomicFile)保护单个文件的替换，调用者负责互斥。不能据此推断两份独立文件能同时提交。[Auto Backup](https://developer.android.com/identity/data/autobackup)排除 `getNoBackupFilesDir()`。对目标 API 31 及以上，部分厂商的设备间迁移仍可能忽略 `allowBackup=false`，仅凭清单不能保证所有迁移路径都被排除。[应用专属目录](https://developer.android.com/training/data-storage/app-specific)随卸载删除。

**iOS。** [NSData 原子写入](https://developer.apple.com/documentation/foundation/nsdata/writingoptions/atomic)先写辅助文件再替换目标。[备份优化指南](https://developer.apple.com/documentation/foundation/optimizing-your-app-s-data-for-icloud-backup)允许给关联文件所在目录设置排除属性，指出某些保存操作会重置属性，且这只是给系统的指示。要核对保存后的目录属性，不能许诺绝不进入备份。还应根据实际文件保护等级测试[受保护数据暂不可访问](https://developer.apple.com/documentation/uikit/uiapplication/isprotecteddataavailable)的情况，区分锁屏、重启后首次解锁前与解锁后。

**HarmonyOS。** 华为[文件生命周期](https://developer.huawei.com/consumer/cn/doc/HarmonyOS-Guides/storage-usage-file-lifecycle/)把 `filesDir` 列为长期私有文件目录，[BackupExtensionAbility](https://developer.huawei.com/consumer/cn/doc/harmonyOS-references/js-apis-application-backupextensionability/)描述应用如何接入备份恢复。另查 OpenHarmony [fileIo](https://github.com/openharmony/docs/blob/master/zh-cn/application-dev/reference/apis-core-file-kit/js-apis-file-fs.md) 与[文件错误码](https://github.com/openharmony/docs/blob/master/zh-cn/application-dev/reference/apis-core-file-kit/errorcode-filemanagement.md)，`TRUNC` 会把可写文件截为零，`fsync` 同步缓存数据，`13900002` 表示文件或目录不存在。开源接口说明只用于交叉核对，目标 HarmonyOS SDK 的编译与实机行为仍需验证。

## 仓库现在怎么运行

[StudyHomePage](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/StudyHomePage.kt) 创建时加载练习。页面隐藏时停止倒计时与日期刷新，显示时按当前时间复查，销毁时撤销定时任务及练习回执等待。[SelfTestSession](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/selftest/SelfTestSession.kt) 的题序、题位、选项、截止时刻和结果均在内存中。现有练习有独立的 8 秒回执等待逻辑，超时只表示无法确认。

[PracticeModule](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/PracticeModule.kt) 异步调用 `KRPracticeModule.transact`。三端都只认识 `practice-a` 和 `practice-b`。写前核对两份旧字节，冲突时返回现值，写后重读双份。[PracticeJournal](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/PracticeJournal.kt) 用代次和完整候选状态确认写入。`-` 表示文件缺失，`+` 单独出现表示文件存在且为空，整个回执为空表示无法确认。两份都明确缺失才是首次使用。单份上限 128 KiB，Base64 用于桥接，Adler-32 用于发现意外损坏，两者都不提供加密或防篡改保证。

| 宿主与入口 | 实际读写及回执 | 重启或异常需留意 |
| --- | --- | --- |
| [Android MainActivity](../../androidApp/src/main/java/com/jimmyyuyao/drivinglicensecn/MainActivity.kt) 注册[模块](../../androidApp/src/main/java/com/jimmyyuyao/drivinglicensecn/KRPracticeModule.kt)，转发恢复、暂停和解绑 | 进程内共享单线程队列。`noBackupFilesDir` 下用 `AtomicFile`，写流同步、完成或回退，兼容旧版 `.bak`。主线程仅向尚未销毁的模块回执。[清单](../../androidApp/src/main/AndroidManifest.xml) 关闭备份，声明自行处理 `uiMode` | 销毁旧 Activity 会使旧回执失去接收者，已排队的文件操作仍可能完成。新页面必须读盘，不能自行断定写失败 |
| [iOS SceneDelegate](../../iosApp/iosApp/main.m) 创建[控制器](../../iosApp/iosApp/StudyViewController.m)，控制器转发视图出现与消失。[模块](../../iosApp/iosApp/KRPracticeModule.m) 按类名与 `transact:` 接入 | `Library/Application Support/Practice` 目录请求排除备份。共享串行 GCD 队列，`NSDataWritingAtomic` 替换，主队列检查弱引用后回执 | 宿主没有另写场景进后台的保存逻辑。视图可见事件与场景挂起时序、文件保护属性和内存回收后的回执都未在 iPhone 验证 |
| [HarmonyOS Index](../../ohosApp/entry/src/main/ets/pages/Index.ets) 传入 `filesDir`，转发 `onPageShow/Hide`。[StudyRuntime](../../ohosApp/entry/src/main/ets/kuikly/StudyRuntime.ets) 注册[模块](../../ohosApp/entry/src/main/ets/kuikly/KRPracticeModule.ets) | 模块实例共用静态 Promise 队列。仅截断非活跃副本，校验写入长度、`fsync`、关闭、重读。销毁后不再回执 | 截断后进程中止可能留下空文件或半份数据。首次写入尤其要测。[配置](../../ohosApp/entry/src/main/module.json5) 未声明备份扩展，具体系统备份及换机行为待核 |

**iOS 发布前有一项现存核查。** 模块用 `lstat` 判断文件类型与长度。Apple 在[需声明理由的 API 类别](https://developer.apple.com/documentation/bundleresources/app-privacy-configuration/nsprivacyaccessedapitypes/nsprivacyaccessedapitype)列出 `lstat`，容器内文件元数据用途可核对 `C617.1`。基线受 Git 管理的宿主中未找到 `PrivacyInfo.xcprivacy`。应在 Mac 上按[声明要求](https://developer.apple.com/documentation/bundleresources/describing-use-of-required-reason-api)检查 App 与各 SDK 的实际调用、签名产物及隐私报告。本次未编译归档，无法确认最终包内声明。

**已有验证止于 0.5.0。** [第五阶段报告](../self-test/verification.md)记录 Android 15 同一进程在后台跨过截止时刻后能结算，清理任务重建页面时即使进程号未变也会丢卷。雷电与 AVD 练习存储验证不包含自测续考。iOS 仅有工程和占位框架检查，鸿蒙完成共享编译与资源暂存，原生链接缺 SDK。三端均没有自测落盘实测。

## 时钟与跨日的边界

仓库用 `DateTime.currentTimestamp()`、固定截止毫秒和[北京时间日期](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/bank/ChinaDate.kt)。核对本机 `core-android:2.22.0-2.1.21` 的 AAR 内 `classes.jar` 与 Gradle 缓存解包文件一致，再用 JDK 17 `javap -p -c` 核对 `com.tencent.kuikly.core.datetime.DateTime`，Android 的 `currentTimestamp()` 直接调用 `System.currentTimeMillis()`。该观察不能外推到另外两个宿主。

- [Android SystemClock](https://developer.android.com/reference/android/os/SystemClock)区分可被手动或网络调整的日历时间，以及包含深睡眠的开机计时 `elapsedRealtime()`。华为 [systemDateTime](https://developer.huawei.com/consumer/cn/doc/harmonyos-references/js-apis-date-time/)的 `getUptime(STARTUP)` 包含深睡眠，`ACTIVE` 不含。Apple [systemUptime](https://developer.apple.com/documentation/foundation/processinfo/systemuptime)表示重启后的唤醒时长，并提示需要隐私理由。三者不能直接视作等价、可跨重启的时间戳。
- **候选一**沿用绝对截止毫秒，记录开卷时间和最近一次确认的观测时间。冷启时先检查时间合法性和回拨，再以当前时间和截止时间中较早者核对整卷，最后处理到时或续答。仅切时区不改变截止时刻。时钟调快可能提前交卷，关机期间回拨到仍晚于上次已存时间的位置可能无法识别。此机制仅供本机学习。
- **候选二**增加同一次开机内的单调计时交叉检查。需要三端分别核实待机语义、重启识别、隐私声明和最低系统版本。缺少可靠的跨重启比较依据时，不能用旧开机时长计算新剩余时间。先不引入这一复杂度。
- 依[原计时规则](../../openspec/specs/timed-self-test/spec.md)，短卷 540 秒，长卷 2700 秒。若 23:49 到时，次日 00:10 才恢复，题库和原卷仍可核实时以截止日结算，用当前有效题限制回看。某题恰在截止时失效则先作废。冷启若已换库且无法还原旧卷，建议明确失效，不能改用新版答案追溯打分。

## 工程候选与需要取舍的地方

根据[产品候选](brainstorm.md)，学员希望在同一个错题本看到练习和自测中的错误。若同时采纳续考、保留最近 20 场成绩和错题合并，**优先验证一对文件、一个写入入口、两类逻辑记录**。这样沿用三端桥接和固定路径，各类作答可共用提交顺序。对应的代价见[容量估算](research.md)。

| 方案 | 能解决的问题 | 额外风险 |
| --- | --- | --- |
| 共用 `practice-a/b`，升版快照 | 一次替换同时结束草稿、记录成绩、更新自测汇总。日常练习的原轮、反馈和判定可原样保留 | 任一读写失败都可能影响两个入口。练习和自测不能各自缓存旧状态后独立覆盖。每次改选都可能传输全部历史 |
| 为自测另设固定文件对 | 减轻单份体积，独立处理损坏。可复用三端读写实现，拒绝任意文件路径 | 跨来源判定先后、清理和重试要另作协调。若两个独立状态都要改，不能假设两次文件替换同时成功 |
| 带事务的本机数据库 | 可按行更新并限制历史量 | 三端需重新验证依赖、迁移、事务失败与文件保护。超出当前文件方案的改动应另审 |

1. **升版与协调。** 若沿用文件对，建议读懂旧 `DLCP1` 后只向非活跃副本提交完整新状态。旧解析器会拒绝识别到的更高数字版 `DLCP`，要验证新旧副本混合、升级途中退出及旧应用误读。所有练习、自测、过期清理与成绩清空通过同一个写入入口，冲突时重读并核对操作是否仍适用。验证隔离时对比原练习的逐题汇总、轮次和反馈。共用快照后，文件整体摘要本来就会随自测变化。
2. **限制确认范围。** 若支持续考，建议开卷、改选、题位变更和交卷或放弃时更新进度。保存题库及规则版本、卷次、考区、题号与修订序列、选项标识、题位和必要时间。无需写每秒倒计时、图片、题文、解析、设备标识或完整点击流水。连续操作可以合并待写状态，界面显示哪些变更尚未确认。是否允许在等待时继续改选、关页可能丢多少步需在计划中明确。
3. **交卷与重试。** 截止前受理选择和完成写入的时刻分开记录。到点即关输入，等待在途保存核对完成。进程丢失时只能按读回的完整状态恢复，不能补造选择。一次状态替换同时结束草稿、登记本卷历史与更新自测汇总。提交或放弃后不再接收旧卷回调。丢回执先重读，按持久卷号、代次和目标状态识别已完成的操作，避免重复结算。
4. **异常与清除。** 老副本可能仍含已放弃的卷子或清空前的成绩。若较新副本损坏或丢失，简单回退会让旧卷复活或成绩重新出现。建议对无法证明状态的旧草稿暂停自动续考或评分，先说明风险。区分「清空成绩列表」与「删除全部学习数据」。前者应保留进行中的卷子与错题汇总，处理待执行的旧写请求并复核两份副本。若旧明细仍留在另一份文件，不能宣称已从设备彻底抹除。
5. **隐私和成本。** 既有 [128 KiB 估算](../practice/storage.md)中，单个满容量的写请求含两份旧值与一份新值，经 Base64 后约 524,359 字节。应另测最长卷、最大历史条数、连续改选时的实际字节数、写入延迟和倒计时流畅度。避免把题干、选项、记录内容或原生错误参数写入日志、埋点或截图附件。

## 待审批后的故障实验

以下均为建议，尚未执行。沿用[现有 Android 文件检查](../../androidApp/src/androidTest/java/com/jimmyyuyao/drivinglicensecn/PracticeStorageChecks.kt)的独立目录和合成内容。涉及破坏文件、故意中断或更换版本的实验使用隔离应用标识或测试容器。时间异常优先注入共享时钟。只记录版本、场景、前后状态、是否匹配和耗时。

| 场景 | 如何区分 | 建议通过条件 |
| --- | --- | --- |
| 关闭和重开 | Android 先后验证同进程重建、切后台再回、[am kill 与 force-stop](https://developer.android.com/tools/adb)后主动启动，核对进程是否真的变更。iOS 另测场景退出、挂起、终止重启。鸿蒙另测切后台、返回退出和一键清理 | 只显示可确认的状态，恢复原考区、题序和已存选择，原截止时间不顺延。若已到时，先结算或说明失效再接受操作 |
| 写入过程中断 | 在写入前、写一半、替换完成后回读前、回读后回执前分别中断。首次写入与已有两份各测一次。另测旧页面晚到回执、连续改答和读回冲突 | 只接受完整、合法且属于本卷的状态。无法确认时停止覆盖并允许重读。不能因旧回执撤销新答案或多记成绩 |
| 文件和权限异常 | 注入不可读目录、拒写、空间不足、空文件、截断、校验失败、新格式、同代冲突、大小恰达上限和超限一字节。iOS 增加受保护数据不可用场景 | 缺失、损坏和暂时不可读分别处理，保留原件。共用记录不能确认时不开放依赖它的写入和新卷，题库查阅与按范围背诵仍可用 |
| 计时与版本 | 两卷分别注入截止前 1 毫秒、恰到点、保存超时、关机跨日、回拨和仅改时区。增加换库、缺图、同库覆盖升级以及确认放弃后损坏新副本 | 不延时、不重判、不复活已确认放弃的卷。明确标记设备自然等待和模拟时钟的差异 |
| 隔离与备份 | 保留异地未完练习。比较改选、交卷、重试、淘汰第 1 场和清空成绩前后的练习汇总、轮次与反馈。另核对目录、备份标志、任务预览和本机日志 | 题库资格不变时原练习记录不变，自测错选只归集一次。第 21 场及清空列表均不撤销既有错次。单列换库和跨日清理。系统迁移与备份未验证时只声明应用不主动上传 |

本轮尚不能确定 iOS 与鸿蒙的实际回执时序、后台挂起和恢复点、设备文件保护、换机迁移，以及三端在低存储和突然断电下的表现。成功读回、强停恢复、设备重启与断电耐久是四项不同的验证结果，应在实施报告中分别列出。
