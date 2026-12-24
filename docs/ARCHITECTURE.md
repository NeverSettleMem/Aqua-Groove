# Aqua Groove 架构设计与性能优化文档

> 本文档完整梳理 **Aqua Groove (v1.2.0)** 的分层目录结构、模块职责、核心交互设计与系统级性能优化实践，适合开源协作与技术报告参考。

---

## 1. 总体架构分层（Clean Layered Architecture）

项目采用 **单一模块 + 严格分层解耦（Presentation / Playback / Domain / Data / Core）** 架构，零重型反射 DI 框架依赖，兼顾开源可维护性与低端设备流畅度。

```mermaid
flowchart TD
    UI["UI Presentation Layer (Jetpack Compose + Material 3)"]
    Playback["Playback Engine Layer (Media3 ExoPlayer + MediaLibraryService)"]
    Domain["Domain Layer (Immutable Models & Enums)"]
    DataLocal["Data / Local (Room v2 + MediaStoreScanner)"]
    DataRemote["Data / Remote (Netease weapi/eapi + LRU Cache)"]
    DataPrefs["Data / Preferences (Jetpack DataStore)"]
    Core["Core Layer (Lazy DI AppContainer + SharedHttpClient + Utils)"]

    UI --> Playback
    UI --> DataLocal
    UI --> DataRemote
    UI --> DataPrefs
    Playback --> DataLocal
    Playback --> DataRemote
    Playback --> DataPrefs
    DataLocal --> Domain
    DataRemote --> Domain
    DataPrefs --> Domain
    Core --> DataLocal
    Core --> DataRemote
    Core --> Playback
```

---

## 2. 项目目录清单

```text
Aqua Groove/
├── README.md                                     # 项目总览与快速导航
├── CHANGELOG.md                                  # 版本迭代记录
├── docs/
│   └── ARCHITECTURE.md                           # 架构设计与性能优化技术说明（本文档）
├── gradle/libs.versions.toml                     # 统一版本目录（Compose / Media3 / Room / Coil）
└── app/src/
    ├── main/java/com/aqua/groove/
    │   ├── AquaGrooveApp.kt                      # Application 入口，共享 OkHttpClient 与 Coil 缓存配置
    │   ├── MainActivity.kt                       # Edge-to-Edge 极简 Activity 与自适应根入口
    │   ├── core/
    │   │   ├── di/AppContainer.kt                # 懒加载手动依赖注入容器（零反射冷启动）
    │   │   ├── network/SharedHttpClient.kt       # 全局复用 OkHttpClient（共享连接池与 8MB HTTP 缓存）
    │   │   └── util/
    │   │       ├── AquaEasterEgg.kt              # 主题色海浪彩蛋与非阻塞 PCM 合声音效
    │   │       ├── AquaQuotes.kt                 # 首页日期/星期格式化与每日海风乐语
    │   │       ├── FormatUtils.kt                # 时长格式化与歌曲检索词清洗
    │   │       ├── ShareUtils.kt                 # 系统分享工具（在线分享链接 / 本地分享音频文件）
    │   │       └── WallpaperStorage.kt           # 全局壁纸 RGB_565 降采样持久化存储
    │   ├── domain/model/
    │   │   ├── AppMode.kt                        # 双模式、四档音质、三态播放顺序与 10 色主题枚举
    │   │   └── Models.kt                         # @Immutable 领域模型（Track / Playlist / NeteaseArtist 等）
    │   ├── data/
    │   │   ├── local/                            # 【本地模式独立数据层】
    │   │   │   ├── AppDatabase.kt                # Room v2 数据库 + 无损 MIGRATION_1_2 索引迁移
    │   │   │   ├── LocalEntities.kt              # 含 6 处热点 B-Tree 索引的本地实体表
    │   │   │   ├── LocalMusicDao.kt              # 本地曲目、DokiMeki 收藏与歌单 CRUD DAO
    │   │   │   ├── LocalMusicRepository.kt       # 后台映射、去重流与分块清理仓库
    │   │   │   └── MediaStoreScanner.kt          # 零全量加载 MediaStore 音频扫描与录音过滤
    │   │   ├── remote/                           # 【在线模式独立数据层】
    │   │   │   ├── LenientJson.kt                # 宽容 JSON 解析器与 HTTPS 规范化
    │   │   │   ├── NeteaseCrypto.kt              # 纯 Kotlin weapi (AES-CBC + RSA-1024) 与 eapi (AES-ECB)
    │   │   │   ├── NeteaseApiService.kt          # 登录、VIP/SVIP 识别、歌曲/歌单/歌手检索、歌单同步与歌词
    │   │   │   ├── OnlineMusicRepository.kt      # 并发首页刷新、歌词与歌单曲目双 LRU 缓存、红心状态同步
    │   │   │   └── QrCodeGenerator.kt            # ZXing 本地二维码位图生成
    │   │   └── preferences/
    │   │       ├── AppPreferences.kt             # DataStore 配置持久化（distinctUntilChanged 去重）
    │   │       └── SecureCookieCipher.kt         # Android Keystore AES-256-GCM Cookie 静态加密
    │   ├── playback/
    │   │   ├── PlaybackService.kt                # Media3 MediaLibraryService + AquaTransportPlayer
    │   │   ├── PlaybackController.kt             # 按需订阅控制器（250ms 活跃歌词追踪 + 息屏零轮询）
    │   │   ├── PlaybackServiceBridge.kt          # 系统通知/耳机/三厂灵动岛切歌事件桥接
    │   │   ├── AquaMediaNotificationProvider.kt  # Android 原生 MediaStyle 规范通知提供器
    │   │   ├── CoilBitmapLoader.kt               # Media3 封面异步加载器（含双波浪应用图标兜底图）
    │   │   └── LyricParser.kt                    # 双语 LRC 解析与 O(log n) 二分定位
    │   └── ui/
    │       ├── adaptive/AdaptiveLayout.kt        # 四形态布局规格与自适应网格列数
    │       ├── theme/
    │       │   ├── Theme.kt                      # Material 3 缓存色板与 LaunchedEffect 状态栏同步
    │       │   └── DynamicArtworkTheme.kt        # 封面 96×96 取色与 24 项 LRU 缓存
    │       ├── navigation/
    │       │   ├── AquaAppShell.kt               # 根导航外壳（流隔离 + 居中封面球缩放弹出动画）
    │       │   └── AppWallpaperLayer.kt          # 全局壁纸异步校验与 RGB_565 降采样背景层
    │       ├── components/
    │       │   ├── AquaBranding.kt               # 双波浪徽标、双波浪应用图标与单阶段平滑彩蛋横幅
    │       │   ├── AudioQualityIcon.kt           # 四档音质专属图标（SD / HQ / SQ / HR）
    │       │   ├── MediaCards.kt                 # 零子组合 AsyncImage 封面组件与列表/卡片组件
    │       │   ├── NavigationChrome.kt           # 响应式缩窄悬浮底栏 + 84dp 居中封面圆形播控球
    │       │   ├── QueueBottomSheet.kt           # 播放队列底部抽屉
    │       │   └── TrackActionDialogs.kt         # 歌曲菜单底栏与本地/云端同步歌单选择弹窗
    │       ├── home/
    │       │   ├── HomeScreen.kt                 # 下拉刷新主页、VIP 分级头像环与精简账号菜单
    │       │   └── HomeSections.kt               # 透明日期/每日乐语区、快速重温网格、横滑条与常听榜单
    │       ├── library/
    │       │   ├── LibraryScreen.kt              # 合并后的「搜索」双模式路由与胶囊分段栏
    │       │   ├── LocalLibraryView.kt           # 后台检索排序的本地常驻搜索 + 四分栏曲库
    │       │   └── OnlineLibraryView.kt          # 歌曲 / 歌单 / 歌手三栏检索与歌手热歌页
    │       ├── playlists/
    │       │   ├── PlaylistsScreen.kt            # 下拉刷新歌单中心（DokiMeki Hero + 网格 + 增删）
    │       │   ├── PlaylistDetailScreen.kt       # 下拉刷新歌单详情页与后台实时曲目检索
    │       │   └── PlaylistDialogs.kt            # 本地/云端新建歌单与删除确认弹窗
    │       ├── player/
    │       │   ├── NowPlayingScreen.kt           # 兄弟层防穿透播放页（精简更多菜单 + 竖屏/横屏双列）
    │       │   ├── PlayerControls.kt             # 滑动切歌封面、零延迟进度条、三态顺序键、队列、音质图标与分享
    │       │   ├── LyricsPanel.kt                # GPU 无抖动丝滑歌词面板（修复横屏拖拽竞争）
    │       │   ├── PlayerDialogs.kt              # 定时停止、倍速与带图标音质弹窗
    │       │   └── NeteaseMatchDialog.kt         # 本地歌曲封面与歌词在线匹配弹窗
    │       └── settings/
    │           ├── SettingsScreen.kt             # 双模式隔离设置页（四档动态音质图标）
    │           ├── ThemeDialog.kt                # 10 色 Aqua 主题色板与深浅模式弹窗
    │           ├── NeteaseLoginDialog.kt         # 二维码扫码 & Cookie 登录弹窗
    │           └── AboutDialog.kt                # 双波浪应用图标、主题色标语与 MIT / Apache-2.0 协议展示
    └── test/java/com/aqua/groove/                # JVM 单元测试（加密、宽容 JSON、歌词、歌手检索与布局）
```

---

## 3. 系统级性能优化清单

| 优化维度 | 具体措施 | 对应实现文件 | 收益与效果 |
| :--- | :--- | :--- | :--- |
| **冷启动与内存复用** | 零反射手动 DI 懒加载 + `NeteaseApiService` 与 Coil 共享同一 `OkHttpClient` 连接池 | [AppContainer.kt](../app/src/main/java/com/aqua/groove/core/di/AppContainer.kt)、[SharedHttpClient.kt](../app/src/main/java/com/aqua/groove/core/network/SharedHttpClient.kt) | 减少冷启动主线程开销与重复线程池，降低内存 3–5 MB |
| **消除系统栏 IPC 卡顿与触控丢失** | `SyncSystemBarIcons` 由 `SideEffect` 升级为 `LaunchedEffect`；`NowPlayingScreen` 防穿透层独立为背景兄弟节点；主题 `ColorScheme` 增加 `remember` 缓存 | [Theme.kt](../app/src/main/java/com/aqua/groove/ui/theme/Theme.kt)、[NowPlayingScreen.kt](../app/src/main/java/com/aqua/groove/ui/player/NowPlayingScreen.kt) | 消除 OEM 机型反复触发 WindowManager 重排导致的卡顿与触控失效，彻底解决横屏歌词拖不动 |
| **GPU 无抖动丝滑歌词** | 歌词激活态保持恒定行高并改用 `graphicsLayer` 缩放/透明度动画 + 像素精确 `animateScrollBy` 420ms 缓动居中 + 2.6s 手动拖拽冷却 | [LyricsPanel.kt](../app/src/main/java/com/aqua/groove/ui/player/LyricsPanel.kt)、[PlaybackController.kt](../app/src/main/java/com/aqua/groove/playback/PlaybackController.kt) | 切行零重排抖动，滚动丝滑跟手 |
| **列表滚动与后台检索** | 零子组合 `AsyncImage` + 缩略图关闭 `crossfade`；本地搜索/排序/分组与歌单检索全量下沉至 `Dispatchers.Default` 后台协程 | [MediaCards.kt](../app/src/main/java/com/aqua/groove/ui/components/MediaCards.kt)、[LocalLibraryView.kt](../app/src/main/java/com/aqua/groove/ui/library/LocalLibraryView.kt) | 千首大曲库输入检索零掉帧 |
| **数据库索引与并发缓存** | Room v2 无损索引迁移 `MIGRATION_1_2` + 500 条分块清理；在线首页 5 路并发拉取 + 歌词/歌单双 LRU 缓存 | [AppDatabase.kt](../app/src/main/java/com/aqua/groove/data/local/AppDatabase.kt)、[OnlineMusicRepository.kt](../app/src/main/java/com/aqua/groove/data/remote/OnlineMusicRepository.kt) | 大曲库查询提速，二次打开千首歌单 0ms 瞬开 |
| **重组范围隔离与息屏零轮询** | `AquaAppShell` 双模式按需订阅流并隔离播放浮层重组；进度轮询由 `subscriptionCount` 按需启停 | [AquaAppShell.kt](../app/src/main/java/com/aqua/groove/ui/navigation/AquaAppShell.kt)、[PlaybackController.kt](../app/src/main/java/com/aqua/groove/playback/PlaybackController.kt) | 息屏播放零后台轮询唤醒 |
