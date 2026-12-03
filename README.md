# AllMusicBilibiliApi

AllMusic 的 B 站音乐源。玩家用 BV、av 或 B 站视频链接点歌，客户端直接从 B 站 CDN 下载纯音频播放。

## 与宿主的关系

本仓库只实现 AllMusic 的 `IMusicApi`。播放、队列、进度同步和客户端解码都由 AllMusic 负责（客户端需支持 fMP4 解码，如 [Huaxidesu/AllMusic](https://github.com/Huaxidesu/AllMusic)）。音频地址交给客户端直接下载，代理不转发音频。

若需要与网易云音乐源（`netapi`）共存并按链接/编号形态自动分流，可配合聚合源 [Huaxidesu/AllMusicAggregateApi](https://github.com/Huaxidesu/AllMusicAggregateApi) 使用：将本仓库产物放进 `plugins/AllMusic/api/libs/` 即可，无需放在 `api/`。

## 构建

需要 JDK 21 运行 Gradle，编译目标为 Java 8。

```powershell
./gradlew test jar
```

宿主接口默认取本机已部署的 `AllMusic_Server` JAR，可用 `-PallMusicJar=<路径>` 指定。

产物：`build/libs/bilibili-source-<版本>.jar`，JAR 根目录带 `version` 条目（内容为 `2`），供 AllMusic 判定 API 版本。

## 安装

1. 独立使用时把产物放进 AllMusic 数据目录的 `api/` 子目录；搭配 [AllMusicAggregateApi](https://github.com/Huaxidesu/AllMusicAggregateApi) 使用时放进 `api/libs/` 目录。
2. 在数据目录写 `bilibili-source.json`：

```json
{
  "enabled": true,
  "quality": "balanced",
  "searchEnabled": true
}
```

3. 执行 `/music reload`，控制台出现 `注册音乐源：bilibili` 即加载成功。

同一 `api/` 目录内只能存在一个 `bilibili` 子源，否则加载器会拒绝后注册的实现。

## 配置

| 键 | 缺省 | 说明 |
|---|---|---|
| `enabled` | `false` | 子源总开关。关闭时点歌与搜索都不响应 |
| `quality` | `balanced` | `balanced` 取接近 96 kbps 的音轨，`high` 取最高码率 |
| `searchEnabled` | `true` | 关键词搜索 |
| `connectTimeoutMillis` | `3000` | 连接超时，范围 500 至 30000 |
| `readTimeoutMillis` | `5000` | 读超时，范围 500 至 30000 |
| `outlineCacheEntries` | `256` | 稿件概况缓存条数 |
| `outlineTtlMillis` | `600000` | 稿件概况缓存时长 |

非法取值回落到缺省，越界数值会被截断到范围内。

## 管理命令

```text
/music bcookie status
/music bcookie set <名称> <值>
/music bcookie remove <名称>
/music bcookie import <name=value; name2=value2>
/music bcookie clear
```

仅管理员可用：控制台、具备 op 权限的玩家，或 `config.json` 中 `adminList` 里的名字。

Cookie 存在宿主已有的 `cookie.json` 中（域 `bilibili.com`），与网易云共用同一份存储，重启后保留。

## 已知限制

关键词搜索依赖 B 站的搜索接口签名与设备指纹。当前实现已完成签名计算，但匿名请求仍会收到风控凭证（`v_voucher`）而非结果，因此搜索返回空列表。点歌、取流与播放不依赖搜索，功能正常。

要让搜索可用，可用 `/music bcookie` 写入登录态 Cookie（至少 `SESSDATA`）。Cookie 会随每次搜索请求发送，混淆键缓存同时失效以便重新获取。

## 点歌

```text
/music bilibili BV1GJ411x7h7
/music bilibili https://www.bilibili.com/video/BV1GJ411x7h7
/music bilibili https://www.bilibili.com/video/BV1GJ411x7h7?p=3
```

分 P 用 `?p=N` 表示。首页沿用裸编号，其他分 P 的队列编号为 `BV…?p=N`，便于回到同一分 P。

## 实现要点

- 输入解析、接口访问、选轨三者分离：`PartRef` 只做规范化，`CatalogGateway` 只做 HTTP 与响应转换，`PlaybackPolicy` 是纯函数。
- 选轨先过滤不可用候选，再排序：地址必须为 HTTPS、主机名命中允许的 CDN 根域、有效期覆盖曲目时长加 120 秒。优先标准端口，再按码率与有效期排序。
- 稿件概况走有界缓存，同一稿件的并发查询只发一次请求。音轨地址每次播放都重新获取。
- 网络使用 JDK 自带 `HttpURLConnection`，不引入额外依赖。响应体上限 4 MiB。

## 许可

`GPL-3.0-only`，与 AllMusic 的 GPL-3.0 兼容。