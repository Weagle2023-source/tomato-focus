# 番茄专注 TomatoFocus

一个完全离线、数据只保存在手机本地的安卓番茄钟。只保留两个底部栏目：**待办**和**统计**。点击任务右侧的开始按钮进入计时页，计时结束后按任务汇总到环形饼图。

界面与交互参考番茄 ToDo，本项目是独立的个人开源项目，与番茄 ToDo 官方无关。

当前版本：**v1.0.0**

## 功能

### 待办与计时

- 自定义任务名称，内置 8 种任务标记色。
- 每个任务可选倒计时或正计时。倒计时可设 1 至 1440 分钟；正计时按实际用时记录。
- 待办每行左侧显示任务信息，右侧点击「开始」进入计时页；进行中的任务可继续计时。
- 计时页支持暂停、继续、完成和放弃。同一时间只进行一场专注。
- 可勾选完成待办，也可取消完成；删除任务前会二次确认。
- 基于实际时间戳保存进度：暂停、退出应用、进程被系统回收、关机或第二天再打开，都能恢复已保存的进度，暂停期间不计时。
- 倒计时到点后自动记入统计。若到点时应用不在前台，下次回到应用会按原定结束时间补记。

### 统计数据

- 以任务为单位汇总实际专注时长，用环形饼图展示各任务占比和时长。
- 图表支持 **日、周、月、年、自定义日期范围** 五种统计范围。
- 按范围查看总专注时长、任务数量和各任务时长明细。

### 手动补录

- 给已有任务补录学习时间，也可输入一个独立的任务名称。
- 可填写日期、24 小时制开始时间和时长，补录后的记录会进入对应日期的统计。
- 正计时不足 1 秒或选择「放弃本次专注」不会计入统计。

## 下载与安装

1. 打开 [Releases](https://github.com/Weagle2023-source/tomato-focus/releases/latest)，下载最新的 `TomatoFocus-v1.0.0.apk`。
2. 需要 **Android 8.0 或更高版本**（API 26+）。
3. 在手机上允许当前文件管理器或浏览器「安装未知应用」，然后打开 APK 安装。首次安装不需要卸载旧应用。
4. 发布页提供 `SHA256SUMS.txt`，可校验下载的 APK。

安装包使用项目自己的发布密钥签名。后续版本需要用同一把密钥签名才能覆盖升级，请勿使用其他来源重新签名的同包名安装包，否则可能无法覆盖安装。

## 隐私与数据

- 不申请 `INTERNET` 或网络状态权限，没有账号、广告、统计 SDK 或远程服务。
- 不申请位置、通讯录、存储、相机、麦克风或通知权限。主清单只声明 AndroidX 组件使用的包内动态接收器权限，无需用户授权。
- 全部待办、计时记录和统计保存在应用私有目录的 SQLite 数据库与 SharedPreferences 中，不会上传。
- 当前版本没有数据导出或云同步；卸载应用或清除应用数据会永久删除记录，无法恢复。

## 技术栈

- Kotlin、Jetpack Compose、Material 3
- SQLiteOpenHelper、SharedPreferences
- 最低 `minSdk 26`，`compileSdk / targetSdk 36`
- 包名 `com.tomato.focus`
- JDK 17、Gradle 8.14.3、Android SDK Build Tools 36.0.0

## 构建

项目包含 Gradle Wrapper，在仓库根目录运行：

```powershell
# Windows
.\gradlew.bat test assembleRelease
```

```bash
# macOS / Linux
./gradlew test assembleRelease
```

只构建调试包可以运行 `.\gradlew.bat assembleDebug`。构建需要设置 `JAVA_HOME` 指向 JDK 17，并安装 Android SDK Platform 36 及 Build Tools 36.0.0，或者直接用 Android Studio 打开项目并同步 Gradle。

仓库不包含任何发布签名密钥。没有 `keystore.properties` 时，release 构建按 `app/build.gradle.kts` 的配置回退到本机调试签名，适合本地验证，不能作为项目正式升级包。正式维护者请将 `keystore.properties` 放在仓库根目录，并把密钥文件放在 `release/`；这两者均已加入 `.gitignore`，不要提交或上传。

## 目录结构

```text
app/src/main/java/com/tomato/focus/
├── FocusViewModel.kt         # 界面状态与用户操作
├── MainActivity.kt
├── data/
│   ├── FocusDatabase.kt      # SQLite 表结构与数据访问
│   └── FocusRepository.kt    # 持久化仓库
├── domain/
│   ├── Models.kt             # 任务、计时与统计模型
│   ├── Statistics.kt         # 日/周/月/年/自定义范围汇总
│   ├── TimeUtils.kt          # 本地日期时间处理
│   └── TimerLogic.kt         # 倒计时、正计时、暂停恢复计算
└── ui/
    ├── TomatoApp.kt          # 两栏底部导航与主题
    ├── components/DonutChart.kt
    ├── screens/StatsScreen.kt
    ├── screens/TimerScreen.kt
    └── screens/TodoScreen.kt
app/src/test/java/com/tomato/focus/domain/
├── StatisticsTest.kt         # 统计范围、补录与汇总测试
└── TimerLogicTest.kt         # 计时与恢复测试
```

## 测试与验证状态

- 15 个 JVM 单元测试，覆盖倒计时、正计时、暂停与继续、跨日恢复、自动到点、五种统计范围、补录校验与汇总。
- v1.0.0 发布构建通过上述测试、Lint、APK 签名校验与 zip 对齐校验。
- **尚未在真机或完整启动的模拟器上完成界面点击验收。** 计时与统计核心逻辑已有单元测试，但界面布局、系统交互和不同厂商系统上的后台行为仍需要在实际手机上确认。

## 已知范围与限制

- 这是按明确需求实现的第一版，仅包含待办、计时、统计与手动补录，不包含番茄 ToDo 的完整功能。
- 没有后台常驻通知栏倒计时；应用不在前台时依靠时间戳恢复与下次打开时补记，不保证到点立刻弹出提醒。
- 没有云同步、账号、导入导出、桌面小组件、白名单、自习室或社交功能。
- 应用界面语言为简体中文。

## 参与贡献

欢迎通过 Issue 反馈问题或提出建议，也可以通过 Pull Request 提交修复。参与贡献前请先确认改动不引入联网、跟踪或账号依赖。提交代码即表示你同意以本仓库的 MIT License 发布你的贡献。

## 许可证

本项目源码采用 [MIT License](LICENSE)。使用的 AndroidX、Jetpack Compose、Kotlin 等第三方组件遵循其各自许可证。
