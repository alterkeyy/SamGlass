# Repository Guidelines

## 项目结构

SamGlass 是三星键盘的 LSPosed API 102 模块，提供玻璃主题、细胞词库调整和语音切换。项目只有一个 Gradle 模块 `:app`。

- `app/src/main/java/io/github/batterSamKeyboard/` 存放 Java 源码。`VoiceHook` 处理键盘钩子，`SettingsActivity` 提供设置界面，`DictationSession` 管理听写会话。
- `app/src/main/res/` 存放主题、图标和备份规则。`app/src/main/resources/META-INF/xposed/` 下的 `java_init.list` 和 `scope.list` 分别声明模块入口和建议作用域。
- `app/src/test/java/io/github/batterSamKeyboard/` 存放本地单元测试。

## 构建与运行

本地开发和 CI/CD 统一使用 JDK 21 运行 Gradle，应用源码和字节码目标保持 Java 17。运行 `./gradlew --version` 确认启动器和守护进程均使用 JDK 21。准备 Android SDK Platform 37.0 和 Build Tools 37.0.0。在仓库根目录使用 Gradle Wrapper 执行以下命令。

| 命令 | 用途 |
| --- | --- |
| `./gradlew :app:assembleDebug` | 构建调试版 APK |
| `./gradlew :app:installDebug` | 将调试版安装到已连接的 Android 设备 |
| `./gradlew :app:testDebugUnitTest` | 运行调试版单元测试 |
| `./gradlew :app:lintDebug` | 运行 Android Lint，发现错误时构建失败 |

安装后，在 LSPosed 中启用模块，勾选三星键盘（`com.samsung.android.honeyboard`），再重启键盘进程。按 `README.md` 选择目标输入法并开启语音替换。

## 编码规范

遵循现有 Java 17 代码风格。使用四个空格缩进，左花括号与声明同行。类名用 `UpperCamelCase`，方法和字段用 `lowerCamelCase`，常量用 `UPPER_SNAKE_CASE`。Android 资源文件名使用小写字母和下划线。

## 测试与真机验证

使用 JUnit 4 测试逻辑，使用 Robolectric 验证 Android 界面和生命周期。测试类按 `被测类名Test` 命名，方法名描述预期行为，例如 `darkConfigurationInflatesMaterialControls`。项目未设置覆盖率门槛，修复缺陷时请补充回归测试。

修改键盘钩子后，在真机上验证目标切换，并关闭替换开关，确认三星原有语音功能恢复。修改自动听写时，验证只有用户明确开启的应用内试写会话能触发自动听写，普通输入框和密码框均不能触发。

## 提交与合并请求

遵循 `Commit规范.md` 和 `.git-commit-template.txt`。每个提交只处理一项功能或缺陷，标题使用 `类型(范围): 动词开头的描述`，描述少于 50 字符，正文每行少于 72 字符。提交前运行单元测试、Lint 和调试版构建，与 CI 保持一致。

合并请求请说明改动原因、用户可见影响和验证结果。如有关联议题请附链接，界面变更请附截图。涉及键盘行为时，注明设备、输入法版本和已验证的场景。未做真机验证时请明确标注。
