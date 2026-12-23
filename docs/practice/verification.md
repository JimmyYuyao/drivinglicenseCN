# 第三阶段验收与实现自审

2026-12-23 · `add-offline-practice` · 基线 [cdd6ae8](https://github.com/JimmyYuyao/drivinglicenseCN/commit/cdd6ae8fbeff1f7e6bcb5917096d06b462fd6646)。范围见[批准的计划](../../openspec/changes/archive/2026-12-23-add-offline-practice/plan.md)与[决定 D011 至 D014](../decisions.md)。

**结论**　Android 0.3.0 调试版完成两台模拟器验证。iOS 与鸿蒙完成宿主接入及下表列出的检查，缺目标端完整构建和实测。当前结果用于开发验收。上架前需补目标平台实机、读屏、备份行为及发行签名验证。

## 本机自动化结果

Windows、JDK 17、Gradle 8.9、Kuikly 2.22.0、Android SDK 34、Build Tools 34.0.0。需要首次联网解析 Android 测试依赖，缓存齐备后离线复跑。

| 检查 | 结果 |
| --- | --- |
| `.\gradlew.bat --offline -p checks test --rerun-tasks` | 81 项通过，无失败、跳过或错误。原有地区 18、首页 6、题库 15。新增练习 16、流程 20、存储 6 |
| `python -m unittest discover -s scripts` | 25 项通过。题库检查 16 项及入口检查 9 项，含反例 |
| `python scripts/check_entries.py` | 三端均匹配 StudyHome、题图资源和 KRPracticeModule。核对了 Xcode 构建目标和鸿蒙注册 |
| `python scripts/question_bank.py check` 及带基线检查 | 题库 20261223.2 共 238 题，未选 200，两地各 230，共同 222。源码与 APK 中的 12 张题图一致 |
| `.\gradlew.bat --offline :androidApp:assembleDebug :androidApp:assembleDebugAndroidTest` | 两包均构建成功。[设备文件测试](storage.md)在雷电通过，首次 160 ms，最终包复跑 359 ms |

共享测试报告在 `checks/build/test-results/test/TEST-*.xml` 和 `checks/build/reports/tests/test/index.html`。持续集成检查[六份报告存在且非空](../../.github/workflows/verify.yml)。本机可从仓库根目录复现带基线的 APK 验证。

```powershell
$apk = "androidApp/build/outputs/apk/debug/androidApp-debug.apk"
python scripts/question_bank.py check --base cdd6ae8fbeff1f7e6bcb5917096d06b462fd6646 --apk $apk
& "$env:ANDROID_HOME/build-tools/34.0.0/apksigner.bat" verify --verbose $apk
& "$env:ANDROID_HOME/build-tools/34.0.0/aapt.exe" dump permissions $apk
```

本机 APK 构建号 4，9,913,856 字节。调试签名 v1、v2 通过。只声明应用自有的 KUIKLY_NOTIFY 和 DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION，无联网、定位或外部存储权限。该文件的 SHA-256 为 `2FD9FC833B9FDCD854B001C8231DC757F2F0E1E73BF1FAED0FF13250838C831D`，不同机器签名与构建结果可有差异。Git 只保存源码、文档和专用环境的合成练习截图。

## 雷电 Android 9

雷电 9.5.39.0 的独立实例 DrivingCN-QA，320 dpi，720 × 1280，另以 720 × 1600 检查长屏。只使用指定实例，没有操作其他雷电实例。

1. 从已安装的 0.2.0 用同签名 `install -r` 覆盖升级，首次安装时间仍为 2026-12-23 00:49:27。初次启动记录 822 ms。未预选城市，首页已练 0/200。
2. 选南京，进入全国通行专项 T001。从 A 改选 B，连点提交。先见 B 的误区，再见正确项 A 和解释，累计错 1 次。切换明暗不增加次数。强停重开，首页未选地区。主动继续南京后仍在原题反馈页。下一题 T002 放大、返回、强停再进，仍为同一道待答题。
3. 换昆山，确认替换未完练习并重练。相同 T001 未预选、未提前显示反馈。再次答错时仅一道待重练，累计错 2 次。结算 0/1 后回看错项。再练选 A 答对，冷启动待重练为 0，仍能继续查看最后反馈。
4. 用最终包覆盖同库开发版，长屏浅色下继续最后反馈。打开系统显示设置再返回，原页可继续结算，显示答对 1、答错 0、正确率 100% 和「选择其他练习」。用 ADB 单独发起新的启动意图可回到首页，此时仍可主动续练。
5. 长屏结算后一次强停重开停在白屏，系统记录 `failed to attach`。未取得应用异常栈，原因尚未确定。还原原始尺寸并重启专用实例，三次重新启动均出现首页。最后核对已练 1/200、待重练 0，已结算的练习没有续练入口。再从查阅目录打开全国判断题并返回，进度仍相同。保留这一异常，发布前在真机重测连续启停。测试结束核对雷电恢复 720 × 1280 和浅色模式，两台专用模拟器均已关停。

| 南京练习中断后 | 改选后尚未提交 | 恢复原错因 |
| --- | --- | --- |
| <img src="resume.png" width="210" alt="明确继续南京"> | <img src="choice.png" width="210" alt="已选 B"> | <img src="mistake.png" width="210" alt="已记录一次错误"> |
| **最后一题纠正** | **长屏重练结算** | **断网随机练习** |
| <img src="corrected.png" width="210" alt="最后一题已移出待重练"> | <img src="result.png" width="210" alt="重练一题后结算"> | <img src="offline.png" width="210" alt="飞行模式下随机题"> |

## Android 15 断网、异常与无障碍节点

独立 AVD DrivingCn35，640 × 1280，320 dpi。开启飞行模式，关闭 Wi-Fi，操作前后 `dumpsys connectivity` 均显示 `Active default network: none`。

- 主调试包从 0.2.0 升级到 0.3.0，首次安装时间保留。冷启动 3027 ms。查阅全国管理 M001，展开解析和依据，返回后已练 0/200、待重练 0，练习目录仍为空。
- 随机首题 P032，选 B 尚未提交就强停。重开主动继续仍为 P032，第 1/10 题，选项未选中，提交暂不可用。重新选择 B「错误」并提交，反馈答对。
- 对使用独立应用 ID 后缀 `.laboratory` 的本地副本注入故障。仅在其首次建轮并确认只有 practice-a 时，用调试身份在未使用的 practice-b 路径新建空目录。提交 A001 时读写保护拒绝操作，原副本仍在，提示重新读取，未透露答案。移除测试创建的空目录后重读，保留选项并提示上一步未存。重新提交只累计错 1 次。首轮验证强停后为 1/200、待重练 1。修正页面刷新后重建隔离包再跑，确认提示与记次。测试后卸载隔离副本。
- 用 UI Automator 检查可访问节点。A001 提交前只读到题干、选项、所选状态和操作，未见答案、考点或解析。P032 恢复后可区分暂不可用和已提交。节点检查未覆盖完整 TalkBack 朗读、放大字体、VoiceOver 或鸿蒙读屏。

| 无法确认保存 | 恢复后保持未判题 |
| --- | --- |
| <img src="failure.png" width="230" alt="未确认保存，重新读取"> | <img src="retry.png" width="230" alt="已核对进度，可主动重新提交"> |

## 三端分项记录

| 平台 | 共享编译与宿主检查 | 原生编译和打包 | 安装、启动、交互及杀进程 |
| --- | --- | --- | --- |
| [Android](../android.md) | Kotlin 及模块注册通过 | 调试包和设备测试包通过 | 雷电与 AVD 通过上述路径，一次启动异常已记录。无真机或发布签名验证 |
| [iOS](../ios.md) | `:shared:podspec :shared:generateDummyFramework` 成功，核对 Objective-C 文件及目标引用 | Windows 缺 Xcode、CocoaPods，未编译真实框架与宿主，未产出 IPA | 未执行。需验证方法分发、回执、备份排除与进程恢复 |
| [HarmonyOS](../harmonyos.md) | 使用 `-c settings.ohos.gradle.kts`，`:shared:compileKotlinOhosArm64 :shared:stageOhosAssets` 通过，暂存 14 张图逐字节一致 | `:shared:stageOhosDebug` 在链接时报 `OHOS SDK is not found`，缺 ohpm 和 hvigor，未编译 ArkTS 或生成 HAP | 未执行。需验证自定义模块实例、异步文件操作、系统迁移与续练 |

## 对照规格自审

| 规格 | 核对内容和处理 |
| --- | --- |
| [学习入口](../../openspec/specs/study-entry/spec.md) | 只读查询与练习隔离。读取中、失败和无可用题的状态独立处理。首页仅主动恢复原区。补充重读后的提示刷新 |
| [练习](../../openspec/specs/practice/spec.md) | 共享测试验证全国事故 10 + 10 + 2，属地 8 题不补，随机恢复和判题按标识匹配。检查图片过期回调、重复点击、跨日和重练不泄题。修复原轮跨日消失后确认页仍留存的问题。重练结束提供选择其他练习的入口 |
| [学习记录](../../openspec/specs/learning-records/spec.md) | 单测覆盖 T001、JS001、NJ001 切区统计，错错对错、只记一次、回执丢失与损坏恢复。补充超大格式编号拒绝写入的回归测试。容量和保护边界见[存储说明](storage.md) |
| [题库](../../openspec/specs/question-bank/spec.md) | 基线比对未改写编辑源、冻结清单、生成题库或题图。构建号可单独升至 4，新库的首发构建号仍严格验证。未增加授权不明内容，保留两道急救题待审缺口 |

本轮未引入账号、同步、模考、背诵卡片或长期掌握判定。学习统计按[练习规则](rules.md)解释。上述自动测试、模拟器操作与静态核对各有范围，未逐题人工操作 238 道题。
