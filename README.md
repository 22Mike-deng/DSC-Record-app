# DSC-Record-app

**一款完全离线的 Android 应用，用来归档 AIGC 图片与视频作品的「标题、访问链接、生成提示词」。**

应用内名称：**LiRecord Note** ｜ 包名：`com.lirecord.note` ｜ 当前版本：`v1.0.0-alpha01` ｜ 平台：Android 8.0+

> 仓库名 `DSC-Record-app` 与包名沿用了早期命名，应用图标与界面显示的名称是 LiRecord Note，两者指同一个应用。

---

## 这是什么

一年下来，你可能在 Midjourney、即梦、可灵、Stable Diffusion、Runway 里产出了几百张图、几十条视频。它们散落在不同平台的账号里：作品页链接埋在聊天记录中，提示词留在临时文档里，换一台设备、或平台清理一次缓存，就再也找不回来了。

DSC-Record-app 只做一件事——把一次创作压缩成一条记录：**作品叫什么、在哪里能打开、用了什么提示词**。记录按分类与专辑归拢，支持全文搜索，提示词一键复制；需要迁移时导出一份 JSON 就能带走。

它不管理文件：不下载图片、不转存视频、不内嵌播放器。作品本身仍在你原来的平台，应用只保存指向它的链接和文字。所有数据存放在设备本地的 SQLite 中，不需要注册账号，不上传服务器，也不接入任何统计或广告 SDK。

## 解决什么问题

| 现状 | 本应用的做法 |
| --- | --- |
| 作品页链接散在聊天记录、收藏夹、备忘录 | 标题与链接成对保存，按分类 / 专辑归档 |
| 提示词反复重写，或散落在不同文档 | 完整提示词随记录保存，支持保留换行，一键复制 |
| 想找某张图，却记不起当时的关键词 | 标题、链接、提示词三字段搜索，忽略英文大小写 |
| 换手机或重装应用要重新整理 | 导出 `.lirecord.json`，新设备导入即可恢复关系 |
| 云笔记要登录、要联网、担心内容被采集 | 完全离线，无需账号，数据不出设备 |

## 核心能力

- **两类记录**：图片与视频共用作品页在页内切换，各自独立成列表并各有新增入口；字段校验统一（标题 ≤ 120 字、链接必须为 HTTP/HTTPS 且含有效主机、提示词 ≤ 20000 字）。
- **组织结构**：分类必填、专辑可选；删除专辑仅解除关联，不删除记录；非空分类禁止删除，需先迁移记录。
- **查找**：类型 + 分类 + 专辑组合筛选，叠加关键词搜索，结果按更新时间倒序。
- **预览**：图片按链接加载缩略图，加载失败或非图片时回退到内置插画；视频不在应用内播放，交由系统浏览器或原平台打开。
- **备份**：全量导出为 JSON，导入前校验版本、结构与外键，单事务合并写入，失败整体回滚。
- **细节**：编辑草稿自动保存（进程被杀后可恢复）、返回前提示未保存内容、深色模式跟随系统、长文本可复制可滚动。

## 明确不做

图片/视频文件的上传、下载与本地媒体库；应用内视频播放器；AIGC 内容生成或模型调用；用户账号、云同步与多设备同步；标签、收藏、日历、统计图表与回收站；iOS、桌面端与 Web 端。

## 页面结构

底部导航四个一级入口：**首页**（最近记录、创作库统计、搜索入口）、**图片/视频**（页内切换类型，图片双列网格、视频列表）、**分类**、**专辑**。二级页面包括新增/编辑、记录详情、分类或专辑下的记录集合、搜索、设置与备份。

---

## 版本与产物路径

| 项 | 值 |
| --- | --- |
| 当前版本标签 | `v1.0.0-alpha01` |
| versionName / versionCode | `1.0.0` / `1` |
| 应用 ID | `com.lirecord.note` |
| 最新 Debug APK | [`android/app/build/outputs/apk/debug/app-debug.apk`](android/app/build/outputs/apk/debug/app-debug.apk)（约 18 MB，可直接安装） |
| Release APK | [`android/app/build/outputs/apk/release/app-release-unsigned.apk`](android/app/build/outputs/apk/release/app-release-unsigned.apk)（约 1.8 MB，未签名；该产物基于较早一次构建，分发前请用最新代码重新构建） |
| 构建产物目录 | [`android/app/build/outputs/apk/`](android/app/build/outputs/apk/) |

三点说明：

1. **仓库不含二进制产物**。`build/` 已被 `.gitignore` 排除，克隆后需要按下节命令本地构建。上表的链接指向构建产物，**在本地仓库中可直接点开，在 GitHub 网页上会 404**；对外分享安装包请使用 GitHub Releases。
2. **Release 包尚未签名**。正式分发需要配置 keystore，建议通过 GitHub Releases 附上签名后的 APK。
3. **分发渠道**：[GitHub Releases](https://github.com/22Mike-deng/DSC-Record-app/releases)，发布时上传签名后的 APK 并附上版本说明。

## 构建

环境要求：JDK 17 及以上（本项目在 JDK 21 验证）、Android SDK Platform 35、Build-Tools 34 及以上。

```bash
cd android
./gradlew assembleDebug        # 生成 app-debug.apk
./gradlew assembleRelease      # 生成未签名 release 包
./gradlew testDebugUnitTest    # 运行单元测试
```

Windows PowerShell 使用 `.\gradlew.bat`。首次运行需在 `android/local.properties` 中写入本机 SDK 路径：

```properties
sdk.dir=C\:\\path\\to\\Android\\Sdk
```

仓库根目录下的 `.android-sdk/` 与 `.tools/` 仅是本机开发用的本地工具链，不纳入版本控制。

## 技术栈

| 领域 | 选型 |
| --- | --- |
| 语言 / 构建 | Kotlin 2.0.21、AGP 8.7.3、Gradle 8.9、KSP |
| 界面 | Jetpack Compose（BOM 2024.10.01）+ Material 3 |
| 架构 | 单 Activity + MVVM + 单向数据流，手动依赖容器 |
| 导航 | Navigation Compose |
| 本地存储 | Room 2.6.1（SQLite）、DataStore Preferences |
| 网络与图片 | OkHttp、Coil（仅加载用户提供的链接） |
| 序列化 | kotlinx.serialization（备份 JSON） |
| 兼容性 | minSdk 26（Android 8.0）/ targetSdk 35 |

## 目录结构

```text
android/                      Android 工程（单模块 app）
  app/src/main/java/com/lirecord/note/
    domain/                   模型、校验规则、仓储接口
    data/                     Room 实体与 DAO、仓储实现、备份、草稿
    ui/                       主题、公共组件、导航与各功能页面
  app/src/test/               单元测试
docs/                         需求、技术方案、数据库设计、测试计划
ui-preview/                   可交互原型（React + Vite）
```

## 文档

- [需求规格说明书](docs/01-需求规格说明书.md)：产品边界、页面、功能需求与验收标准
- [技术方案与开发设计](docs/02-技术方案与开发设计.md)：架构分层、数据流、备份与构建方案
- [数据库设计](docs/03-数据库设计.md)：表结构、索引、外键、查询与迁移
- [测试与验收计划](docs/04-测试与验收计划.md)：测试环境、用例与发布检查
- [文档索引](docs/README.md)
- UI 原型：`ui-preview/`（React + Vite，`npm run dev` 本地预览，仅作视觉与交互基准）

## 数据与隐私

- 应用仅申请 `INTERNET` 与 `ACCESS_NETWORK_STATE`，用于加载用户填写的图片链接与打开外部网页。
- 不收集账号、通讯录、位置、相册或麦克风数据，不申请存储权限（备份通过系统文件选择器完成）。
- 记录、提示词与链接不会被上传，也不写入日志。
- 备份文件为明文 JSON，首版不加密（对应需求待确认项 Q-05）。

## 已知限制

- 仅完成单元测试（16 例），仪器测试与 Compose UI 测试尚未补齐。
- Release 包未签名，未在 Android 8.0 真机完成完整验收。
- 界面文案暂内联在 Compose 中，尚未统一抽取到 `strings.xml`。
- 视频记录「链接」的语义（作品页 / 直链 / 封面）待确认（Q-01）。

## 版本记录

| 版本 | 说明 |
| --- | --- |
| `v1.0.0-alpha01` | 首个可运行版本。完成工程骨架与数据库、记录/分类/专辑 CRUD、搜索筛选与图片预览、编辑草稿、JSON 备份导入导出；Debug 与 Release 均构建通过，16 个单元测试通过。 |

---

## 附录：文档约定

以下内容承接自 `docs/README.md`（初始文档索引），供阅读需求与设计文档时对照。

### 编号规则

| 前缀 | 含义 |
| --- | --- |
| `D-xx` | 已确认决策 |
| `FR-xxx-xx` | 功能需求 |
| `NFR-xxx-xx` | 非功能需求 |
| `Q-xx` | 需求待确认事项 |
| `TQ-xx` | 技术待确认事项 |
| `TC-xxx-xx` | 测试用例 |

### 建议阅读顺序

1. 《需求规格说明书》——确认产品边界与业务规则
2. 《技术方案与开发设计》——确认架构与实现路径
3. 《数据库设计》——对照字段、关系与约束
4. 《测试与验收计划》——安排实现与验证

### 已确认的范围基线

- 应用名 LiRecord Note，平台 Android，技术路线 Kotlin 原生。
- 核心功能：AIGC 图片记录、AIGC 视频记录、分类、专辑。
- 数据策略：仅本地存储，提供本地 JSON 导出与导入。
- 文件策略：只保存链接，不上传、不管理图片与视频源文件。
- 首版不加入尚未确定的第三项业务能力。

### 范围控制

需求变更应先更新对应文档，再修改实现。记录字段、分类与专辑关系、备份格式、数据库版本发生变化时，必须同步更新需求、技术设计、数据库设计与测试用例，并补充对应测试。

