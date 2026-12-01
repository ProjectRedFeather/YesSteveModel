# 上游基准复核（2026-11-30）：官方上游已进入下一代格式

## 结论

本仓库此前对齐的「上游」是 fork（`ProjectRedFeather/YesSteveModel`，`dev/1.20 = 74c53b58`）。
官方 `YesSteveModel/YesSteveModel` 的 `dev/1.20` 已到 **`3ec70681`**，那 **20 个提交不是增量修补，
而是模型身份与协议的一次代际重构**。要与「官方最新格式」一致，靠 merge 不可行（试合并 **404 个冲突文件**），
只能按层做迁移；代价与收益需要项目所有者拍板。

## 证据

### 分支关系

```
merge-base                       5c50777f
origin/dev/1.20  领先 upstream    51 个提交（含本仓库自己的工作）
upstream/dev/1.20 领先 origin      20 个提交（官方新架构）
```

官方这 20 个提交含 `3ec70681 Merge dev/1.20_local into dev/1.20`、`15c2c25f 整理文档治理规则…`、
`e6fd6d28 优化 PlayerModelScreen gui 响应性` 等。

### proto 层面的代际差异（官方 vs 本仓库）

| 位置 | 本仓库（fork 代） | 官方（3ec70681） |
| --- | --- | --- |
| `manifest/info/properties.proto` | `bytes model_id = 1`（32 字节哈希） | **`string model_id = 1`** |
| `common/sound.proto` | `uint32 stream_id = 6` | **`bytes first_page = 6` + `repeated uint32 chunk_ids = 7`** |
| `baked/asset_manifest.proto` | `container_id / render_target_id / input_hash / animations` | 另增 `programs`（`BakedProgramInput`）、`BakedAnimationEntry.source_file` |
| `baked/animation.proto` | 不存在 | **新文件**：烘焙动画改用 `program_id` 引用程序表（`BakedExpressionValue{num|program_id}`） |
| `manifest/info/export_info.proto` | `timestamp/version/extra` | 删除 `version`，`extra` 移到 2 |
| `network/common.proto` | `ModelReference{bytes model_hash = 1; bool builtin_default = 2;}` + `StateWriteMode` | **`string model_id = 1`**，且**没有 `StateWriteMode`** |
| `network/player_state.proto` | `PlayerStateReport/PlayerStateUpdate`（subject/mode/gameplay/…） | **整组换成 `SelectionChange/Selection/SelectionStateSync/SyncArguments/SelectionState`（intent_id 驱动）** |
| `network/control.proto` | `SelectModelRequest`、星标/授权快照、Molang 事件等 | 换成 `ExpressionTargetIdentity`、`ConfigAction`、`SubmitConfigActionRequest` 等 |
| `network/model_session.proto` | 27 个消息的会话/目录/传输集 | **+278 行**：`CatalogPublication.model_id` 变为 string、新增 `runtime_content_allowed`、`CatalogCollectionOperation.model_ids` 变为 string 等 |

`ModelFileIdentity(modelId, containerId)`、`byContainer` 索引等上游实现细节也印证了
「模型身份从单一内容哈希变为 string 标识 + 容器哈希」这一变化。

### 试合并结果

在 `session/upstream-format`（与 `dev/1.20` 同点）上执行 `git merge --no-commit upstream/dev/1.20`：
**404 个冲突文件**，覆盖 `model/catalog`、`model/storage`、`network/forge`、`client/model/internal/*`、
`geckolib3`、构建脚本乃至测试。说明两边已经不是「同一代码的增量差异」，而是两套实现。
随后已 `git merge --abort`，工作树未受影响。

## 这意味着什么

- 此前完成的「模型格式 wire 对齐」「协议共享消息字段号对齐」「native ABI 适配」**仍然有效且有价值**，
  但它们对齐的是 **fork 那一代**；与官方最新格式并不是同一张图纸。
- 「按上游 `model_session` 重写目录/传输」如果照官方最新版做，实际范围会扩大为：
  **身份模型迁移（bytes→string model_id）+ 目录/存储重构 + 会话与状态同步协议换代 + 音频分块存储**。
  这不是一个子系统的重写，而是牵动全仓的架构迁移。

## 可选路线

### A. 停在当前代际（推荐作为默认）

保持现有架构与已验证的 native 适配，不再追官方新格式。需要做的只是维护性工作：
继续修 bug、补测试、按需吸收官方提交中**与架构无关**的改进（GUI、性能、文档）。
代价：与官方最新模型文件/协议不再具备 wire 级互通（跨 MC 版本本来也不存在可对讲的对端）。

### B. 做官方新架构的分层迁移

若必须对齐官方最新格式，按依赖顺序分阶段，每阶段可编译可测试：

1. **身份模型**：引入 `string model_id`（保留 `model_hash` 作为内容寻址），先落在
   `ModelDescriptor`/`ModelFileIdentity` 与 `Properties.model_id` 的读写两侧；
2. **目录与存储**：`CatalogPublication`、`byContainer` 索引、`container_id` 语义与本地的
   `model_hash/descriptor_hash` 对齐；
3. **会话/目录传输**：按官方 `model_session.proto` 替换 `ModelList/CatalogDelta/AssetFragment`；
4. **状态同步**：按官方 `Selection*` 替换 `PlayerStateReport/Update`；
5. **音频**：`stream_id` → `first_page` + `chunk_ids` 的分块存储与读取；
6. **烘焙动画**：`BakedExpressionValue.program_id` 与程序表（`BakedProgramInput`）。

每一步都要带 wire 级测试（沿用 `ManifestWireLayoutTest`/`ProtocolWireLayoutTest` 的做法），
并且明确旧缓存/旧模型的失效与迁移策略。工作量按周计，期间主线应保持可用（分支推进）。

## 当前可用状态（2026-11-30）

- `dev/1.20`：模型格式与协议（fork 代）对齐完成；新构建的 `ysm.dll` 经 `4008d6d6` 适配后加载正常，
  `gradlew build` 全绿（63 测试 0 失败）；`runClient` 可进入世界并渲染。
- `YesSteveModel-Native`：已合并官方 `origin/dev` 并能独立构建。

## 完成情况（2026-12-01）：六个阶段全部落地

按上文 B 路线推进，六阶段均已在 `dev/1.20` 合入并通过全量测试（99 个测试 0 失败 3 跳过）：

| 阶段 | 内容 | 提交 |
| --- | --- | --- |
| 1 身份模型 | `ModelId`（`hash:<64 hex>` / `namespace/name[@version]`）、`ModelFileIdentity`；`Properties.model_id` 由 bytes 改为 string，读写与布局校验适配 | `6c173428` |
| 2 目录身份与索引 | `CatalogPublication`/`CatalogAccess`、`CatalogPublicationMapper`、`byContainer` 索引 | `7fa35e85` |
| 3 会话目录片段 | `model_session.proto`、`PublicationEntry`/`RemotePublicationSnapshot`、`SessionCatalogCodec` | `cc17ebab` |
| 4 增量与元数据/chunk/presentation | `SessionCatalogDeltaCodec`、`MetadataPrefixCodec`、`ChunkTransferCodec`、`PresentationPageCodec` | `212d3ed5` |
| 5 状态同步 | `selection.proto`（Selection 系列）、`SelectionSyncCodec`、`SelectionRoamingState` 与 `RoamingStateCodec` 桥接；`ModelReference.model_id` 改为 string | `026a4946` |
| 6 音频与烘焙 | `Sound.first_page` + `chunk_ids` 取代 `stream_id`、`OggPages`、`BakedProgramTable`、`BakedExpressionMapper`、`baked/animation.proto` | `35e82a92` |

合入主线的提交：`5c7809bd`（1+2）、`47c2fb7e`（3）、`f38f452c`（4）、`9c669b4c`（5+6）。

**范围说明**：这些阶段交付的是**格式层**（proto 定义、身份模型、编解码器、索引与映射），
与官方新格式在字段号、类型与语义上对齐；旧的状态同步与目录传输路径保持可用。
把线上协议切换到这些新编解码器是另一项集成工作，需要按上述阶段逐段替换并回归测试，
不在本轮范围内。模型容器/音频写出侧已实际使用新字段（`model_id` 字符串、`first_page`、`chunk_ids`），
`ModelFileConstant` 升至 `0.3.0-unstable`、`PARSER_PROFILE_VERSION` 升至 4，旧缓存按版本失效。