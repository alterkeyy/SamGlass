# SamGlass · 星璃

Android / LSPosed API 102 · v1.0.7。支持三星键盘玻璃主题、搜狗细胞词库、切换输入法和直接语音识别。默认沿用切换输入法模式，云端语音识别需要手动配置。

首页显示应用与键盘版本、框架授权及键盘进程应答状态。「打开键盘预览」在首页原地试写。「运行环境」可进入三星键盘应用信息；「词库 → 管理 → 三星键盘词库」打开三星自带的 CellDictTabActivity，需要模块已连接。

## 键盘美化与词库

从 [GitHub Release](https://github.com/alterkeyy/SamGlass/releases/latest) 下载正式签名 APK。安装后在 LSPosed 中启用 `io.github.alterkeyy.samglass`，确认三星键盘和系统框架两个作用域，重启设备。

**从 v1.0.6 及更早版本迁移**：旧包 `io.github.batterSamKeyboard` 与新包是两个独立应用，无法覆盖升级。先保留词库原文件并记录设置。若启用了词库调整，请在旧版关闭并打开一次三星键盘，待同步完成。然后在 LSPosed 中停用旧模块，再启用新模块。重启后重新配置、导入词库并按需填写服务密钥。确认正常后再决定是否卸载旧版。避免与 VoiceBridge、BetterHoneyboard 同时处理同一作用域。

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

模块使用静态作用域，仅包含三星键盘（`com.samsung.android.honeyboard`）与系统框架（`system`）。升级后打开一次 SamGlass，同步设置，在 LSPosed 中确认这两个作用域，取消原先的目标键盘授权并重启手机。无需再勾选 Chatterfly 等目标输入法。

开启「替换三星语音输入」，选择「切换输入法」和固定目标，在「语音输入」页打开「系统框架自动切回三星」。此开关默认关闭，升级后也需要手动开启。目标键盘收起后，系统服务会在设定的 0–1500 毫秒延迟后切回三星。延迟内重新打开会提前触发回切。按返回键会正常收起键盘，不再拦截目标进程的返回事件。

「每次收起目标输入法都切回三星」默认开启，手动打开当前选定的输入法也会生效。更换目标后，此设置跟随新目标，其他输入法不受影响。关闭此项时，仅跟踪三星键盘向目标发起的切换。「每次询问」、其他用户和非默认显示器不参与自动回切。目标键盘内请手动启动听写。模块不再注入目标输入法，原试写区自动点击麦克风的实验功能已停用。

系统回切适配 SM-S9370 的 Android 16 One UI 输入法服务。系统接口不匹配时保留手动切换。重启后可在 SamGlass 日志中检查 `System IME return hooks installed`，再用试写区验证收起后重新打开的键盘。

## 故障定位

| 表现 | 检查 |
| --- | --- |
| 目标不在选择面板 | 在系统设置里启用目标输入法后返回。若系统本身也没有列出它，当前版本无法走输入法切换方案。 |
| 等待 LSPosed 连接 | 检查 API 102 支持、三星键盘作用域和模块启用状态，然后重开设置。 |
| 三星加载有日志，点麦克风没有对应 ID | 查看无障碍描述。若麦克风归属 System UI，或以自绘、触摸分发等方式处理而未经过三星进程内的标准 View 点击，本版需要针对该版本补充入口。 |
| 有 `Switch requested`，键盘没有切换 | 这条日志表示请求已发出。确认目标仍已启用、三星仍是当前输入法、当前文本框保持焦点。 |
| 切换成功但听写没上屏 | 在目标键盘内单独复测麦克风权限、听写流程及文本框兼容性。 |

## One UI 8.5 风格界面

SamGlass 默认使用 [tribalfs/oneui-design](https://github.com/tribalfs/oneui-design) 0.9.20+oneui8 及配套 SESL 8 组件。设置页使用可折叠标题、底部标签、分组列表、开关、圆角选项和滑块。键盘进程内的听写浮层使用宿主控件，避免加载设置应用的资源。

底栏采用 One UI 8.5 风格的悬浮布局。向下浏览时底栏收紧，向上滚动或抵达列表底部时恢复，输入时自动隐藏。手机和平板均居中显示首页、美化、词库和语音四个标签。刷新连接按钮位于首页右上角，键盘预览、词库导入和语音试写保留在各自页面内。

Android 12 及以上使用硬件加速时，底栏模糊应用内的背景。其他环境使用接近不透明的底色。该效果与三星键盘的模糊设置相互独立。

## 构建

One UI 和 SESL 依赖来自 GitHub Packages。需要有 `read:packages` 权限的 GitHub 登录，可使用环境变量 `GH_USERNAME` 和 `GH_ACCESS_TOKEN`，或在用户级 `~/.gradle/gradle.properties` 中设置 `ghUsername` 与 `ghAccessToken`。不要将凭证写入仓库。使用 GitHub CLI 时可在当前终端执行以下命令。

```bash
export GH_USERNAME="$(gh api user --jq .login)"
export GH_ACCESS_TOKEN="$(gh auth token)"
```

本地开发和 CI/CD 使用 JDK 21 运行 Gradle，应用的 Java 源码和字节码目标为 17。构建还需要 Android SDK Platform 37.1 和 Build Tools 37.0.0。命令如下：

```bash
export ANDROID_HOME=/path/to/android-sdk
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" \
  "platforms;android-37.1" "build-tools;37.0.0" "platform-tools"
./build.sh
```

`build.sh` 依次请求 APK、单元测试和 Android Lint。Gradle Wrapper 固定为 9.9.3。首次运行需要获取 Android Gradle Plugin、One UI、SESL 和 Xposed 编译接口。Xposed API 仅用于编译，运行时由 LSPosed 提供。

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
