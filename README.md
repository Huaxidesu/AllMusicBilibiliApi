# AllMusicBilibiliApi

AllMusic 的 B 站音乐源。玩家用 BV、av 或 B 站视频链接点歌，客户端直接从 B 站 CDN 下载纯音频播放。

> **服主部署指南**：零基础分步安装 AllMusic、配置 B 站源与网易云音乐源，请参见 [安装手册](安装手册.md)。

## 与宿主的关系

本仓库仅实现 AllMusic 的 `IMusicApi` 接口。播放调度、队列管理、进度同步与客户端解码均由 AllMusic 负责，音频地址下发至客户端直接下载，代理端不转发音频流。

**宿主与客户端要求**：由于 B 站直连音轨为分段 MP4（fMP4）格式且部分节点校验来源请求头，**服务端与客户端须使用支持 `IMusicApi.getPlayHeaders` 与分片 MP4 解码的版本（请从 [Huaxidesu/AllMusic Releases](https://github.com/Huaxidesu/AllMusic/releases) 下载对应构建，源码位于 `feat/fmp4-audio` 分支）**。若服务端使用旧版接口（不支持 `getPlayHeaders`），需要来源校验的 `upos` 节点无法向客户端下发请求头；未包含分片 MP4 解码器的客户端则无法正常播放 B 站直连音频。

如需与网易云音乐源（`netapi`）共存并依据输入形态自动分流，可配合聚合源 [Huaxidesu/AllMusicAggregateApi](https://github.com/Huaxidesu/AllMusicAggregateApi) 使用：将本仓库产物放入 `plugins/AllMusic/api/libs/` 即可，无需置于 `api/` 根目录。

## 构建

需要 JDK 21 运行 Gradle，编译目标为 Java 8。

```powershell
./gradlew test jar
```

宿主接口默认读取本机已部署的 `AllMusic_Server` JAR，可通过 `-PallMusicJar=<路径>` 指定。

构建产物为 `build/libs/bilibili-source-<版本>.jar`，JAR 根目录包含 `version` 条目（内容为 `2`），供 AllMusic 判定 API 版本。

## 安装

1. 独立使用时将构建产物放入 AllMusic 数据目录的 `api/` 子目录；搭配 [AllMusicAggregateApi](https://github.com/Huaxidesu/AllMusicAggregateApi) 使用时放入 `api/libs/` 目录。
2. 在数据目录创建 `bilibili-source.json`：

```json
{
  "enabled": true,
  "quality": "balanced",
  "searchEnabled": true
}
```

3. 执行 `/music reload`，控制台输出 `注册音乐源：bilibili` 即表示加载成功。

同一 `api/` 目录内只能存在一个 `bilibili` 子源，否则加载器会拒绝后注册的实现。

## 配置

| 键 | 默认值 | 说明 |
|---|---|---|
| `enabled` | `false` | 子源启用开关。关闭时不响应点歌与搜索请求 |
| `quality` | `balanced` | `balanced` 选取最接近 96 kbps 的音轨，`high` 选取最高码率 |
| `searchEnabled` | `true` | 关键词搜索开关 |
| `connectTimeoutMillis` | `3000` | 连接超时，范围 500 至 30000 毫秒 |
| `readTimeoutMillis` | `5000` | 读取超时，范围 500 至 30000 毫秒 |
| `outlineCacheEntries` | `256` | 稿件概况缓存条数上限 |
| `outlineTtlMillis` | `600000` | 稿件概况缓存有效时长（毫秒） |
| `backupCdnHost` | `upos-sz-mirrorali.bilivideo.com` | 地方 `bcache`（`cn-*`）节点统一替换成的官方多线 CDN 主机名；设为 `""` 可禁用替换 |

非法取值会回退至默认值，越界数值会被截断到允许范围内。

## 管理命令

```text
/music bcookie status
/music bcookie set <名称> <值>
/music bcookie remove <名称>
/music bcookie import <name=value; name2=value2>
/music bcookie clear
```

仅管理员可执行：控制台、具备 op 权限的玩家，或 `config.json` 中 `adminList` 列出的用户。

Cookie 保存于宿主既有的 `cookie.json` 中（域为 `bilibili.com`），与网易云共用同一份存储文件，重启后保留。

## 已知限制

关键词搜索依赖 B 站的搜索接口签名与设备指纹。当前实现已完成签名计算，但匿名请求仍会返回风控凭证（`v_voucher`）而非搜索结果，因此匿名状态下搜索返回空列表；点歌、取流与播放不依赖搜索接口，功能正常。

如需启用搜索功能，可通过 `/music bcookie` 写入登录态 Cookie（至少包含 `SESSDATA`）。Cookie 会随每次搜索请求发送，混淆键缓存同时失效以便重新获取。

## 点歌

```text
/music bilibili BV1GJ411x7h7
/music bilibili https://www.bilibili.com/video/BV1GJ411x7h7
/music bilibili https://www.bilibili.com/video/BV1GJ411x7h7?p=3
```

分 P 通过 `?p=N` 指定。第 1 分 P 沿用原始视频编号，其余分 P 的队列编号格式为 `BV…?p=N`，以便定位到对应的分 P。

## 实现要点

- 输入解析、接口访问与选轨逻辑分离：`PartRef` 负责输入规范化，`CatalogGateway` 负责 HTTP 访问与响应转换，`PlaybackPolicy` 为无状态纯函数。
- 选轨先过滤不可用候选，再执行排序与归一化：地址必须为 HTTPS、主机名命中允许的 CDN 根域，且有效期须覆盖曲目时长加 120 秒；排序时优先需要站内来源的官方 CDN（避开易卡死的 `mcdn` 节点）与 443 标准端口，再按码率与有效期排序；若命中的是 `cn-*` 地方缓存且路径以 `/upgcxcode/` 开头，则按配置改写为官方多线 CDN（默认 `upos-sz-mirrorali.bilivideo.com`）。
- 稿件概况采用有界缓存，同一稿件的并发查询合并为一次上游请求；音轨地址每次播放均重新获取。
- 网络层使用 JDK 自带 `HttpURLConnection`，不引入额外第三方依赖，单次响应体上限为 4 MiB。

## 许可

`GPL-3.0-only`，与 AllMusic 的 GPL-3.0 兼容。