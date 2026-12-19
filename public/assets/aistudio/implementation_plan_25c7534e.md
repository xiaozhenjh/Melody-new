# MusicFree 插件化音乐播放器改造方案

将现有播放器改造为严格遵循 MusicFree 插件协议、以插件为核心驱动的简洁音乐播放器。界面深度对齐现有 Material 3 Expressive 风格，**底栏严格只保留「收藏」、「搜索」、「历史」三个 Tab**，将所有插件管理与多订阅源设置收口至「设置 → 插件」中。

---

## User Review & Critical Decisions

> [!IMPORTANT]
> 已根据您的最新指示全面更新主界面底栏与架构设计，请确认以下调整方案：

- **底栏严格限定为 3 个 Tab**：
  1. **收藏（Favorites）**：聚合用户收藏的歌曲与收藏歌单，支持快速回放、批量管理与离线标记。
  2. **搜索（Search）**：跨插件在线搜索主战场，支持按单曲、专辑、歌手、歌单、歌词类型搜索，并支持切换/筛选不同已安装插件，触底流式分页。
  3. **历史（History）**：基于数据库记录的最近播放时间（`last_played`），清晰展示播放历史轨迹，支持一键清空与接着听。
- **协议功能严格限定**：仅实现 MusicFree 插件协议（基础媒体类型、14 个标准插件函数、`userVariables`、`hints`、`supportedSearchType`、音质回退与 `maxAge` 缓存、结构化/逐字歌词、`env` 全局环境及内置 npm 包）定义的能力，杜绝非协议冗余功能。
- **插件管理置于「设置 → 插件」**：主界面不出现任何「xx中心」字样，插件管理完全收拢于设置中；预置 `https://qwerwhr.github.io/musicfree-plugins/plugins.json` 为默认订阅，所有订阅源一视同仁，用户可自由增删、刷新与切换。
- **极简原生质感**：复用既有的悬浮胶囊工具栏 `NavigationToolbar`、浮动 `NowPlayingBar`、动态模糊渐进式毛玻璃（Haze）与 Material 3 动效体系。

---

## 1. Overview & Core Concept

- **What It Does**: 默认作为极简播放器，在「设置 → 插件」中导入或订阅 JavaScript 插件后，全网搜索、音源解析、同步歌词、专辑/歌单详情、评论均由插件协议动态处理。
- **Three-Tab Workflow**:
  - **收藏（Favorites）**：沉淀用户精选内容（在线曲目加心收藏、导入自外部源的歌单）。
  - **搜索（Search）**：一键触达各大已安装插件的在线库，支持多源切换与分词搜索。
  - **历史（History）**：记录听歌足迹，实时回溯最近流媒体播放与本地试听记录。
- **Key Value**: 底栏结构极其克制清晰，功能高度聚焦，将复杂的插件生命周期和订阅维护完全置于设置中。

---

## 2. User Experience & Visual Design

### Key User Flows

1. **底栏三 Tab 极简浏览**：
   - 底部使用与原应用相同的 `HorizontalFloatingToolbar` 悬浮胶囊，平滑切换「收藏」、「搜索」、「历史」三个图标按钮：
     - **Tab 1 - 收藏**：展示加心收藏单曲列表及自建/导入的歌单。提供「全部播放」和「随机播放」快捷按扭。
     - **Tab 2 - 搜索**：顶部常驻搜索输入框，下方展示类型过滤 Chips（单曲 / 专辑 / 歌手 / 歌单 / 歌词）及支持当前类型的已安装插件切换栏。支持分页下拉与触底平滑加载（`isEnd` 判定）。
     - **Tab 3 - 历史**：按时间倒序排列近期播放的在线与本地歌曲，支持单曲重播、移除历史或一键清空。
2. **插件管理（设置 → 插件）**：
   - 路径为「设置（Settings）」→「通用（General）」→「插件（Plugins）」。
   - **安装方式**：支持网络 URL 直接安装、本地 `.js` 文件选择导入、以及查看/管理订阅源。
   - **订阅管理**：默认包含预置订阅 `https://qwerwhr.github.io/musicfree-plugins/plugins.json`，并支持用户添加自定义订阅源。所有订阅均可查看清单、一键安装、更新、编辑或删除。
   - **插件卡片**：展示插件名（`platform`）、版本、作者。支持启用/停用、更新（存在 `srcUrl` 时）、卸载，以及配置插件声明的 `userVariables`（供 `env.getUserVariables()` 读取）。当插件声明 `importMusicItem` / `importPlaylist` 时，展示导入入口并渲染 `hints` 提示。
3. **播放与沉浸式体验**：
   - 无论从搜索结果还是收藏/历史点击歌曲，调用插件 `getMediaSource` 解析音源流（自动音质回退与 `maxAge` 缓存）。
   - ExoPlayer 携带插件指定的 Headers 与 User-Agent 播放音频流，同时触发 `getLyric` 获取行级 LRC / 结构化逐字歌词并在播放器联动高亮滚动。

### Visual Identity & Theme

- **Aesthetic Direction**: 延续 Muzyakich 纯净、克制、富有表现力的 Material 3 风格。
- **Bottom Navigation**: 保持圆形悬浮工具栏质感，选中态与未选中态图标无缝切换（`MuzFilledIconToggleButton`）。
- **Consistent Surfaces**: 使用 `MuzSegmentedListItem` 圆角卡片组织列表，配合状态栏与底栏的动态毛玻璃雾面，不添加任何突兀元素。

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: 仅保留「收藏、搜索、历史」三大 Tab**
  - *Chosen Approach*: 替换原有的「歌单、歌曲、专辑、艺术家」四个库 Tab，重组为聚焦于流媒体播放核心场景的「收藏、搜索、历史」。
  - *Why*: 贴合插件化在线播放器的使用习惯——搜索发现、收藏沉淀、历史回溯，交互链路短，认知负荷最低。
  - *Alternatives Considered*: 保留原有库四 Tab 会导致与在线搜索割裂，底栏标签过多拥挤。
- **Decision 2: 严格依据插件协议实现**
  - *Chosen Approach*: 不额外制造私有协议扩展，全量覆盖 MusicFree 14 个标准方法（`search`, `getMediaSource`, `getMusicInfo`, `getLyric`, `getAlbumInfo`, `getPlaylistInfo`, `getArtistWorks`, `importMusicItem`, `importPlaylist`, `getTopLists`, `getTopListDetail`, `getRecommendPlaylistTags`, `getRecommendPlaylistsByTag`, `getMusicComments`）。
  - *Why*: 确保已有庞大插件生态（如预置订阅中的 76+ 个插件）可零成本直接运行。
- **Decision 3: 无头 WebView V8 异步桥**
  - *Chosen Approach*: 使用 Android 原生隐藏 `WebView` 执行 JS，注入标准 Polyfills（`axios`, `crypto-js`, `dayjs`, `cheerio`, `qs`, `he`, `big-integer`, `webdav`）和 `env`，由 OkHttp 接管网络请求。
  - *Why*: 原生支持 ES7/ES8，无 JNI/NDK 跨架构兼容问题，APK 体积可控且安全稳定。

---

## 4. Technical Architecture & Data Strategy

### System Architecture Diagram

```
┌────────────────────────────────────────────────────────────────────────┐
│                    Jetpack Compose UI (Material 3)                     │
├────────────────────┬────────────────────┬──────────────────────────────┤
│    Tab 1: 收藏     │    Tab 2: 搜索     │         Tab 3: 历史          │
│ (收藏曲目/自建歌单)│(多类型跨源流式搜索)│       (最近播放时间轴)       │
└─────────┬──────────┴─────────┬──────────┴──────────────┬───────────────┘
          │                    │                         │
          ▼                    ▼                         ▼
┌────────────────────────────────────────────────────────────────────────┐
│                   Main Navigation & ViewModel Layer                    │
│                 (Favorites, Search, History ViewModels)                │
└──────────────────────────────────┬─────────────────────────────────────┘
                                   │
                                   ▼
┌────────────────────────────────────────────────────────────────────────┐
│                  PluginRepository & PluginEngine                       │
│    (插件安装/启停/调用、订阅拉取与持久化、音源解析与缓存、歌词分发)     │
└─────────┬──────────────────────────────────────────────┬───────────────┘
          │                                              │
          ▼                                              ▼
┌───────────────────────────────┐              ┌─────────────────────────┐
│   Headless WebView JS Runtime │              │   Room Database Storage │
│ ┌───────────────────────────┐ │              │  - PluginEntity         │
│ │ V8 Engine + env 上下文    │ │              │  - SubscriptionEntity   │
│ │ 内置 8 大 npm 库 Polyfills│ │              │  - SongEntity (含历史)  │
│ └─────────────┬─────────────┘ │              │  - PlaylistEntity       │
│               ▼               │              └─────────────────────────┘
│       OkHttp 原生网络代理     │
└───────────────┬───────────────┘
                │ 音频 URL 与 Headers
                ▼
┌────────────────────────────────────────────────────────────────────────┐
│             ExoPlayer Audio Engine (:core:media-service)               │
│          (支持动态 Headers 注入、多档音质回退、媒体通知控制)           │
└────────────────────────────────────────────────────────────────────────┘
```

### Data Model & State

- **`NavigationTab`**:
  - `FAVORITES`: 收藏
  - `SEARCH`: 搜索
  - `HISTORY`: 历史
- **`PluginEntity`**: 唯一标识 `platform`、元数据 `author`、`version`、`srcUrl`、`supportedSearchType`、`userVariables` 设置值、启用状态。
- **`SubscriptionEntity`**: 预置初始订阅，支持用户任意添加、重命名、刷新、删除。
- **`SongEntity`**: 复用并扩展 `last_played`（时间戳，驱动历史 Tab）与 `is_favorite`（布尔值，驱动收藏 Tab）。

### Interactive Component & State Mapping

- **底栏切换**：`NavigationToolbar` 仅呈现收藏、搜索、历史三个切换图标，点击快速切换主内容区。
- **搜索交互**：输入关键字后，依据选中的类型与插件触发异步搜索，支持连续滑动翻页。
- **设置入口**：主界面顶栏保留设置图标，点击进入设置页即可看到「插件」选项，集中处理所有插件与订阅配置。
