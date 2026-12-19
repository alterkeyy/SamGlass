# SamGlass · 星璃

Android / LSPosed API 102 · v1.0.3。支持三星键盘玻璃主题、搜狗细胞词库、切换输入法和直接语音识别。默认沿用切换输入法模式，云端语音识别需要手动配置。

首页显示应用与键盘版本、框架授权及键盘进程应答状态。「打开键盘预览」在首页原地试写。「运行环境」可进入三星键盘应用信息；「词库 → 管理 → 三星键盘词库」打开三星自带的 CellDictTabActivity，需要模块已连接。

## 键盘美化与词库

安装 `SamGlass-debug.apk`，在 LSPosed 中为 `io.github.batterSamKeyboard` 勾选三星键盘，重启键盘进程。旧版 VoiceBridge 和 BetterHoneyboard 请取消相同作用域，避免重复处理。旧包的应用设置不会自动迁移。

- 开启「键盘美化」，点「打开键盘预览」。拖动滑块实时调整模糊强度（0–100）、背景和按键不透明度（0–100%）、键盘与弹窗圆角（0–48 dp）。默认开启「统一三段背景」，相邻圆角为 0 时共用背景。关闭后可以分别调整顶部和底部的模糊与不透明度。
- 「启用圆角」控制全部区域。在顶部、键盘、底部中选择区域，再选择统一、上下分别或四角独立。各模式分别保存滑块数值，关闭圆角不会清空设置。
- 浮动模式下，底部样式作用于拖动条。统一背景时拖动条沿用键盘的颜色、透明度和模糊，底部圆角落在拖动条外侧。
- 「…」工具菜单、「模式」页、剪贴板和表情面板共用键盘背景。剪贴板卡片沿用按键不透明度和描边，文字、图片和选中状态由三星键盘绘制。SamGlass 不读取剪贴板内容。
- SamGlass 设置页在键盘下方继续绘制滚动内容。其他应用如果把页面缩到键盘上方，系统只能模糊该应用留下的底色。预览时可降低背景不透明度以观察变化。
- 打开「按键玻璃描边」可调节描边强度（0–100%，默认 50%）。上沿高光和右下反光按短边缩放，保留主题原有的按键轮廓。
- 按键内描边以当前按键背景为准，保留 Keys Cafe 布局和事件处理。视觉效果参考 [fcitx5-enhanced](https://github.com/rebron1900/fcitx5-enhanced)。Android 12 及以上使用系统窗口模糊或三星 SemBlurInfo。系统禁用模糊时仍可调节透明度，设置页的调用状态不能证明设备实际合成了模糊。
- 「本机学习词库」只显示学习文件大小和更新时间。点击「查看词条」可查看标准 SCEL 词库的权重前 100 项，以及词条中出现较多的 30 个汉字。两者均不代表个人使用次数。模块不记录输入历史。
- 词库功能移植自 BetterHoneyboard。开启「启用词库调整」，从本机导入可信的标准搜狗 `.scel` 文件（最大 64 MB）。支持切换已有词库、移除导入副本和重新编译。缺失文件会标注，可通过编号启用本地词库。需要内置搜狗引擎的三星键盘版本。
- 卸载前关闭词库调整并打开三星键盘，确认同步完成，以恢复原有词库选择。请先备份重要词库。

## 直接语音识别

在「语音输入 → 语音输入方式」选择服务，填写设置，点「保存并使用」，再开启「替换三星语音输入」。在普通文本框长按带麦克风图标的空格键开始听写。点「完成」结束，点「取消」放弃。可设置最长 5–60 秒，以及是否先确认再插入。切换输入框后不会向新输入框提交结果。

| 服务 | 配置 |
| --- | --- |
| 手机语音识别 | 使用可用的设备端或已安装的识别引擎。是否联网取决于引擎。 |
| [千问短音频](https://help.aliyun.com/zh/model-studio/recording-file-recognition-qwen)、[千问实时](https://help.aliyun.com/zh/model-studio/qwen-asr-realtime-client-events) | 北京、新加坡分别使用对应地域的百炼 API Key。实时模式边录边发送，预览临时结果。 |
| [豆包极速版](https://docs.volcengine.com/docs/doubao-voice/recording-file-recognition-lite-http?lang=zh) | 使用火山引擎语音 API Key，语言示例为 zh-CN。 |
| [DeepSeek](https://api-docs.deepseek.com/zh-cn/guides/asr/) | 使用 DeepSeek API Key，语言自动识别。 |
| [小米 MiMo](https://mimo.mi.com/docs/zh-CN/api/audio/Speech-Recognition) | 使用 MiMo API Key，语言填 zh、en 或留空。 |
| [OpenAI 兼容转写](https://platform.openai.com/docs/api-reference/audio/createTranscription) | 填写可信的 HTTPS 完整转写地址和模型名。默认 whisper-1。 |

直接识别使用三星键盘的麦克风权限。短音频在内存中处理，完成或达到时限后发送给所选服务。实时模式取消后已发出的音频无法撤回。云端调用可能收费。密钥由 Android Keystore 加密，仅由 SamGlass 应用使用，未写入 LSPosed 共享设置。服务商密钥请通过手机界面配置。

## 语音切换

1. 将「语音输入方式」设为「切换输入法」，点当前输入法，在底部面板选择 Chatterfly 等已启用的输入法，或选择「每次询问」。
2. 打开「替换三星语音输入」。开关和目标即时保存，无需填写按钮 ID。
3. 在试写区唤起三星键盘，长按带麦克风图标的空格键。若长按空格用于移动光标，请先在三星键盘设置中把长按空格设为语音输入。
4. 切换后由目标键盘负责听写。点底部键盘图标可切回三星。关闭替换开关可恢复三星原有行为。

长按快捷方式适配三星键盘 5.9.31.3 和 5.9.30.88 的指定构建。其他版本可尝试工具栏的语音输入按钮。只有自动识别失效时才需要展开「高级设置」，填写唯一的完整资源 ID 或无障碍描述并保存。清空后恢复自动识别。不要填写工具栏共用按钮的资源 ID。

## 收起后自动切回三星

选择固定目标输入法，并在 LSPosed 中为 SamGlass 勾选三星键盘和该目标输入法。首次授权后重启对应输入法。「语音输入」页默认打开「自动切回三星键盘」和「无缝切换」。按系统返回时直接切回三星并保持键盘展开，不等待延迟。关闭「无缝切换」后，键盘会先收起，可设置 0–1500 毫秒切回延迟。

固定选择 Chatterfly 时，默认开启「每次收起 Chatterfly 都切回三星」。该模式直接从已启用的输入法中查找三星键盘，无需 Chatterfly 访问 SamGlass 的内容提供器。手动切到 Chatterfly 也会生效。关闭此选项后与其他固定目标相同，仅在目标键盘能读取三星语音入口的切换记录时自动返回。选择「每次询问」或关闭自动切回时不强制返回。

## 试用自动开始听写

此功能默认关闭，旧版保存的麦克风配置不会自动开启它。普通应用中的三星麦克风仍可用来切换输入法，但需要用户在目标键盘上自己点听写。

1. 先用普通文本框验证手动语音上屏及手动切回，确认目标键盘已启用。
2. 实验时固定选择一个目标键盘，在 LSPosed 为本模块额外选择该目标，并填写其唯一麦克风资源名或无障碍描述。
3. 在设置中明确开启「仅在本页试写区自动听写（实验）」，保存后只在 SamGlass 试写框测试。仅同一次有效焦点、配置的目标键盘可以在短时间内领取一次请求。不确定按钮、未知编辑器或受保护输入类型不会自动启动。
4. 验收失焦、暂停、保存设置、切换中断和手动切换。实验失败时，仍可直接使用目标键盘麦克风。关闭开关即可停用实验，无需清空手动设置。

切换输入法模式由目标输入法处理录音，SamGlass 不读取编辑区文字。自动触发与三星、微信、腾讯、豆包等真实设备兼容性仍需逐项验证。

## 故障定位

| 表现 | 检查 |
| --- | --- |
| 目标不在选择面板 | 在系统设置里启用目标输入法后返回。若系统本身也没有列出它，当前版本无法走输入法切换方案。 |
| 等待 LSPosed 连接 | 检查 API 102 支持、三星键盘作用域和模块启用状态，然后重开设置。 |
| 三星加载有日志，点麦克风没有对应 ID | 查看无障碍描述。若麦克风归属 System UI，或以自绘、触摸分发等方式处理而未经过三星进程内的标准 View 点击，本版需要针对该版本补充入口。 |
| 有 `Switch requested`，键盘没有切换 | 这条日志表示请求已发出。确认目标仍已启用、三星仍是当前输入法、当前文本框保持焦点。 |
| 切换成功但听写没上屏 | 在目标键盘内单独复测麦克风权限、听写流程及文本框兼容性。 |

## 构建

本地开发和 CI/CD 使用 JDK 21 运行 Gradle，应用的 Java 源码和字节码目标为 17。构建还需要 Android SDK Platform 37.0 和 Build Tools 37.0.0。命令如下：

```bash
export ANDROID_HOME=/path/to/android-sdk
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
  "platforms;android-37.0" "build-tools;37.0.0" "platform-tools"
./build.sh
```

`build.sh` 依次请求 APK、单元测试和 Android Lint。Gradle Wrapper 固定为 9.9.3。首次运行需要获取 Android Gradle Plugin、Material Components 和 Xposed 编译接口。Xposed API 仅用于编译，运行时由 LSPosed 提供。

APK 位于 `app/build/outputs/apk/debug/SamGlass-debug.apk`。覆盖安装需要相同的包名和签名。

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug
adb install -r app/build/outputs/apk/debug/SamGlass-debug.apk
git log --oneline
```

测试报告位于 `app/build/reports/tests/testDebugUnitTest/index.html` 与 `app/build/reports/lint-results-debug.html`。

## GitHub 调研

| 项目 | 与本需求的关系 |
| --- | --- |
| [HoneyBoard X](https://github.com/sampple-korea/honeyboard-x) | 同样在三星键盘进程中用 LSPosed 增加语音功能。其 README 标明目标三星键盘版本为 5.9.40.75，走 Gboard Rambler 语音服务并要求 Google API Key。它提供了三星工具栏版本适配的参考。 |
| [FUTO Voice Input](https://github.com/futo-org/voice-input) | 提供可由部分第三方键盘调用的 Android 语音输入，支持语音 IME 子类型与识别 Intent。适合参考 Android 的语音入口。 |

公开仓库检索中未找到已经验证能从三星键盘切换到 ChatFly 或豆包并自动听写的成品。

## 验证范围

单元测试使用替身验证词库合并与失败回退。原生模糊、Keys Cafe 动画、搜狗实际候选和语音切换需要在对应设备上验收。

## 安装包优化

正式版启用 R8 代码和资源缩减。DEX 压缩减小下载体积，安装时系统可能需要解压。依赖库界面资源保留默认值、中文和英文，不限制听写语言。不要将 Debug APK 的大小当作发布体积。

`./gradlew :app:assembleRelease` 构建正式包。CI 通过 `scripts/check_release.py` 在实际 DEX 中检查模块入口，避免 R8 移除由 LSPosed 加载的类和方法。

## 发布流程

普通推送和 PR 只运行检查；只有推送与 Gradle 版本一致的 `vX.Y` 或 `vX.Y.Z` 标签，且标签提交在本仓库 `main` 历史中，才允许创建 Release。公开仓库还需要管理员将 Actions 变量 `ALLOW_PUBLIC_RELEASE` 设为 `true`。发布前先在仓库的 Actions Secrets 配置 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`，并设置 Actions 变量 `RELEASE_CERT_SHA256` 为核实过的发布证书 SHA-256。缺密钥或验签失败时不发布。不要把任何密钥或密码写入 Git。

当前项目的 Git 历史中没有旧版签名密钥。若发布证书与手机上已安装版本不同，签名后也不能覆盖原安装；制作新签名或替换原安装之前先考虑设置保留。
