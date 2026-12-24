# Aqua Groove

诞生于沼津海风与旋律交织的午后——一款纯粹、安静、轻盈的 Material Design 3 开源安卓音乐播放器（当前版本：`v1.2.0`）。

## 项目亮点

- **双模式严格独立**：本地音乐（MediaStore 扫描、DokiMeki 红心收藏、在线封面歌词匹配）与在线模式（二维码 / Cookie 登录、全量歌单同步、四档音质播放、云端增删改歌单）在数据层与设置层完全独立。
- **极简原创界面**：首页集成 VIP 分级头像环（SVIP 金色 / VIP 红色 / 普通灰色）、透明日期与每日乐语区及下拉刷新；底部统一无阴影悬浮栏居中嵌合 84dp 当前封面圆形播控球（带连贯弹出动效，横屏按屏宽自适应缩窄），并将资料库与搜索合并为「搜索」（支持歌曲 / 歌单 / 歌手检索）。
- **丝滑沉浸播放页**：GPU 加速无抖动双语滚动歌词、三态合一播控顺序键（单曲循环 / 列表循环 / 随机播放）、四档音质专属图标（SD / HQ / SQ / HR）及系统分享（在线分享链接 / 本地分享音频文件）。
- **原生 Media3 与三厂岛适配**：标准 `MediaLibraryService` + `MediaStyle` 通知，兼容 Android 原生媒体控件、小米超级岛、OPPO 流体云与 vivo 原子岛。
- **低开销高性能**：懒加载无反射 DI、共享 OkHttp 连接池、Room v2 B-Tree 索引、后台检索排序流水线、零子组合列表图片降采样、Compose 重组与 WindowInsets IPC 隔离、息屏零后台轮询。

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
├── AquaGrooveApp.kt                # Application 入口与共享 OkHttp 的低内存 Coil 配置
├── MainActivity.kt                 # Edge-to-Edge 极简 Activity 与自适应根入口
├── core/
│   ├── di/AppContainer.kt          # 懒加载手动依赖注入容器（零反射冷启动）
│   ├── network/SharedHttpClient.kt # 全局复用 OkHttpClient（共享连接池与 HTTP 缓存）
│   └── util/                       # 海浪彩蛋音效、每日乐语、系统分享、格式化与壁纸存储
├── domain/model/                   # @Immutable 不可变领域模型、音质与三态播放顺序枚举
├── data/
│   ├── local/                      # 【本地独立数据层】Room v2 索引库 + MediaStoreScanner + DokiMeki
│   ├── remote/                     # 【在线独立数据层】weapi/eapi 加密 + 宽容 JSON + 歌手检索与并发缓存
│   └── preferences/                # DataStore 配置持久化与 Android Keystore Cookie 加密存储
├── playback/                       # Media3 后台播放服务、按需轮询控制器、原生通知与双语歌词引擎
└── ui/
    ├── adaptive/                   # 四形态设备自适应规格
    ├── theme/                      # Material 3 10 色主题色板、状态栏对比度同步与封面取色 LRU 缓存
    ├── navigation/                 # 根导航外壳（流隔离 + 中心弹窗缩放动效）与全局壁纸背景层
    ├── components/                 # 双波浪应用图标、四档音质专属图标、媒体卡片、居中封面悬浮底栏与弹窗
    ├── home/                       # 极简主页（VIP 分级头像环、透明日期乐语区与下拉刷新）
    ├── library/                    # 合并后的「搜索」页（本地后台检索+四分栏 / 在线歌曲·歌单·歌手检索）
    ├── playlists/                  # 歌单中心与歌单详情页（支持下拉刷新与实时检索）
    ├── player/                     # 沉浸播放页（兄弟层防穿透隔离、GPU 丝滑歌词、三态顺序键与分享）
    └── settings/                   # 双模式隔离设置页、10 色主题弹窗、登录与规范开源关于页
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
