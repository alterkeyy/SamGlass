# 三星语音切换

Android / LSPosed 最小原型 v0.1.0。目标是在三星键盘的麦克风按钮上发起输入法切换，然后用目标键盘自己的语音按钮听写。目标键盘通过 Android 的当前输入会话提交识别文字。听写完成后用系统输入法切换器回到三星。

## 当前功能

- 设置页列出系统已启用的输入法，并显示其服务 ID。ChatFly、豆包等能否成为候选，以当前安装版本是否提供并已启用 Android 输入法服务为准。
- LSPosed 仅作用于三星键盘 `com.samsung.android.honeyboard`。每次点击检查按钮匹配、当前输入法和目标启用状态，使用三星输入法服务的 `switchInputMethod` 请求切换。
- 三星语音按钮可按完整 View 资源名或无障碍描述精确配置。诊断日志可选，记录三星 View 的资源名及切换请求，不记录输入内容。
- 模块没有网络、录音、无障碍服务或剪贴板相关权限。麦克风访问及听写由目标输入法按自己的权限和设置处理。

## 手机安装与验收

1. 先在 One UI 的 **设置 → 常规管理 → 键盘列表和默认键盘** 中启用目标输入法。手动切过去，在当前文本框听写一句，确认文字正常提交，再切回三星。这一步可以判断目标软件能否在同一个输入会话中听写。
2. 安装 `voicebridge-debug.apk`。在兼容传统 Xposed 接口和新 XSharedPreferences 的 LSPosed 中启用模块，作用域勾选 **三星键盘**。按照 LSPosed 提示重启，或强行停止三星键盘后重新唤起。
3. 打开「三星语音切换」，选好目标输入法并开启诊断。保留按钮字段为空并保存。打开试写区或备忘录中的文本框，调用三星键盘并点一次语音按钮。
4. 在 LSPosed 模块日志中查找 `VoiceBridge: Samsung input method created` 和点击时出现的 `VoiceBridge: Click resource …`。如能确定语音按钮的完整资源名，复制该资源名到按钮字段。若按钮没有独立 ID，可通过 UI 检查工具确认其 `content-desc`，填写与当前界面语言完全一致的描述。避免使用其他按钮也共享的资源名或描述。
5. 保存配置，在同一文本框中点击三星麦克风。确认键盘切到目标输入法，再点击目标键盘的麦克风并读一句话。确认文字进入原文本框，再通过系统选择器切回三星。配置完成后可关闭诊断。
6. 验证回退。把按钮字段清空并保存，确认三星原语音动作恢复。彻底停用时，在 LSPosed 取消勾选模块并重启三星键盘。

## 故障定位

| 表现 | 检查 |
| --- | --- |
| 目标不在下拉列表 | 在系统设置里启用目标输入法后返回。若系统本身也没有列出它，当前版本无法走输入法切换方案。 |
| 显示配置目录无法共享 | 确认 LSPosed 已启用模块并支持新 XSharedPreferences。重开设置页并保存。如果仍然出现，模块无法将配置提供给三星进程。 |
| 三星加载有日志，点麦克风没有对应 ID | 查看无障碍描述。若麦克风归属 System UI，或以自绘、触摸分发等方式处理而未经过三星进程内的标准 View 点击，本版需要针对该版本补充入口。 |
| 有 `Switch requested`，键盘没有切换 | 这条日志表示请求已发出。确认目标仍已启用、三星仍是当前输入法、当前文本框保持焦点。 |
| 切换成功但听写没上屏 | 在目标键盘内单独复测麦克风权限、听写流程及文本框兼容性。 |

## 构建

需要 Linux、JDK 17 或以上、Android SDK Platform 35、Build Tools 35.0.0 和 `zip`。可选 Platform Tools 用于手机安装。构建脚本使用 javac、D8、AAPT2、zipalign 与 apksigner。Xposed API 82 仅在编译时使用，APK 由 LSPosed 提供运行时接口。

安装 [Android SDK Command-Line Tools](https://developer.android.com/studio#command-tools) 后执行：

```bash
export ANDROID_SDK_ROOT=/path/to/android-sdk
"$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" --licenses
"$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/sdkmanager" \
  "platforms;android-35" "build-tools;35.0.0" "platform-tools"
./build.sh
```

APK 位于 `app/build/outputs/apk/debug/voicebridge-debug.apk`。首次构建会下载公开的 Xposed 编译接口，也可以通过 `XPOSED_API_JAR` 指向已有的 API 82 JAR。脚本会生成并复用本地调试签名。如果重新构建时使用了不同签名，Android 会拒绝覆盖安装旧版。可用 `adb install -r app/build/outputs/apk/debug/voicebridge-debug.apk` 安装同签名版本。

## GitHub 调研

| 项目 | 与本需求的关系 |
| --- | --- |
| [HoneyBoard X](https://github.com/sampple-korea/honeyboard-x) | 同样在三星键盘进程中用 LSPosed 增加语音功能。其 README 标明目标三星键盘版本为 5.9.40.75，走 Gboard Rambler 语音服务并要求 Google API Key。它提供了三星工具栏版本适配的参考。 |
| [FUTO Voice Input](https://github.com/futo-org/voice-input) | 提供可由部分第三方键盘调用的 Android 语音输入，支持语音 IME 子类型与识别 Intent。适合参考 Android 的语音入口。 |

本项目独立编写。公开仓库检索中未找到已经验证能从三星键盘切换到 ChatFly 或豆包并自动听写的成品。

## 验证范围

云端可验证 APK 编译、签名与安装包结构。One UI 8.5 的真实麦克风 View、ChatFly 和豆包服务可用性，以及端到端语音上屏需要按上面的手机验收步骤验证。自动开始录音和自动切回属于后续适配，每个目标输入法需要分别确认其录音开始、完成和取消入口。
