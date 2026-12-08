# 三星语音切换

Android / LSPosed v0.2.0。从三星键盘麦克风打开目标输入法，由目标键盘自己录音、识别并向当前文本框提交文字。支持固定目标和每次打开系统输入法选择器。为特定目标配置麦克风按钮后，可试用自动开始听写。听写完成后用系统输入法切换器回到三星。

## 当前功能

- 使用 Google Material Components 的 Material 3 主题和控件，支持跟随系统深色主题及受支持设备的动态颜色。
- 设置界面提供配置状态、当前目标服务 ID、快速暂停、日志开关和独立试写区。

- 设置页列出系统已启用的输入法，并显示其服务 ID。ChatFly、豆包等能否成为候选，以当前安装版本是否提供并已启用 Android 输入法服务为准。
- LSPosed 默认建议作用域为三星键盘 `com.samsung.android.honeyboard`。每次点击检查按钮匹配、当前输入法和目标启用状态，使用三星输入法服务的 `switchInputMethod` 请求切换。
- 三星语音按钮可按完整 View 资源名或无障碍描述精确配置。诊断日志可选，记录三星 View 的资源名及切换请求，不记录输入内容。
- 模块没有网络、录音、无障碍服务或剪贴板相关权限。麦克风访问及听写由目标输入法按自己的权限和设置处理。

## 手机安装与验收

1. 先在 One UI 的 **设置 → 常规管理 → 键盘列表和默认键盘** 中启用目标输入法。手动切过去，在当前文本框听写一句，确认文字正常提交，再切回三星。这一步可以判断目标软件能否在同一个输入会话中听写。
2. 安装 `voicebridge-debug.apk`。在兼容传统 Xposed 接口和新 XSharedPreferences 的 LSPosed 中启用模块，作用域勾选 **三星键盘**。按照 LSPosed 提示重启，或强行停止三星键盘后重新唤起。
3. 打开「三星语音切换」，选好目标输入法并开启诊断。保留按钮字段为空并保存。打开试写区或备忘录中的文本框，调用三星键盘并点一次语音按钮。
4. 在 LSPosed 模块日志中查找 `VoiceBridge: Samsung input method created` 和点击时出现的 `VoiceBridge: Click resource …`。如能确定语音按钮的完整资源名，复制该资源名到按钮字段。若按钮没有独立 ID，可通过 UI 检查工具确认其 `content-desc`，填写与当前界面语言完全一致的描述。避免使用其他按钮也共享的资源名或描述。
5. 保存配置，在同一文本框中点击三星麦克风。确认键盘切到目标输入法，再点击目标键盘的麦克风并读一句话。确认文字进入原文本框，再通过系统选择器切回三星。配置完成后可关闭诊断。
6. 验证回退。把按钮字段清空并保存，确认三星原语音动作恢复。彻底停用时，在 LSPosed 取消勾选模块并重启三星键盘。

## 试用自动开始听写

1. 先完成手动切换与上屏验收，固定选择一个目标键盘。
2. 在 LSPosed 中为本模块额外勾选该目标输入法。按 LSPosed 提示重启，或停止并重新唤起目标键盘。
3. 在目标键盘打开时，用设备的 UI 检查工具确认其麦克风的唯一资源 ID 或完整无障碍描述，填写到「自动开始听写」并保存。改变目标时需要重新配置。
4. 点三星麦克风，观察目标键盘是否自动开始录音。目标键盘须在新会话显示可点击的 Android View。若厂商自绘、处理方式不同、控件还未出现或 LSPosed 未加载，直接使用目标键盘麦克风即可。
5. 验收误触。用系统选择器手动切到目标键盘时不会产生自动启动请求。再次用三星入口切换时，同一请求最多触发一次。清空目标按钮配置即可关闭自动启动。

自动启动请求在当前三星输入法发起切换时创建，四秒内只能由配置的目标输入法在相同编辑应用中领取一次。模块只读按钮资源名和描述，不读取录音或编辑区文字。

## 故障定位

| 表现 | 检查 |
| --- | --- |
| 目标不在下拉列表 | 在系统设置里启用目标输入法后返回。若系统本身也没有列出它，当前版本无法走输入法切换方案。 |
| 显示配置目录无法共享 | 确认 LSPosed 已启用模块并支持新 XSharedPreferences。重开设置页并保存。如果仍然出现，模块无法将配置提供给三星进程。 |
| 三星加载有日志，点麦克风没有对应 ID | 查看无障碍描述。若麦克风归属 System UI，或以自绘、触摸分发等方式处理而未经过三星进程内的标准 View 点击，本版需要针对该版本补充入口。 |
| 有 `Switch requested`，键盘没有切换 | 这条日志表示请求已发出。确认目标仍已启用、三星仍是当前输入法、当前文本框保持焦点。 |
| 切换成功但听写没上屏 | 在目标键盘内单独复测麦克风权限、听写流程及文本框兼容性。 |

## 构建

需要 JDK 17 或以上、Android SDK Platform 35 和 Build Tools 35.0.0。命令如下：

```bash
export ANDROID_HOME=/path/to/android-sdk
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
  "platforms;android-35" "build-tools;35.0.0" "platform-tools"
./build.sh
```

`build.sh` 依次请求 APK、单元测试和 Android Lint。Gradle Wrapper 固定为 8.11.1。首次运行需要获取 Android Gradle Plugin、Material Components 和 Xposed 编译接口。Xposed API 仅用于编译，运行时由 LSPosed 提供。

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。本次交付使用原型的调试签名，可以覆盖此前从本对话下载的 v0.1.0。源码包没有签名私钥，独立构建使用你环境的调试密钥。证书不同的 APK 不能覆盖安装。

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
git log --oneline
```

测试报告位于 `app/build/reports/tests/testDebugUnitTest/index.html` 与 `app/build/reports/lint-results-debug.html`。

## GitHub 调研

| 项目 | 与本需求的关系 |
| --- | --- |
| [HoneyBoard X](https://github.com/sampple-korea/honeyboard-x) | 同样在三星键盘进程中用 LSPosed 增加语音功能。其 README 标明目标三星键盘版本为 5.9.40.75，走 Gboard Rambler 语音服务并要求 Google API Key。它提供了三星工具栏版本适配的参考。 |
| [FUTO Voice Input](https://github.com/futo-org/voice-input) | 提供可由部分第三方键盘调用的 Android 语音输入，支持语音 IME 子类型与识别 Intent。适合参考 Android 的语音入口。 |

本项目独立编写。公开仓库检索中未找到已经验证能从三星键盘切换到 ChatFly 或豆包并自动听写的成品。

## 验证范围

云端通过 Gradle 构建、APK 签名与对齐检查及 Android Lint（0 个错误）。7 项逻辑测试覆盖按钮匹配、配置缺失及暂停回退、自动启动会话有效期、一次性领取和编辑应用匹配。另有 2 项 Robolectric 测试覆盖 Material 3 设置页启动、暂停状态跨重建保存，以及深色主题下控件加载。系统模拟器在安装阶段发生系统服务重启，未用于认证录音或实际输入法切换。One UI 8.5 的真实麦克风 View、ChatFly 和豆包服务可用性，以及上屏与自动启动需要手机验收。切回三星仍由用户通过系统选择器完成。
