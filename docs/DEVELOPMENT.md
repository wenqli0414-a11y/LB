# 开发与构建

## 环境

- Node.js 22 或以上及 npm。
- JDK 17，设置 `JAVA_HOME`。
- Android SDK Platform 36、Build Tools 35.0.0；设置 `ANDROID_HOME`，或在 `android/local.properties` 中设置自己的 `sdk.dir`。
- Gradle Wrapper 固定为 8.11.1，Android Gradle Plugin 固定为 8.10.1。

首次构建需要联网下载依赖和 Gradle。SDK 路径、密钥和本机缓存不应提交到仓库。

## 构建

在仓库根目录运行：

```sh
npm ci
npm run build:android
```

生成文件：`android/app/build/outputs/apk/release/app-release.apk`。

也可以分别运行：

```sh
npm run typecheck
npm run build:ui
```

然后进入 `android`：Windows 执行 `gradlew.bat assembleRelease`，macOS/Linux 执行 `sh gradlew assembleRelease`。

`android/app/src/main/assets` 中保留了预构建的前端资源。因此未改动 UI 时也可直接用 Android 构建工具打包；修改 `android/ui` 后必须先运行 `npm run build:ui`。

## 核心检查

```sh
npm run test:core
```

该任务编译真实的 Java 业务类，使用仅用于主机测试的 JSON 库执行 39 项规则检查。测试库不会进入 APK，不需模拟器，也不读取个人数据。

覆盖 RSS/Atom、日期解析、无日期条目、XML 外部实体、跟踪参数、重复资讯、未来日期、周界限、跨年、通知去重、统计、空周报和重复归档。

## 代码导航

| 路径（相对 `android`） | 作用 |
| --- | --- |
| `app/src/main/java/com/zhigeng/aiweekly/FeedEngine.java` | 日期、分类、网址标准化、去重 |
| `FeedParser.java`、`FeedFetcher.java`（同一 Java 包） | 读取 RSS/Atom，限制外部实体与本地网络地址 |
| `Collector.java`、`Repository.java`（同一 Java 包） | 周报整理、数据保存、备份与恢复 |
| `WeeklyScheduler.java`、`WeeklyJobService.java`（同一 Java 包） | 每日采集与每周汇总的持久化安卓任务 |
| `Notifications.java`（同一 Java 包） | 通知权限状态与本机通知 |
| `MainActivity.java`（同一 Java 包） | APK 内置界面和原生接口，外部链接交给浏览器 |
| `ui/lib/curriculum.ts` | 系统课程、知识卡、自测和作品集模板 |
| `app/src/main/assets/sources.json` | 固定新闻源配置 |

运行时网络请求只用于配置的新闻订阅；模型服务、ChatGPT 登录和旧版网站不是构建或运行依赖。

## 签名与分发

当前 release 使用 Android 开发签名，适合个人测试。仓库不保存分发 APK 的签名私钥。其他电脑会生成自己的开发密钥，因此自己构建的 APK 签名可能不同，不能保证覆盖已分发版本。

正式分发前应单独管理发行签名并完成真机检查。`downloads` 保存的是已构建、已校验的 2.0 安装包；自行构建后不要把其校验值当成已分发文件的校验值。

## 已有验证与限制

2026-11-29 已完成 Android release 构建、签名校验、39 项核心规则检查、六个真实 RSS 源的解析，以及移动与桌面尺寸的前端交互验证。

界面验证使用浏览器中模拟的安卓桥接接口，不能替代真实 Android 安装、通知、后台调度和原生文件选择器验证。应用不保证固定时间点送达通知。

## 第三方材料

已保留运行库 React、React DOM、Scheduler、Lucide 的许可文本，见仓库根目录 `licenses`。Gradle Wrapper 脚本保留原有许可声明。外部课程和新闻链接不意味着将其全文或视频包含在本项目中。
