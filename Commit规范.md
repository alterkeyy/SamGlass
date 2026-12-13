# commit 规范

- Commit 粒度控制尽量小

- 单个feature对应一个commmit （尽量拆成小的feature）

- 单个bug对应一个commit 单个feature对应一个commmit （尽量拆成小的feature）

- 下面是commit提交信息格式要求

**消息格式**

```Shell
<类型>(<范围>): <描述小于50字符，以动词开头>
<空行>
<描述原因，解决方案，影响范围，每行小于72字符>
```

举个例子

```SQL
feat(monitor): add ability of preventing command execution, file modification.

aphine not supported, kube-system not suppported yet.
```

范围：可选, commit影响的范围，可以是影响的文件、模块、组件等

|类型<br>|描述 （feat,fix,perf进入版本发布内容） |
|---|---|
|feature |新增feature|
|fix |修复bug|
|perf |优化相关，如提升性能、用户体验等|
|build |修改ci配置文件或或是构建相关的脚本|
|docs |修改文档或者代码注释，如readme\.md|
|style |修改代码格式，不改变代码逻辑，如逗号、缩进、空格 等|
|revert |回滚之前的commit|
|CI:|自动构建控制字段|
|retention |保留已开发好的功能，但因其他原因不能合并主线的分|
|test <br>|添加缺失的测试, 测试用例，包括单元测试、集成测试, 不包括生产代码变动|
|refactor |代码重构,没有新增功能或修复bug|

**设置Git项目Commit消息模版 **

- 项目目录下新增\.git\-commit\-template\.txt文件

- git config commit\.template=\.git\-commit\-template\.txt

```Shell
# <类型>(<范围>): <描述小于50字符, 以动词开头>
# <空行>
# <描述原因,解决方案,影响范围,每行小于72字符>
#
# --- COMMIT END ---
# head
# - 类型: feat, fix, docs, style, refactor, perf, test, revert, CI
# - 范围: scope of this change, can be empty
# - 描述: start with verb (such as 'change'), 50-character line
#
# body: 72-character wrapped. This should answer:
# * Why was this change necessary?
# * How does it address the problem?
# * Are there any side effects?
#
# footer:
# - BREAKING CHANGE
# --------------------
```

**revert回滚命令会自动生成提交信息，git revert \\\[hash\\\]，以及git UI工具生成的回滚信息均是一致的。如：**

```Shell
Revert "feat(monitor): add ability of preventing command execution, file modification."
```

**如果配置后还是无效， 请查看项目下\.git/config文件是否包含如下内容， 如无则手动添加上**

```TOML
[commit]
    template = .git-commit-template.txt
```
