> 本页保留 0.5.0 及以前的 DLCP1 实现。当前版本见 [0.6.0 学习记录、恢复与回退](../self-test-progress/storage.md)。

# 离线练习记录与恢复

2026-12-23 · 参见[方案取舍](research.md)、[决策记录](../decisions.md)和[练习与复习规则](rules.md)。本机按一个学习者设计。应用不主动上传学习记录，无账户、跨设备合并或完整作答流水。仅改选还没有提交，退出后不保留勾选。

## 日常练习何时可以放心退出

建轮、提交、前进、移出失效题和结算都产生一份候选状态。写入后会重新打开文件核对，再显示已确认的反馈或下一步。中断前未收到确认时，重开应用或重试会先读取两份文件。若目标状态已写成，就从该状态继续。仅在确定未写成时才考虑再次提交，答题记录不会因回复迟到而重复增加。设备电源故障、系统清理、卸载重装和系统备份还原均不在保证范围内。

## 限时自测的保存边界

0.5.0 的[限时自测会话](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/selftest/SelfTestSession.kt)只在当前页面内存中保存考区、卷长、题序、选择、截止时刻和结果。改选覆盖本卷草稿。交卷后可在本次成绩页和错选、未答题详情间往返。主动放弃、从成绩返回首页、页面重建或进程终止后均无法找回本卷。

切到后台会暂停界面刷新，截止时刻保持不变。回到原页面时按设备时间核对剩余时长，超时按原截止时刻复核整卷后自动交卷。系统时间调快可能提前交卷，回拨到已观测时间之前会中止本卷。交卷后才失效的题只影响回看。详见[计分和失效规则](rules.md#限时自测)。

自测不调用练习提交，不占用未完练习的位置，也不写已练数、错题本或成绩历史。若已完成读回且题库和适用性未变，可在自测前后比较 `practice-a` 与 `practice-b` 的存在状态及字节摘要，两者都应保持原样。换库、跨日或缺图时，练习仍按自身规则清理失效内容，必要时会更新文件。[自测会话测试](../../shared/src/commonTest/kotlin/com/jimmyyuyao/drivinglicensecn/domain/SelfTestTest.kt)覆盖异地未完轮次、迟到的读取回执、记录异常和练习独立清理。

## 错题本、背诵与升级

0.5.0 沿用 `DLCP1` 和原有两份文件。[错题本](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/recall/Review.kt)从有效题和逐题汇总中读取上次判定、累计错次和最近错选，不另存错题副本。错题筛选、页码、背诵位置、是否揭晓及返回路径只保留在当前会话。题库和适用性不变时，查阅、翻卡、查看错因、进入重练设置或取消替换均不写练习文件。题库可用时，即使读取练习记录失败，也能查阅题库、按范围背诵和做限时自测。依赖记录的入口须等待恢复。

[JournalTest](../../shared/src/commonTest/kotlin/com/jimmyyuyao/drivinglicensecn/domain/JournalTest.kt)使用两种合成样本。独立构造的 0.3.0 文件中，南京的全国通行练习首题 T001 已提交 B 并停在反馈页。0.4.0 样本从上次新增的 T057、T058 建轮，首题 T057 已提交 A。

| 升级情形 | 共享层恢复结果 |
| --- | --- |
| 仅更新应用，题库保持 `20261223.2` | 原文件不变。主动续练后恢复南京、原题序 T001–T010 和 T001 错选 B 的反馈 |
| 0.3.0 → 0.5.0，题库从 `20261223.2` 升至 `20261223.4` | 保存新版本并结束旧轮，提示题库已更新。T001 错次仍为 1，最近错选 B 保留原题库版本。重新开练使用现行题目，未勾选任何选项 |
| 0.4.0 → 0.5.0，题库从 `20261223.3` 升至 `20261223.4` | 旧轮结束，已提交的汇总原样保留。T057 仍可从待重练找到 |

本次保留 0.4.0 的 250 题及其原修订，另加 T065–T088。错题展示时核对题号、修订、范围和选项标识，不按新答案重新判分。跨版本单测使用内存存储，设备覆盖安装和冷启动另行验证。此前 0.3.0 → 0.4.0 换库保留 238 道原题的记录见[第四阶段报告](../review/verification.md)。

## 两份独立快照

[共享协议](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/Storage.kt)区分三个结果。`Slots(null, null)` 仅指两份都确认不存在，`Slots` 中的空串代表一个存在但为空的文件，整个回执为 `null` 表示无法确认，禁止当成新用户。两份文件名固定为 `practice-a` 与 `practice-b`，无外部路径参数。

[PracticeJournal 和 RecordFormat](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/domain/practice/PracticeJournal.kt)把逐题汇总与未完轮次合并编码成 UTF-8 文本。首行含格式标识 `DLCP1`、正文字节数和 Adler-32，用于发现截断及意外损坏。正文保存递增代次、题库版本、累计确认序号与汇总行数，随后是每题最近判定、最近错选与次数，以及可选的轮次和已交前缀。不保存题文、图片、账号、设备标识或每次作答的明细。校验值不提供身份验证或加密。

1. 读两份文件。无法读取、超限、非 UTF-8 或发现不支持的新格式时停止写入。保留原文件，允许查阅和安全重试。
2. 可解析的两份以代次最高者为准。同代内容冲突或两份都损坏时停止写入。只有一份完整而另一份是可识别的损坏记录时，使用完整副本并提示可能丢失最近一步。只有一份且另一份缺失也可恢复。
3. 共享层选取非活跃副本。一次操作由预期的两份原内容、候选代次及完整目标状态共同识别。每次原生请求另带请求号，不能把请求号当成永久作答 ID。
4. 每个宿主的所有读写串行执行，覆盖前重新读取并逐字节核对两份旧内容。有冲突则只返回实际内容。若完全相符，仅写目标副本，关闭后重读两份并核对未改动的另一份。共享层再次解码，确认代次和整份预期状态。此设计仅支持当前单进程宿主。

## 三端适配

[Kuikly 模块](../../shared/src/commonMain/kotlin/com/jimmyyuyao/drivinglicensecn/PracticeModule.kt)通过 `KRPracticeModule.transact` 异步往返。桥接字段使用 Base64 传输字节，`-` 代表缺失，`+` 后接编码数据，单独的 `+` 表示零字节。这样换行、引号、中文不会被桥接层重新解释。宿主仅传递字节，不判题。异常回传无数据的结果，不打印参数、文件内容、作答或原始错误。模块销毁后不依赖旧页面接收回执。

| 平台 | 路径与串行方式 | 保护和验收 |
| --- | --- | --- |
| [Android](../../androidApp/src/main/java/com/jimmyyuyao/drivinglicensecn/KRPracticeModule.kt) | 应用 `noBackupFilesDir`，进程内单线程执行器，主线程回复 | [AtomicFile](https://developer.android.com/reference/android/util/AtomicFile) 完成替换，写入前核对目录，读时识别旧系统备份文件。使用[不参加自动备份的目录](https://developer.android.com/reference/android/content/Context#getNoBackupFilesDir()) |
| [iOS](../ios.md) | Application Support 下的 Practice 子目录，独立串行队列，主线程回复 | Foundation 原子写入，目录设置排除系统备份属性，仍需 Mac 验证 |
| [HarmonyOS](../harmonyos.md) | 应用 `filesDir`，模块实例共享串行 Promise 队列 | 异步文件 API 核对写入长度、同步、关闭再读取。系统备份与设备迁移行为待验证 |

## 容量及检查范围

单份上限 128 KiB，按文件的 UTF-8 字节数检查。两份文件都保留完整快照。下表列出实测或按格式独立复算的体量，便于扩库时复评。写请求以两份旧数据与一份新数据等长、请求号一位、紧凑 JSON 为例，不含框架封装，实际长度会受转义和请求号影响。

| 样本 | 单份文件 | 单个桥接字段含标记 | 写请求估算 |
| --- | ---: | ---: | ---: |
| 0.5.0 的 `JournalTest.fullBankCapacityAndLimit`，274 个题号，每题 9,999,999,999 次作答及错答，另带一轮十题未交 | 29,338 字节 | 39,121 字节 | 约 117,427 字节 |
| 0.4.0 的 `JournalTest.fullBankCapacityAndLimit`，250 个题号，每题 9,999,999,999 次作答及错答，另带一轮十题未交 | 26,794 字节 | 35,729 字节 | 约 107,251 字节 |
| 同版按格式复算，250 行、14 字符题号、18 字符版本、10 位修订、19 位计数、苏州全市范围、十题已交 | 53,749 字节 | 71,669 字节 | 约 215,071 字节 |
| 0.3.0 历史测试，238 个题号，同等次数及未交轮次 | 25,522 字节 | 34,033 字节 | 约 102,163 字节 |
| 0.3.0 历史复算，238 行，同等字段宽度及已交轮次 | 51,229 字节 | 68,309 字节 | 约 204,991 字节 |
| 单份恰达限制 | 131,072 字节 | 174,765 字节 | 约 524,359 字节 |

满库样本合成了全部题号的汇总，包含不同城市的记录。JVM 测试测量单份文件编码长度并验证可恢复。单个桥接字段按 `1 + 4 × ceil(字节数 / 3)` 计算，示例请求按三字段加 64 字节计算。长度压力样本仅用于估算字段宽度。以上数字不能代表三端实际吞吐。若满库接近上限、写入延迟影响练习或需要长期流水，须复审分文件或数据库方案。不得自行丢弃旧错题挤出空间。

## 复现验证

从仓库根目录运行 `python scripts/check_entries.py` 及 `python -m unittest discover -s scripts -p test_check_entries.py`，检查名称、注册及 iOS 目标。通过 `.\gradlew.bat -p checks test --tests "*JournalTest" --tests "*SelfTestTest"` 核对编解码、假存储和自测隔离，报告在 checks/build/test-results/test。静态检查无法证明原生模块能被调用。

在[已核对序列号的 Android 测试实例](../android.md)中执行如下 PowerShell 命令。先确认 `$adb` 指向 Android SDK 的 adb.exe，`$serial` 为专用模拟器，测试会重启被测应用进程。

```powershell
.\gradlew.bat :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest
& $adb -s $serial install -r androidApp/build/outputs/apk/debug/androidApp-debug.apk
& $adb -s $serial install -r -t androidApp/build/outputs/apk/androidTest/debug/androidApp-debug-androidTest.apk
& $adb -s $serial shell am instrument -w com.jimmyyuyao.drivinglicensecn.test/com.jimmyyuyao.drivinglicensecn.PracticeStorageChecks
```

[Android 设备文件测试](../../androidApp/src/androidTest/java/com/jimmyyuyao/drivinglicensecn/PracticeStorageChecks.kt)使用全新缓存子目录和合成内容，未指向用户练习文件。覆盖首次读取、中文换行、128 KiB 边界、超限、空文件、短数据替换长数据、无效目录、不同槽冲突、后台写入顺序及主线程回调。

0.3.0 在雷电 9.5.39.0、Android 9 上取得 `PracticeStorageChecks PASS (160 ms)`，该版最终调试包复跑为 359 ms。这是整组设备测试的耗时，验证同进程文件重新打开及原生回执。应用桥接和杀进程恢复见[第三阶段实测](verification.md)。0.4.0 的设备验证见[第四阶段验证记录](../review/verification.md)。0.5.0 的升级、自测和设备文件核对见[第五阶段验证记录](../self-test/verification.md)。
