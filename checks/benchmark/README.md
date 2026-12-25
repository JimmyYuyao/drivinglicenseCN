# 第九阶段 Android 隔离保存基准

仅在可丢弃的专用模拟器运行。测试程序在 `build/phase9` 内复制两套 Gradle 工程，应用 ID 分别以 `.bench9base`、`.bench9next` 结尾。脚本只覆盖这两个测试包自己的两槽合成记录，普通应用、题库和真实进度不参与。不要给探针加入用户文件、真实题号、选项或回执内容的日志。探针会自动启动自测，仅供测试，不能分发。

## 准备

在仓库根目录使用 Python 3.10+、Git、JDK 17 和 Android SDK 34。应保留 0.9.0 提交 5a0a367。基线从 Git 归档提取，候选复制当前应用及共享源码。使用新的工作副本或空的 base、next 目标路径。脚本拒绝在已存在的工程目录上混用旧产物。

```powershell
$env:ANDROID_HOME = "$HOME\AppData\Local\Android\Sdk"
$env:DLCP_FIXTURE_DIR = Join-Path (Get-Location) "build\phase9\samples"
$env:DLCP_FIXTURE_NOW = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds().ToString()
.\gradlew.bat -p checks test --rerun-tasks --tests "*JournalFixtureTest"
python checks/benchmark/test_run.py
python checks/benchmark/prepare.py base
python checks/benchmark/prepare.py next
.\gradlew.bat -p build/phase9/base :androidApp:assembleDebug
.\gradlew.bat -p build/phase9/next :androidApp:assembleDebug
```

两个 APK 在相同位置植入 [100 次改选](selection.kt.in) 和 [分段计时](prepare.py)。独立测试包开一份真实百题卷，首个改选前等 1,200 毫秒，图题另等实际加载成功，之后每次等上一笔确认，再间隔 60 毫秒。交替选择 A 和 B，检查当前题选择与保存在草稿中的选择一致。每次启动均由现有组卷逻辑抽卷，题目顺序可能不同。不要在并发构建或其他重负载期间测量。

## 运行

先用 adb devices -l 和模拟器管理器核对专用序列号。每个命令安装隔离包，在应用私有目录写入两份相同的合成样本，然后启动该实例。每个负载一次，按相反顺序再跑一轮。请对两种系统各执行一遍。

```powershell
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
& $adb devices -l
$serial = Read-Host "专用测试模拟器序列号"
python checks/benchmark/run.py $serial base 1 --adb $adb
python checks/benchmark/run.py $serial next 1 --adb $adb
python checks/benchmark/run.py $serial next 2 --adb $adb
python checks/benchmark/run.py $serial base 2 --adb $adb
```

正常完成须先核对 APK 的包名、夹具的版本、两类汇总的身份与实际加载量，再产生一次开卷和 100 次连续的写入请求，每一步的选择和确认一致。起始样本无未交卷。旧版用 360-normal 和 360-full，新版用 normal 和 full。普通组为空进度。满载组分别包含 360 和 500 道真实题号的两类合成汇总、十题反馈和 20 场百题历史。旧版的合成 500 边界只做容量回归。夹具见 [JournalFixtureTest](../src/test/kotlin/com/jimmyyuyao/drivinglicensecn/domain/JournalFixtureTest.kt)。

## 读数

[run.py](run.py) 将测量结果保存在 build/phase9 下以设备、版本、负载和轮次命名的 JSON。每份只有 100 个改选样本。每组升序排列，第 95 个为 P95。两轮合并则取 200 个中的第 190 个。建议报告中位数、P95 和最大值，同时保留两轮各自的结果。

- `shared_ms` 每行分别为总用时、从接收选择到进入桥、请求构造、桥接往返、回包解码比较、其余确认时间，单位毫秒。沿用应用的时间源，测量中不可手工调整设备时钟。
- `native` 每行分别为请求序号、请求 JSON 字符数、回包中两份完整槽字符串的字符数、宿主解析与写前读取比对、同步替换、重新读取比对与构造回执。后三项来自 Android 单调时钟，单位微秒。宿主阶段包含于桥接往返，不可将两端时钟直接相减或把两部分重复累加。
- 组卷、启动、首笔确认前等待、主动间隔、其他屏幕渲染不计入单笔确认。模拟器 P95 反映当次测试环境的延迟分布，仍需结合真机评估。

结果文件不可重名。复测换用新轮次号，保留异常记录。候选每组 P95 上限为 500 毫秒，超限时命令返回失败。[第九阶段报告](../../docs/bank-expansion/report.md)列出全部组次。

复跑第八阶段需在独立工作目录检出 [5a0a367 的原始脚本及说明](https://github.com/JimmyYuyao/drivinglicenseCN/tree/5a0a367e37fc9c29738e93aecc4c841cf4636885/checks/benchmark)，按旧说明使用 0.8.0 基线与旧夹具。
