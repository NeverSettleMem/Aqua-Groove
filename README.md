<div align="center">

<img src="docs/assets/icon.svg" alt="Aqua Groove" width="88">

# Aqua Groove

*诞生于沼津海风与旋律交织的午后*<br>
一款纯粹、安静、轻盈的 Material You 风味开源安卓音乐播放器

[![Release](https://img.shields.io/github/v/release/NeverSettleMem/Aqua-Groove?style=flat-square&label=release)](https://github.com/NeverSettleMem/Aqua-Groove/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/NeverSettleMem/Aqua-Groove/releases/latest)
[![License](https://img.shields.io/github/license/NeverSettleMem/Aqua-Groove?style=flat-square)](LICENSE)

[功能](#功能) · [下载](#下载) · [编译指南](#环境要求与编译指南) · [目录结构](#目录结构) · [架构文档](docs/ARCHITECTURE.md) · [更新日志](CHANGELOG.md)

</div>

<p align="center">
  <img src="docs/assets/preview.png" alt="Aqua Groove 界面预览" width="92%">
</p>

## 功能

- **本地 / 在线模式**：分为本地模式与在线模式（一种简洁的三方冈某☁客户端），两种模式相互独立，互不干扰。
- **沉浸式播放体验**：封面主色动态渐变背景、封面左右滑动切歌、GPU 加速滚动歌词，支持播放倍速、定时停止播放、播放队列管理与分享等实用功能。
- **Material You 设计**：内置多套自然主题色板，同时支持动态取色功能，深浅主题自适应。
- **页面美学**：全局自定义壁纸、清晰易读分栏、悬浮底栏设计与独具特色的居中圆形封面播控球设计。
- **原生 Media3 与上岛**：基于标准 `MediaLibraryService` 与原生 `MediaStyle` 通知，兼容蓝牙与线控切歌，原生适配 Android 媒体控件及部分国产厂商类灵动岛功能。
- **轻量低开销**：零反射懒加载依赖注入、与 Coil 共享 OkHttp 连接池、后台线程检索排序、按视图尺寸降采样解码与息屏零轮询，兼顾低端机流畅度与低内存占用。
- **开源无广告**：以 MIT 协议发布，纯净无广告、无数据追踪。

## 下载

前往 [GitHub Releases](https://github.com/NeverSettleMem/Aqua-Groove/releases/latest) 下载最新正式版 APK 安装即可。

| 项目 | 说明 |
| --- | --- |
| 系统要求 | Android 8.0（API 26）及以上，目标适配 Android 16（API 36） |
| 适配设备 | 手机与平板通用，自动适配竖屏与横屏 |
| 应用包名 | `com.aqua.groove` |

> 本地模式需要音频文件读取权限；Android 13 及以上设备建议授予通知权限，以便锁屏与系统类灵动岛正常显示播放状态。

## 环境要求与编译指南

### 1. 环境准备

- **JDK**：JDK 17（如 Eclipse Temurin 17）
- **Android SDK**：Android SDK Platform **36**（`compileSdk = 36`、`targetSdk = 36`、`minSdk = 26`）
- **Android Studio（推荐）**：支持 Android Gradle Plugin `8.10.0` 与 Gradle `8.13` 的版本（Android Studio Meerkat 2024.3.1+ 或更高版本）
- **网络**：首次同步需要访问 `dl.google.com`、`repo1.maven.org` 与 `services.gradle.org` 下载依赖与 Gradle Wrapper

### 2. 克隆与本地配置

```bash
git clone https://github.com/NeverSettleMem/Aqua-Groove.git
cd Aqua-Groove
```

配置 Android SDK 路径（二选一）：
- **方式 A（推荐）**：直接用 Android Studio 打开项目，IDE 会自动生成被 `.gitignore` 忽略的 `local.properties`。
- **方式 B（纯命令行）**：设置系统环境变量 `ANDROID_HOME`（或 `ANDROID_SDK_ROOT`），或者复制示例文件并填写本机 SDK 路径：
  ```bash
  cp local.properties.example local.properties
  ```

### 3. 编译 Debug APK 与运行测试

- **macOS / Linux**：
  ```bash
  ./gradlew assembleDebug
  ./gradlew testDebugUnitTest
  ```
- **Windows (PowerShell)**：
  ```powershell
  .\gradlew.bat assembleDebug
  .\gradlew.bat testDebugUnitTest
  ```

编译产物位于 `app/build/outputs/apk/debug/app-debug.apk`。

> **关于联调测试**：默认单元测试完全离线运行，确保新机与 CI 环境稳定通过。如需运行真实网易云公开接口联调测试，可显式设置环境变量 `RUN_LIVE_NETEASE_TESTS=true` 后再执行 `testDebugUnitTest`。

### 4. 构建签名 Release APK（可选）

项目未在仓库中存放任何签名密钥。如需在本地构建已签名的 Release 安装包，请按以下任一方式提供签名配置（真实文件与密码均已被 `.gitignore` 忽略，**切勿提交至 Git**）：

1. 复制 `keystore.properties.example` 为 `keystore.properties` 并填写自己的 `.jks` 路径与口令；或设置环境变量 `AQUA_KEYSTORE_FILE`、`AQUA_KEYSTORE_PASSWORD`、`AQUA_KEY_ALIAS`、`AQUA_KEY_PASSWORD`。
2. 执行构建：
   ```bash
   ./gradlew assembleRelease
   ```
   （未提供签名配置时，Gradle 会优雅跳过签名并产出未签名 Release 包，不会阻塞普通贡献者编译。）

### 5. 本地提交安全防线（Gitleaks Hooks）

仓库内置了 `.gitleaks.toml` 与 `.githooks/`（`pre-commit` / `pre-push` 敏感凭据拦截钩子）。建议开发者克隆后安装 [Gitleaks](https://github.com/gitleaks/gitleaks) 并启用钩子：

```bash
# 启用项目自带的 Git Hooks
git config core.hooksPath .githooks
```

## 目录结构

完整模块职责、架构图与性能优化说明请参见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)，版本历史请参见 [CHANGELOG.md](CHANGELOG.md)。

```text
app/src/main/java/com/aqua/groove/
├── AquaGrooveApp.kt                # Application 与 Coil 初始化
├── MainActivity.kt                 # 主入口 Activity
├── core/
│   ├── di/AppContainer.kt          # 懒加载依赖注入容器
│   ├── network/SharedHttpClient.kt # 共享 OkHttpClient
│   └── util/                       # 彩蛋、每日乐语、分享与壁纸工具
├── domain/model/                   # 领域模型与枚举
├── data/
│   ├── local/                      # 本地曲库（Room + MediaStore）
│   ├── remote/                     # 在线曲库（加密、接口与缓存）
│   └── preferences/                # DataStore 配置与 Cookie 加密
├── playback/                       # Media3 播放服务、通知与歌词解析
└── ui/
    ├── adaptive/                   # 屏幕形态自适应
    ├── theme/                      # 主题色板与动态取色
    ├── navigation/                 # 根导航外壳与壁纸层
    ├── components/                 # 公共组件与悬浮底栏
    ├── home/                       # 主页
    ├── library/                    # 搜索与曲库
    ├── playlists/                  # 歌单列表与详情
    ├── player/                     # 播放页与歌词面板
    └── settings/                   # 设置、主题、登录与关于页
```

## 开源协议

- **Aqua Groove** 原创源代码遵循 **MIT License** 开源发布，完整协议文本见 [LICENSE](LICENSE)。
- 主要第三方运行时依赖组件（Jetpack Compose、AndroidX Media3、Room、DataStore、Coil、OkHttp、Kotlin Coroutines、ZXing、Accompanist、Okio、Guava）均遵循 **Apache License 2.0**；
  - OkHttp 内嵌的 Mozilla Public Suffix List 数据文件遵循 **MPL-2.0**（已在打包产物中保留原始 `NOTICE`）；
  - Guava 传递依赖的 `checker-qual` 遵循 **MIT License**；
  - 仅用于本地单元测试（不打入最终 APK）的依赖包含 JUnit 4（**EPL-1.0**）、Hamcrest（**BSD-3-Clause**）与 `org.json`（**Public Domain**）。

## 版权归属与免责声明

- **第三方接口与音乐版权**：本项目为非官方开源客户端，仅供个人学习与技术交流使用，与网易云音乐官方无任何关联。项目不提供任何音频破解、去加密或绕过会员权限的能力，在线模式需由用户自行登录本人合法账号使用；所有音乐音频、专辑封面与歌词内容的版权均归原权利方及对应平台所有，请勿用于商业或侵权用途。
- **二次元致敬彩蛋版权归属**：应用内海浪彩蛋（`AquaEasterEgg.kt`）与每日乐语（`AquaQuotes.kt`）中包含对动画作品《Love Live! Sunshine!!》（Aqours）的致敬元素、角色名称与台词引用。上述衍生致敬内容及相关角色/作品知识产权归原版权方（© Project Love Live! Sunshine!! / Sunrise / Lantis 等）所有，**不属于**本项目 MIT 协议的开源商业授权范围。
