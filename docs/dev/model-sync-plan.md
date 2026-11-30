# 模型层与上游同步方案

> **基准更新（2026-11-30）**：本文第 1–10 节对齐的是 fork（`74c53b58`）那一代。
> 官方 `YesSteveModel/YesSteveModel` 已到 `3ec70681`，模型身份与协议发生代际变化，
> 试合并有 404 个冲突文件，不能按本文继续「逐字段对齐」。请先读
> [upstream-rebaseline-2026-11.md](upstream-rebaseline-2026-11.md) 再决定后续方向。
> 第 11 节（native ABI 适配）不受影响，仍然成立。

> 制定于 2026-10-27。基于 `dev/1.20`（本地 `08039b55`）与上游 `origin/dev/1.20`（`74c53b58`）的实际差异。
> 本文只讨论**模型层**（asset protobuf / codegen / baked cache / 模型加载链路），不涉及渲染事件 API 与附属模组兼容性检查。
>
> **进度**：L1（数据格式对齐）已落地——manifest 改为保存完整 `GeoModel`、chunk 名 `bake_hash`、
> schema 版本 `0.2.0-unstable`、proto 死字段已移除，native 侧的兼容补丁（`cce3f75`）已回退。
> L2（`ModelHash` → `Hash256`）已落地，方法名 `getModelHash()`/`modelHash()` 与上游一致保持不变。
> L3（codegen）已完成试跑，结论是**不做**：上游 patched 运行时与 stock quickbuf 不兼容，切换需要重写
> 缓冲区/工具层，收益仅是「可逐字拷贝上游代码」，风险却集中在无测试覆盖的模型解析路径。详见第六节。

## 一、结论先行

模型层的差异可以拆成三层，三层互相独立、可以分别提交与回退：

| 层 | 差异 | 影响面 | 建议 |
|---|---|---|---|
| L1 数据格式 | 本地 baked cache manifest 存 `GeoModelIndex`（不含 cubes），上游存整份 `GeoModel`（含 cubes bytes）；chunk 名 `model_hash` vs `bake_hash`；schema 版本 `0.1.0` vs `0.2.0` | Java 4 文件 + native 3 文件 | **先做**（半天，低风险） |
| L2 命名 | 本地 `ModelHash`，上游 `Hash256` | 105 文件 / 701 处，纯机械 | 其次（1 小时） |
| L3 codegen | 本地 stock quickbuf 1.4（`*OuterClass` + `newInstance()` + `mixel.*`），上游 patched quickbuf-ysm（顶层类 + `newBuilder()` + `com.elfmcys.ysm.proto.mixel.*`） | 38 文件 / 340 处 `OuterClass` / 152 处 `newInstance()` | 最后（1~2 个专注会话） |

**推荐顺序：L1 → L2 → L3。** L1 能让 Java 与 C++ 两侧的 proto 差异同时清零（并且可以回退本轮给 C++ 加的兼容补丁）；L3 才解决「每次同步上游模型代码都要手工翻译」的根因，做完之后上游代码（含 `src/test`）可以逐字拷贝。

如果只想用最小成本换取「不再天天手工翻译」的一部分收益：只做 L1 + L2（约 1 天，低风险），接受后续移植仍需按第 5 节的对照表人工适配。

## 二、现状（可复核）

### 2.1 codegen

| 项 | 本地 | 上游 |
|---|---|---|
| 生成器 | `us.hebi.quickbuf:protoc-gen-quickbuf:1.4`（`gradle/schema.gradle`） | `libs/protoc-gen-quickbuf-1.4.1-ysm-shaded.jar`，1,517,547 B，已提交进仓库 |
| 运行时 | `us.hebi.quickbuf:quickbuf-runtime:1.4` | `libs/quickbuf-runtime-1.4.1-ysm.jar`，138,628 B；`ysmImplementation files(...)` |
| 本地仓库 | 无 `libs` | `flatDir { dir 'libs' }` |
| 包名改写 | `replace_package=ysm=com.elfmcys.ysm.proto` | 同上 **+** `replace_package=^mixel=com.elfmcys.ysm.proto.mixel` |
| 产物形态 | `mixel.asset.model.data.GeoModelOuterClass.GeoModel` | `com.elfmcys.ysm.proto.mixel.asset.model.data.GeoModel`（顶层类） |
| 构造 API | `X.newInstance()`，链式 setter | `X.newBuilder()...build()`；上游 `src/main` 里 `newBuilder()` 142 次、`newInstance()` 1 次 |

本地需要迁移的调用点（用 `grep` 复核）：

```
OuterClass            340 处 / 38 文件
.newInstance()        152 处
.getMutable*()         45 处
.hasXxx()             404 处
```

### 2.2 数据格式（baked cache）

本地（`BakedModelWriter` / `BakedModelView` / `BakedModelConstant`）：

- manifest chunk 写 `GeoModelIndex`：bones + properties + legacy_format，**不含 cubes**；
- chunk 名 `model_hash`，schema 版本 `0.1.0-unstable`；
- `BakedModelView` 用 `GeoModelOuterClass.GeoModelIndex.parseFrom(ProtoUtil.source(arrayBuffer))`。

上游：

- manifest chunk 直接写整份 `GeoModel`（含 `cubes` bytes 字段）；
- chunk 名 `bake_hash`，schema 版本 `0.2.0-unstable`；
- 上游文档 `docs/architecture/rendering/bake-and-partition.md` 明确写了方向：
  「Serialized cache 的私有 manifest 直接保存完整 `GeoModel`，包括 cubes。Java 通过 QuickBuffers 的
  buffer-backed view 读取该消息，**不再**为避免 cubes 拷贝维护独立 `GeoModelIndex`」。

本地 proto 相对上游多出的字段及实际使用情况：

| 字段 | 写入方 | 读取方 | 结论 |
|---|---|---|---|
| `GeoModel.cubes`（本地为 field 4，上游 field 3） | `GeoBuilder` | native bake | 需保持，只是字段号要回到 3 |
| `GeoModel.legacy_format`（field 3） | `BakedModelWriter` | 无 | 死字段 |
| `GeoModelIndex`（本地新增 message） | `BakedModelWriter` | `BakedModelView` / `BakedModelCache` / `GeoModel` | 用上游「整份 GeoModel」方案后可删 |
| `GeoProperties.identifier` | `GeoBuilder` | 无（`GeoModel.identity` 是 Java 构造参数，见 `fb25a938`） | 死字段 |
| `GeoProperties.visible_bounds_*` | `GeoBuilder` | 无 | 死字段 |

### 2.3 命名

`com.elfmcys.ysm.model.domain.ModelHash`（701 处 / 105 文件）对应上游 `Hash256`。上游在 `ab6eb99e` 里
把 `ModelHash.java` 重命名为 `Hash256.java`，语义不变。

### 2.4 双侧耦合（本轮产生）

为了让 C++ 能读本地这套「legacy_format + cubes bytes」格式，本轮在 native 仓库提交了 `cce3f75`，改了：

- `modules/proto/include/proto/asset/model/data/geo_model.proto.h`（`GeoProperties`/`GeoModel` 结构）
- `modules/gfx/src/bake/baked_model.cc`（先解析 cubes 字节）
- `modules/legacy/src/v3/conversion/projector.cc`（写 cubes 字节 + 标 legacy_format）

**若采纳 L1 的上游格式，这三处可以整体回退**（`git revert cce3f75`），native 侧只剩 cryptopp 与
`YSM_JNI_ENTRY` 两个构建修复，与上游的差异降到接近零。

## 三、分阶段方案

### L1 数据格式对齐（半天，低风险）

1. `src/main/proto/asset/model/data/geo_model.proto` 回到上游字段：删 `GeoModelIndex`、`GeoModel.legacy_format`，
   `cubes` 回到 field 3，`GeoProperties` 只留 `texture_height = 1` / `texture_width = 2`。
2. `GeoBuilder`：停止 `setIdentifier` / `setVisibleBounds*` / `addAllVisibleBoundsOffset`
   （`GeometryDescription` 的字段保留，json 解析不受影响）。
3. `BakedModelWriter.setData(...)`：`addProtoChunk(MANIFEST_CHUNK_NAME, sourceModel, 0)`，删掉 `createIndex`。
4. `BakedModelView`：改存整份 `GeoModel`（`ProtoSource` buffer-backed，零拷贝），
   `modelIndex()` → `model()`；`BakedModelCache` 改用 `view.model().getBones().length()`；
   `GeoModel` 的 index 构造重载改为接收整份 `GeoModel`。
5. `BakedModelConstant`：`BAKE_HASH_CHUNK_NAME = "bake_hash"`、`CURRENT_VERSION = "0.2.0-unstable"`。
6. native：`git -C YesSteveModel-Native revert cce3f75`，`bootstrap.cmd build native` 重建 dll，
   装回 `src/main/resources/META-INF/native/ysm.dll`。

验收：

```
.\gradlew.bat build --offline        # 含 10 个 native 测试
.\gradlew.bat generateBuiltinDefaultContract --offline
```

风险与说明：

- 旧 baked cache 因 schema 版本 bump 自动失效（这是预期行为，不是回归）；
- `GeoModel.identity`（`fb25a938` 的 Java 侧 cache identity）不受影响，仍是构造参数。

### L2 命名对齐（1 小时，纯机械）

`ModelHash` → `Hash256`（105 文件 / 701 处），同名文件重命名
`src/main/java/com/elfmcys/ysm/model/domain/ModelHash.java` → `Hash256.java`。

验收：编译 + 测试。建议单独一个提交，便于回退。

### L3 codegen 对齐（1~2 个专注会话，中高风险）

这是根因项：做完后上游模型/网络层代码与测试可逐字拷贝，`ab6eb99e` 剩余部分
（渲染事件 API、附属模组兼容性注解处理器、`LegacyModelImporter`）的移植成本从「逐行翻译」降到「拷文件 + 接线」。

1. **取出上游工件（无需联网）**：

   ```
   git cat-file blob origin/dev/1.20:libs/protoc-gen-quickbuf-1.4.1-ysm-shaded.jar > libs/protoc-gen-quickbuf-1.4.1-ysm-shaded.jar
   git cat-file blob origin/dev/1.20:libs/quickbuf-runtime-1.4.1-ysm.jar          > libs/quickbuf-runtime-1.4.1-ysm.jar
   ```

2. `build.gradle`：加 `flatDir { dir 'libs' }`；`ysmImplementation files('libs/quickbuf-runtime-1.4.1-ysm.jar')`。
3. `gradle/schema.gradle`：插件换 `libs:protoc-gen-quickbuf:1.4.1-ysm:shaded@jar`，
   加 `replace_package=^mixel=com.elfmcys.ysm.proto.mixel` 与 `indent=4`。
4. **双轨期**：先让新旧两套生成物并存（旧的 `*OuterClass` 仍可用），按包逐个迁移：
   `common` → `asset/model` → `manifest` → `strings` → `baked` → `network`。
   每迁一个包跑一次 `compileJava`，通过后立即提交。
5. 收尾：删旧轨（去掉 `us.hebi.quickbuf` 依赖与相关 `excludeGroup`），全量 `build` + 测试。

风险点（**未验证，需在第 1 步先确认**）：patched 生成器输出的是 protobuf-java 风格的 API
（`newBuilder()` / `build()` 已由上游 `src/main`、`src/test` 的用法证实），但以下细节必须先用一个**小 proto**
（如 `common/image.proto`）生成一次对照确认，再决定迁移写法：

- repeated 访问：`getXCount()` / `getX(int)` / `addAllX(...)` 是否与 protobuf-java 一致；
- 可选字段判断：`hasXxx()` 是否保留；
- `getMutableX().setInternalArray(byte[])` 这类 quickbuf 特有写法在新生成物下如何替代（bytes 字段可能要改 `setX(ByteString)`）；
- `RepeatedByte` / `ProtoSource` / `ProtoSink` 的 API 是否与现有 `ProtoUtil` 兼容。

## 四、阶段划分与提交策略

| 阶段 | 内容 | 预计 | 风险 | 提交粒度 |
|---|---|---|---|---|
| L1 | proto 字段回退 + writer/view/cache 改造 + native 回退 | 半天 | 低 | 1 个提交 |
| L2 | `ModelHash` → `Hash256` | 1 小时 | 低 | 1 个提交 |
| L3 | codegen 双轨 + 逐包迁移 | 1~2 会话 | 中高 | 每包 1 个提交 |
| L4 | `ab6eb99e` 剩余特性（渲染事件、注解处理器、`LegacyModelImporter`） | 依赖 L3 | 中 | 按特性拆分 |

统一验收命令：

```
.\gradlew.bat build --offline                                   # 不要 -x test
.\gradlew.bat generateBuiltinDefaultContract --offline          # 内置模型烘焙（走真 dll）
```

必要时 `.\gradlew.bat runClient` 实测模型加载、骨骼颜色/发光、轮盘 UI、音效。

## 五、附：proto API 对照表（L1/L2 阶段手工移植用）

| 场景 | 本地 stock quickbuf | 上游 patched（OrmLite 风格不可变消息） |
|---|---|---|
| 构造 | `X.newInstance().setA(1).addB(2)` | `X.newBuilder().setA(1).addB(2).build()` |
| 嵌套类型引用 | `GeoModelOuterClass.GeoModel` | `GeoModel`（顶层类，无 `OuterClass`） |
| 包名 | `mixel.asset.model.data` | `com.elfmcys.ysm.proto.mixel.asset.model.data` |
| 解析 | `X.parseFrom(ProtoSource.newInstance(buf))` | `X.parseFrom(ProtoSource)`（仍在） |
| bytes 字段 | `getMutableCubes().setInternalArray(byte[])` / `getCubes().array()` | `cubes()` 返回 `java.nio.ByteBuffer`；写入 `setCubes(ByteBuffer)` |
| 可选字段判断 | `hasParent()` + `getParent()` 返回可空 `String` | `hasParent()` + `parent()` 返回 `Optional<String>`；`debug()` 返回 `Optional<Boolean>`，`cubeCount()` 返回 `OptionalInt` |
| repeated | `getBones().length()` / `getPivot().get(i)` | `bones()` 返回 `ObjectList<Bone>`、`pivot()` 返回 `FloatList`（同样是 `.length()`/`.get(i)`） |
| 标量 | `getName()` | `name()`（无 `get` 前缀） |

## 六、L3 试跑结论（2026-10-27，结论：不迁移）

试跑方式：把上游两个 jar 从 git 取出放进 `libs/`，`schema.gradle` 同时注册 stock 与 patched 两个生成器
（双轨），`build.gradle` 把运行时换成 `libs/quickbuf-runtime-1.4.1-ysm.jar`，然后 `generateProto` + `compileJava`。

结果：

1. **生成器可用**：`libs/protoc-gen-quickbuf-1.4.1-ysm-shaded.jar` 在本地 protoc 3.21.12 下正常出码，
   产物 115 个 java 文件，包名与上游一致（`com.elfmcys.ysm.proto.mixel.*`），API 形态见第五节。
2. **运行时不可替换**：`libs/quickbuf-runtime-1.4.1-ysm.jar` 只有 99 个类，
   没有 `RepeatedByte` / 任何 `Repeated*` / `JsonSink` / `FieldName` / `Message`，
   容器类（`ObjectList`、`FloatList`）改由生成器随每个包生成。
   本地 `buffer/ArrayBuffer`、`util/ProtoUtil` 等 9 个文件依赖 `RepeatedByte`，
   在 patched 运行时下直接编译失败。
3. **双轨不可行**：两套生成代码都声明 `us.hebi.quickbuf` 包，同一 classpath 只能有一份运行时，
   所以「新旧并存、逐包迁移」这条路走不通，只能一次性整体切换。

结论：**不做 L3**。理由是不成比例的投入产出：

- 功能零收益——wire 格式完全一致（L1 已经对齐），只是 Java 侧代码风格不同；
- 切换代价不止 39 个 proto 使用文件（57 处访问器、152 处构造），还要重写缓冲区/工具层与
  `getMutable*`（45 处）相关代码；
- 风险集中在没有测试覆盖的路径（动画解析、控制器、网络包），收益只是「以后能逐字拷贝上游代码」。

如果将来确实需要逐字拷贝上游模型代码（例如移植 `LegacyModelImporter`），正确做法是
按第五节的对照表做**针对性适配**，而不是整体换生成器。

## 七、L4 进度（`ab6eb99e` 的剩余特性）

| 特性 | 状态 | 说明 |
|---|---|---|
| 兼容性注解处理器 | ✅ 已移植 | `api/annotation/*`、`api/internal/processor/*`（11 个文件）、`api/internal/event/YsmEventHandlerRegistration`、`api/internal/annotation/*`、`META-INF/checker-template.java.txt`、`META-INF/services/javax.annotation.processing.Processor`，以及 `src/processorTest` 下的 3 个测试（11 个用例）。ASM 通过 `relocateProcessorAsm` 任务 relocate 到 `com.elfmcys.ysm.api.internal.processor.asm` 后随 jar 分发。 |
| `YsmEventHandlerLoader` | ✅ 已移植（Fabric 版） | 上游依赖 Forge scan metadata，这里改成用随包 ASM 读各模组根路径下的 class 文件做类级注解发现；时机对齐 `FMLLoadCompleteEvent`（服务端 `SERVER_STARTING`、客户端 `CLIENT_STARTED`）。 |
| 事件总线 | ✅ 已补 | `event/bus`：`Event`/`@SubscribeEvent`/`@Cancelable`/`ModBusEvent`/`EventBus`，替代 NeoForge `IEventBus`；`YesSteveModel.registerEventHandler`/`postEvent` 与上游同名 API 对齐。 |
| 渲染事件 API | ✅ 与上游一致 | `RenderModelEvent`/`RenderLayerEvent` 已在 `GeoReplacedEntityRenderer` 发布（取消即跳过渲染/整层），签名按 26.3 适配（`SubmitNodeCollector`、`rendertype.RenderType`）。`RegisterRenderStateModifierEvent`/`RenderStateModifier` 只是对外 API：全量 grep 上游 `dev/1.20` 主源码，除这两个定义文件外**没有任何发布点**，所以本地「定义了但没人发布」与上游行为相同，不是缺口（后续若上游接入，本地跟着接）。 |
| 模型定位器事件 | ✅ `HUMANOID_FULL` 已接 | `PlayerLocator.init()` 冻结前发布 `RegisterModelLocatorEvent`。本地只有玩家定位器；`PROJECTILE`/`VEHICLE`/`HUMANOID_FIRST_PERSON` 没有对应实现。 |
| Bone 渲染 molang 函数 | ✅ 已移植 | `bone_color` / `bone_transparency` / `bone_glow` 在 `YSMBinding` 注册，名称与上游一致；上游测试一并移植（2 个用例）。 |
| Ogg 音频探测 | ✅ 已移植 | `format/media/SupportedAudioProbe`（18 KB，纯 JDK）：Ogg 容器 + Opus/Vorbis 头部/CRC/时间线校验。上游测试依赖外部契约 fixture，本地无 fixture 时按 `Assumptions` 跳过。 |
| 资产容器 blob 层 | ✅ 已移植 | `AssetContainerWriter.addStoredChunk`（保留源逻辑哈希）、`AssetFileWriter` 的 `BlobEntry`（压缩级别 + 编码 + 解码尺寸）、`addImageBlob`、`storedList`、`ModelFileWriter.setManifestExact` 与 `PROP_MODEL_ID`。wire 格式未变，只是写出了原先省略的 encoding/decodeSize。 |
| `LegacyModelImporter` | ✅ 已移植 | 346 行全部就位：校验原生描述符/记录，重建 manifest（原样字节）、`StringData`、`ModelData`、图片 blob、缩略图/图标与音频流。proto 访问器按 quickbuf 适配（`getInfo()`/`getProperties()`/`getHashId()`/`getCommonBehavior()`/`getSounds()`/`getStreamId()`），逻辑未改。`model/importer/LegacyImporter` 不再抛「不可用」，改为委派 `stage(...)`，`PROFILE_VERSION` 升为 `:v3` 让旧缓存失效。 |
| 旧模型相关测试 | ✅ 已移植 | `NativeLegacyProtocolTest`（14）、`NativeLegacyImporterTest`（1）、`LegacySoundProjectionTest`（1，无 fixture 时跳过）、`SupportedAudioProbeTest`（2，同上），以及新增的 `AssetFileWriterTest`（4，覆盖 blob 层）。`LegacyModelImporterCorpusTest` 未移植：它依赖本地不存在的 `model.catalog.RawModelImporter`/`ModelSourceResolver` 结构与外部语料。 |
| V3 导入接线 | ✅ 已验证 | `LegacyImporterTest`（3 个用例）：伪 V3 头识别、走完整 JNI 链路后的**有类型失败**（状态码非 0、失败不留产物）、`PROFILE_VERSION` 锁值。成功路径仍需真实语料。 |

## 八、L3 最终复核与对齐现状（2026-10-28）

### 8.1 L3 复核证据

从 `origin/dev/1.20` 取出 `libs/quickbuf-runtime-1.4.1-ysm.jar`（138,628 B）逐项核对：

| 检查项 | 结果 |
|---|---|
| 类总数 | 99 |
| `RepeatedByte` / 任何 `Repeated*` | **0** |
| `JsonSink` / `FieldName` / `quickbuf/Message` | **0** |

本地对 stock quickbuf 的依赖面（`src/main/java`）：

| 指标 | 数量 |
|---|---|
| 引入 `us.hebi.quickbuf.*` 的文件 | 23 |
| 使用 `RepeatedByte` 的文件 / 出现次数 | 9 / 21 |
| `newInstance()` 调用 | 144 |
| `getMutable*` 调用 | 43 |

结论不变（维持第六节）：**不迁移**。原因不是工作量，而是 patched 运行时把 quickbuf 的容器层
（`Repeated*`、`JsonSink`、`FieldName`、`Message`）整体去掉、改为按包生成 `ObjectList`/`FloatList`，
要让旧代码跑在它上面，等于自己重写一整套 quickbuf 容器 + JSON 层去适配新接口；
而两套生成代码同处 `us.hebi.quickbuf`，双轨并存也不可能。要逐字拷贝上游模型代码，
仍按第五节的对照表做**逐文件适配**（本轮 `LegacyModelImporter` 就是这样完成的）。

### 8.2 文件级对齐现状

以路径比对 `origin/dev/1.20`（958 个 java 文件）与本地（1091 个）：

- 298 个上游路径在本地没有同名文件，其中平台层占绝大多数
  （`client` 103、`network` 21、`mixin` 20、`capability` 10、`accessor` 4、`event` 2）；
- `model`/`format`/`geckolib3` 下按类名缺失 72 个，抽样核对多为**本地重命名或重写**而非漏移植
  （例：上游 `format/schema/model/views/SoundStreamView` ↔ 本地 `SoundStream`；
  上游 `model/catalog/snapshot/*` 在本地已重组为 `CatalogState` 等）。

### 8.3 仍然存在的真实分歧（需单独决策）

| 分歧 | 影响 | 为什么本轮不动 |
|---|---|---|
| manifest proto 字段号不同（本地 `Info.settings=2/metadata=3/properties=4`，上游 `properties=2/settings=3/metadata=4`；本地 `properties.hash_id`，上游 `properties.model_id`） | 两侧 manifest 字节不互通 | 改字段号会与本地内置模型数据、原生 struct_pb 侧同时失配，属于格式迁移而非代码移植 |
| 网络协议整体重组（上游 `network/protocol/v0/{handshake,asset_transfer,control,minecraft_state,player_state}`，本地仍在 `network/model_session.proto` 238 行） | 两侧网络层不兼容 | 需要 Java + 原生 + 协议语义同步改，属于 L5 级别 |

### 8.4 L3 迁移实验（分支 `l3-spike`，未合并）

为量化「真的迁移要付多少」，在分支 `l3-spike` 上做了一次完整实验（`dev/1.20` 未受影响）：

已完成且已验证：

| 步骤 | 结果 |
|---|---|
| 引入 patched 生成器 + 运行时（`libs/` 两个 jar） | ✅ |
| `gradle/schema.gradle` 改用 patched 插件 + `replace_package=^mixel=com.elfmcys.ysm.proto.mixel` | ✅ 生成 115 个文件 |
| 生成代码单独编译（patched 运行时 + fastutil 8.5.15） | ✅ 237 个 class，0 错误 |
| 机械改名（`*OuterClass`/`*Proto`/`*V0` 包装类 → 具体类，约 1300 处） | ✅ |
| 按编译错误定位自动改 `getX()`→`x()`、`newInstance()`→`newBuilder()`（约 820 处） | ✅ |

迁移前误差与当前误差（`javac -Xmaxerrs 100000`，仅 `src/main/java`）：

| 阶段 | 包不存在 | 找不到符号 | 其它 | 涉及文件 |
|---|---|---|---|---|
| 仅切换生成器/运行时 | 754 | 102 | 0 | 88 |
| 包装类改名后 | 28 | 718 | 0 | 88 |
| 自动方法改名两轮后 | 28 | 356 | 228 | 88 |

剩余误差的分类（结构性，需要逐个人工判断）：

| 类别 | 数量 | 说明 |
|---|---|---|
| proto 字节字段 `.length()` | 53 | patched 返回 `ByteBuffer`，应为 `.remaining()` |
| `RepeatedByte` | 21 | 缓冲区层（`ArrayBuffer`/`UniBuffer`/`ProtoUtil`）需要改成 `ByteBuffer` 语义 |
| `hasX()` | ~40 | proto3 非 `optional` 字段 patched 不生成 `hasX()`，要改成 `x() != null` |
| `mutableX()` | 6 | stock 的 `getMutableX()` 被自动改名误伤，要改成 builder 的 `setX(...)` |
| oneof 条目类型（`AnimationFilesEntry` 等） | 14 | patched 的 oneof 生成形式与 stock 不同 |
| 类型不匹配（`Builder` vs 消息） | 228 | 需要在赋值/传参处补 `.build()` |

结论：迁移**可行但体量大**——88 个文件、约 850 个初始误差，机械部分（改名、方法名）可脚本化，
剩余约 350 处需要逐处判断，其中缓冲区层（`RepeatedByte` → `ByteBuffer`）是唯一的真实改造点。
迁移不改动 wire 格式，因此可以用现有 56 个测试 + 内置模型索引校验做回归。







### 8.5 上游未合并提交审计（`origin/dev/1.20` 之外的 10 个提交）

`git log origin/dev/1.20 ^dev/1.20` 显示本地落后 10 个提交，逐个核对结果：

| 上游提交 | 内容 | 本地状态 |
|---|---|---|
| `74c53b58` | 同步文档 | 无代码，跳过 |
| `3e7b2f80` | 轮盘配置 UI 刷新方案 | ✅ 主实现已在（`refreshConfigValues()`，行号与上游一致）；❌ 两个 UI 测试未移植（上游用 1.20.1 Forge 屏幕 API，26.3 下要重写） |
| `d6bc33a6` | `Selection` 显式区分 default/fallback | ✅ 已在（`appliedPlayerModelHash` + `hasModel()` 守卫） |
| `e028ad3d` | 移除 AnimationSet 查重 | ✅ 已在（`flatten` 用 `LinkedHashMap`，重名后者覆盖、空名仍报错） |
| `d6f0eb71` | 修复 RenderContext 异常缓存 | ✅ 已在（`hasRenderableModel()`、`renderData.ctx = context`、ticker 改用新方法） |
| `80bbbdcf` | 同步 native 文档 | 无代码，跳过 |
| `2b4bed46` | README 贡献说明 | 无代码，跳过 |
| `97154784` | 合并 `dev/1.20_local` | 合并提交，内容已分散在各 `ab6eb99e` 移植里 |
| `fb25a938` | `GeoModel` identifier + `NativeBakedModel` uv | ✅ 已在（`identity()`、`CUBE_DATA_FLOAT_COUNT=133`、`QUAD_DATA_FLOAT_COUNT=18`、`BakedModelCache` 传 identity、集成测试已有） |
| `ab6eb99e` | L4 特性 | 部分落地，逐项见第七节 |

结论：**上游代码提交已全部落地**，剩余差异只有第八节 8.3 的两处格式/协议分歧，
以及 `3e7b2f80` 的两个 UI 测试（需要按 26.3 屏幕 API 重写，不是直接搬运）。
### 8.6 L3 第二轮实测（`l3-spike` 434687f7，结论：不建议合并）

在第一轮机械改名基础上，本轮继续核对 patched API 形态并再修一批：

patched 生成器的 API 与 stock 的差异（不是 bug，是设计）：

| 项 | stock (`*OuterClass`) | patched (`com.elfmcys.ysm.proto.mixel.*`) |
|---|---|---|
| message 字段 | `getInfo()`，可空 | `info()`，`@NotNull`（默认实例），只有 `optional` 字段才有 `hasX()` |
| 枚举 | `getLoop()` / `getLoopValue()` | `loop()` / `loopValue()` |
| 字节字段 | `RepeatedByte`（`.length()`/`.array()`） | `ByteBuffer`（`.remaining()`） |
| map 字段 | `repeated *Entry` 条目 + `getXxxList()` | `Object2ObjectMap<K,V>` |
| oneof | `getValueCase()` | `value_Case()` |
| 构造 | `newInstance()` + 可变 | `newBuilder()` … `build()`（不可变） |

误差收敛：612 块（修复 `length()` 53 处后）→ 599 块、69 个文件。剩余画像：

| 类别 | 数量 | 性质 |
|---|---|---|
| `cannot find symbol` | 343 | 逐处适配（map/oneof/hasX/builder） |
| `reference to T is ambiguous` | 51 | **本地域类与 proto 类同名冲突** |
| `package X does not exist` | 28 | 残留 import |
| `OptionalInt` → `int` | 11 | 本地 `java8_optional=true` 与上游生成策略不同 |
| `Builder` → 消息 | 14 | 调用点补 `.build()` |
| `byte[]` → `ByteBuffer` | 7 | 缓冲区层 |
| 其它 | ~145 | 网络协议、for-each 等 |

**为什么停在这里**：`reference to T is ambiguous` 无法脚本消除。本地有一批与上游同名的域类
（`Animation`、`GeoModel`、`Image`、`Manifest`、`Texture`、`UserFunc`），patched 生成器不再产出
`*OuterClass` 后缀后，两者必然在同一简单名下冲突。要消掉它只有两条路：

1. 把本地域类改名（波及远超 88 个文件，且会让本地源码与上游源码进一步分叉）；
2. 在每个使用点写全限定名（可读性差）。

再加上缓冲区层重写（`RepeatedByte` → `ByteBuffer`）与网络协议部分不可测，这次迁移的性价比不成立：
它不改 wire 格式、零功能收益，却要动 69 个仍报错的文件与一批核心类名。
**建议：`l3-spike` 仅作实验记录保留，不合并；对齐工作转向 8.3 的两处真实分歧。**
### 8.7 第三轮实测：整文件「照抄上游」也不是捷径（`l3-spike` f6d55df7）

本来以为剩下的活可以靠「本地文件基本是上游的移植版，直接照抄上游文件」来加速——实测否掉了这条捷径。

先做了两个纯 proto-API 差异的文件（`GeoBone` 19 行差、`GeoModel` 20 行差），照抄上游后正确：
上游用的是 patched API 的写法（`bone.nameNullOrBlank()`、`bone.rotate().size()`、`getFloat(i)`），
本地那份是 stock 写法（`hasName()`、`remaining()`、`get(i)`）。这类文件照抄确实更快。

但再看 `RenderTargetView`（46 行差）就不行了：

| 项 | 上游 | 本地 |
|---|---|---|
| 贴图描述符 | `PBRTextureSet`（顶层类） | `Texture.PBRTextureSet`（stock 外层类） |
| 读取定义 | `readDefinition(BooleanSupplier, …)` | `readDefinition(TaskContext, …) → CompletableFuture` |

也就是说本地在 26.3 移植时**自己重做了一批异步 API**（`TaskContext` + `CompletableFuture` 取代上游的
`BooleanSupplier` + 同步返回）。这类文件照抄上游会把本地的异步改造整个回退，接着所有调用方都要改回去。

于是迁移的真实成本 = proto-API 适配（约 600 处）**加上**保留本地已经重做的 API 形状
（`TaskContext`、`CatalogState` 等）。这不是「照抄几轮」能做到的，而是要把 26.3 移植时做过的重构再做一遍、
且方向相反。

**结论（三轮实测后）：不建议继续。** `l3-spike` 保留为实验记录，不合并。
### 8.8 第四轮实测：模型层不是「API 差异」，是「结构差异」

统计 69 个仍报错的文件后发现，报错最多的前 7 个里有 5 个**在上游根本不存在**：

| 文件 | 报错数 | 上游对应 |
|---|---|---|
| `format/parser/RawModelAssembler.java` | 43 | 有（264 行差异） |
| `client/model/internal/render/AnimationProtoMapper.java` | 38 | **无（本地独有）** |
| `network/forge/PlayerStateHandler.java` | 36 | 有 |
| `client/model/internal/render/ModelRenderTargetLoader.java` | 23 | **无（本地独有）** |
| `model/catalog/BuiltinModelMaterializer.java` | 19 | **无（本地独有）** |
| `client/model/internal/metadata/ManifestModelInfoMapper.java` | 19 | **无（本地独有）** |
| `client/model/internal/render/BakedModelCache.java` | — | **无（本地独有）** |

反方向同样成立：上游 `format/parser` 下有 4 个类在本地没有对应——
`CaptureData`、`CapturedModel`、`RawModelDiagnostic`、`SourcePrograms`，它们是上游的
「抓取流水线」；本地用 `RawCompileResult` + `ModelParser` 另一套结构代替。

也就是说本地模型层是**结构性重写**，不是「同一批文件换了 API 写法」。这解释了为什么
8.4–8.7 每推进一轮都会冒出新的一层差异：每修完 API 差异，底下露出来的是设计差异。

**对目标的影响**：目标的前提是「迁移后可以逐字拷贝上游模型代码」。但本地一半的模型层文件
（`AnimationProtoMapper`、`ModelRenderTargetLoader`、`BuiltinModelMaterializer`、
`ManifestModelInfoMapper`、`BakedModelCache` …）在上游没有对应物，没有「逐字拷贝」的对象；
而 `ModelFileView`/`RenderTargetView` 这类有对应的文件，本地又重做过异步 API（`TaskContext`）。

因此 L3 迁移无法在「保留 26.3 移植成果」的前提下完成，只能二选一：
要么接受回退本地结构（等于重做一遍 26.3 移植，且收益消失），要么维持现状。
这是范围决策，需要项目所有者拍板，不是继续排错的工程量问题。
## 9. 模型格式与协议对齐（wire 兼容，已落地）

上一阶段（第 8 节）得出的结论是「L3 codegen 迁移不值得做」。改为直接对齐**线格式**：
目标是让本仓库产出的模型容器能被上游 `origin/dev/1.20` 读取，反之亦然。

### 9.1 做法：模型格式 proto 以上游为准

`src/main/proto` 下**非 network** 的 24 个文件全部取自上游（13 个替换、1 个新增）：

- 新增 `common/program.proto`：上游的 `Program` 信封
  （`uint32 format = 1; oneof payload { bytes bytecode = 2; string source = 3; }`）；
- 替换 `manifest/{manifest,info/info,info/metadata,info/settings,info/properties,info/language_file,asset/common,asset/texture}.proto`
  与 `asset/model/data/{animation,animation_controller,geo_model}.proto`、`asset/strings/data/user_func.proto`、
  `baked/asset_manifest.proto`。

### 9.2 修掉的三类真实差异

| 类别 | 具体项 |
|---|---|
| **字段号** | `Info`：`properties = 2`、`settings = 3`、`metadata = 4`（本地曾是 4/2/3） |
| **字段名** | `Properties.model_id`（原 `hash_id`）、`Manifest.common_assets`（原 `common_behavior`）、`UserFunction.body`（原 `content`）、`ConfigForms.read_program/write_program`（原 `value`）、`BakedAssetManifest.container_id/input_hash`（原 `model_hash/definition_hash`） |
| **消息类型** | 动画/控制器的表达式从 `MolangValue{num\|str}` 换成 `ExpressionValue{num\|program}`；控制器 `transition.condition`、`state.on_entry/on_exit`、`AnimationReference.condition`、`ConfigForms` 读写式、`ConfigLabel.action_program` 全部改为 `common.Program`；`LanguageFile.entries` 改为 `map<string,string>`（wire 上与 `repeated StringPair` 完全等价） |

### 9.3 Java 侧适配

- 新增 `format/parser/SourcePrograms`：把 Molang 文本包进 `Program{source=…}`，
  并提供 `statements(...)`（多条语句按上游的 `;\n` 拼接）与 `split(...)`（反向拆分）；
- `AnimationBuilder`：`InstructionKeyFrame.programs` 装拼接后的语句；`ExpressionValue` 按 `num/program` 分支；
- `AnimationControllerBuilder`：按上游语义写 `AnimationReference`/`Transition`/`on_entry`/`on_exit`，
  空条件写成字面量 `true`，`blend_transition` 写成可选消息；
- `ModelInfoBuilder`：`ConfigForms` 依上游规则生成读写两个 program，
  `radio` 且表达式为空时读式写 `0`、写式写 `return;`，`labels` 改成 `ConfigLabel{name, action_program}`；
- `RawModelAssembler`：语言文件走 `map` 语义、`UserFunction.body` 包 `Program`；
- 读取侧 `AnimationProtoMapper`、`ManifestModelInfoMapper`、`ModelRenderTargetLoader`、
  `BuiltinModelMaterializer` 相应改读 program 信封（`SourcePrograms.text/split`）。

### 9.4 有意保留的本地扩展

`BakedAssetManifest` 保留本地字段 `descriptor_hash = 2`（上游没有 2 号字段）。
proto3 读者会跳过未知字段，因此保持 wire 兼容，同时不丢本地「描述符变化后让烘焙产物失效」的保护。

### 9.5 版本与缓存失效

格式变了，旧容器必须被拒绝而不是误读，因此统一提升：

| 常量 | 旧值 | 新值 |
|---|---|---|
| `AssetContainerConstant.CURRENT_VERSION` / `CURRENT_MINOR_VER` | `0.1.0-unstable` / 1 | `0.2.0-unstable` / 2 |
| `ModelFileConstant.CURRENT_VERSION` | `0.1.0-unstable` | `0.2.0-unstable` |
| `BakedAssetConstant.CURRENT_VERSION` | `0.1.0-unstable` | `0.2.0-unstable` |
| `BakedModelConstant.CURRENT_VERSION` | `0.2.0-unstable` | `0.3.0-unstable` |
| `ModelParser.PARSER_PROFILE_VERSION` | `1` | `2` |

### 9.6 验证

新增两个按字节断言线格式的测试（不依赖生成器的访问器，改号会直接失败）：

- `format/schema/model/ManifestWireLayoutTest`：`Manifest.info=3 → Info.properties=2 → Properties.model_id=1`
  的 tag 依次是 `0x1A / 0x12 / 0x0A`；
- `network/protocol/ProtocolWireLayoutTest`：协议 v0 与上游共享的 `EntityRef`、`ModelReference`
  字段号一致。

`gradlew build` 通过；内置模型在构建期用新 schema 重新生成成功。

最终态（本节所有改动提交后）：测试 **50 个、0 失败、3 跳过**（跳过项为缺外部 fixture 的
`SupportedAudioProbeTest`、`LegacySoundProjectionTest` 等），内置模型生成 27 个并通过材质化校验；
`build/proto-wire-audit.ps1` 报告 `model-format wire issues: 1`，就是 9.4 节那个有意保留的
`descriptor_hash` 扩展。

### 9.7 协议对齐现状

`network/protocol/v0` 与上游 `network` 的关系是**版本化演进**，不是改名：

| 消息 | 与上游 |
|---|---|
| `EntityRef`、`MolangVariable`、`StateWriteMode`、`ModelReference` | **wire 一致**（仅包名不同） |
| `ProjectileModelState`、`VehicleModelState` | **wire 一致** |
| `PlayerStateReport/Update` | 本地加了 `sequence`/`revision` 并重排字段号 |
| `AuthorizedModels` | 本地加了 `revision` 并重排字段号 |
| `model_session.proto`（上游 27 个消息） | 本地拆成 `handshake` + `network/model/*` + `asset_transfer` |

因此：模型**文件**已经互通；协议只有共享消息那一段互通，会话/目录/传输是新版本。
`ClientHello/ServerHello` 带 `protocol_version`，版本不一致的对端会在握手阶段被拒绝，
不会误解析。若要和 1.20.1 的 `model_session` 协议真正互通，需要回退整套目录/传输子系统，
那是另一个规模的项目，不在本次范围。
### 9.8 第二轮收尾：往返测试、缩略图/图标来源、握手校验

补三件事，把「对齐」从「schema 一样」推进到「两侧读写一致」：

1. **Program 信封往返测试**（`format/parser/ProgramEnvelopeTest`）
   - 动画：`blend_weight` 里是 `ExpressionValue{program}`，其 `source` 与写入的 Molang 文本一致；
     指令关键帧两条语句按上游规则拼成 `"v.a = 1;\nv.b = 2;\n"`；
     再把消息喂回 `AnimationProtoMapper`，读侧按 `;\n` 拆回 **2** 条语句、起始帧 5.0；
   - 控制器：`on_entry`/`on_exit` 为 `Program` 信封（两条 `on_entry` → `"v.x = 1;\nv.y = 2;\n"`），
     空条件写成字面量 `true`，`transition.condition` 保留原文；
     读侧拆回 2/1 条语句、动画引用条件非空；
   - 线格式：`State.on_entry` 仍是字段 4（tag `0x22`）。
2. **`icon_source` 补齐**（`RawModelAssembler`）：上游在写入原始图标/缩略图时会把
   `Info.icon_source` / `Info.thumbnail_source` 置为 `PREVIEW_SOURCE_RAW`，本地此前只设了缩略图，
   现在两者都设，产出与上游一致。
3. **握手校验确认**（读代码核对，无需改动）：`ProtocolVersion.CURRENT = "0.1.0-unstable"`，
   `HandshakeHandler` 第 73/144 行严格要求对端版本相等、第 89/160 行校验必需特性，
   不匹配的对端直接拒绝——与第 9.7 节的说法一致。

验证：`gradlew build` 通过；测试 50 个、0 失败、3 跳过（跳过项仍为缺外部 fixture）。
### 9.9 声音描述符：补上原来是 TODO 的 `writeSounds`

`RawModelAssembler.writeSounds` 一直是空实现（`// TODO` + 注释掉的代码），结果是：**Java 转换路径产出的模型
里 `common_assets.sounds` 永远为空**，而上游会为每个音频写一条描述符。上游读者（含本地 `CommonAssetView`、
`BuiltinModelMaterializer`、`LegacyModelImporter`）都靠这张表按名字找流，所以缺了它本地转换的模型等于没有声音。

已按上游实现补齐：

- 收集 `sounds/`（或清单里的 `soundPath` / `files.player.soundPath`）下的所有文件，用已有的
  `SupportedAudioProbe.inspect` 判定；`UNKNOWN` 与非 `playable` 的跳过；
- 同名文件报错（与上游一致的 `Duplicate raw sound name`）；
- 每个音频 `writer().addStream(data)` 拿到流号，写 `common.Sound{name, encoding, channels,
  sample_rate, samples, stream_id}`，再 `addSounds` 进 `common_assets`；
- `dryRun` 时用递增假流号，不写流。

字段语义与上游逐字段一致（`encoding` 取 `OGG_OPUS`/`OGG_VORBIS` 枚举名，`samples` 为帧数）。

**覆盖缺口**：没有音频 fixture，`SupportedAudioProbeTest` 因缺 `manifest.json`/样本仍跳过，因此
`writeSounds` 目前只有编译期与构建期（内置模型生成）保证，没有断言测试。想要真断言，需要一个
`src/test/resources/audio/` 契约样本包。

验证：`gradlew build` 通过；50 个测试 0 失败 3 跳过；内置模型生成 27 个、材质化校验通过。
### 9.10 容器版本号：有意与上游不同，属于本地缓存策略

对齐 proto 之后还剩一个「看起来对不上」的地方，需要说明清楚：

| 常量 | 上游 | 本地 | 读侧校验 |
| --- | --- | --- | --- |
| `AssetContainerConstant` | `0.1.0-unstable` / minor 1 | `0.2.0-unstable` / minor 2 | `AssetContainerReader` 要求 minor 相等 |
| `ModelFileConstant` | `0.1.0-unstable` | `0.2.0-unstable` | `ModelFileView` 要求版本相等 |
| `BakedAssetConstant` | `0.1.0-unstable` | `0.2.0-unstable` | `BakedAssetView` 要求版本相等 |
| `BakedModelConstant` | `0.2.0-unstable` | `0.3.0-unstable` | `BakedModelView` 要求版本相等 |

这些都是**本地缓存/中间产物**的版本戳，不是交换格式的一部分：玩家拿到的是源包（`.yml`/`.json`/`.geo`/
`.molang`），跨端交换的是源包与网络协议；`.mxc` 由本模组自己写自己读。

之所以必须抬高而不是照抄上游的 `0.1.0`：对齐前本地写的容器同样自称 `0.1.0-unstable`，但 `Info` 字段号不同
（`properties` 在 4 号位）。若照抄上游版本号，磁盘上那些**旧本地缓存**会通过版本校验，然后被按新 schema
误读。抬高版本让它们被明确拒绝并重烘焙，代价是上游产出的二进制容器也不能直接打开——这在实践中不构成
互通问题（见上：容器不对外交换），但需要知道。

如果将来确实要读上游容器，正确做法不是放宽版本比较，而是**先按结构判定布局**（例如 `Info.properties`
里是否有 32 字节 `model_id`），再决定用哪套编号解析；仅放宽版本号会引入误读风险。
### 9.11 声音描述符补测试，顺带发现一个坏内置音频

`SoundDescriptorTest`（新增，用仓库里自带的 ogg 作 fixture，不需要外部样本包）：

- `writesOneDescriptorPerPlayableFileAndSkipsEverythingElse`：临时目录里放一个真 ogg 和一个 `.txt`，
  断言只产出 1 条描述符、`name`/`encoding`/`channels`/`sample_rate`/`samples` 均来自探测结果、
  dry run 的流号为 1；
- `missingSoundDirectoryYieldsNoDescriptors`：没有 `sounds/` 目录时返回空表，转换不报错。

为此把 `writeSounds` 从 `private` 放宽到包内可见。

**附带发现**：把 `src/main/resources/assets/ysm` 下 55 个 ogg 全部过了一遍 `SupportedAudioProbe`，
**1 个不可播放**：`builtin/wine_fox/14_momo/sounds/fly_on.ogg`
（`CORRUPT_SUPPORTED`，诊断 `Opus granule precedes decoded packets`）。它会按上游规则被跳过，
不会让模型转换失败，但这个内置音效在游戏里不会有声音；要修得重新编码该资源（上游仓库里的同一文件
也是坏的）。其余 54 个均可播放，包括 0 帧占位的 `sounds/empty.ogg`。
### 9.12 协议字段号也拉齐（`PlayerState*` / `SelectModelRequest` / 星标快照）

模型格式对齐后，我又用脚本按「同名消息 + 字段号 + 字段名」逐条比对了本地 `network/protocol/v0` 与上游
`network/*.proto`，24 个同名消息里有 5 个编号对不上，其中 3 个是可以直接修的：

| 消息 | 之前 | 现在 |
| --- | --- | --- |
| `PlayerStateReport` | 本地 `sequence=1` 占位，把 `subject/mode/gameplay…` 整体挤到 2..7 | 共享字段回到上游编号（1..6），本地 `sequence` 挪到 **15** |
| `PlayerStateUpdate` | 本地 `revision=2`，共享字段被挤到 3..8 | 共享字段回到 1..7，本地 `revision` 挪到 **15** |
| `SelectModelRequest` | `ModelReference model=1; texture_id=2`（多包一层） | 上游的扁平 `oneof selection { bytes model_id=1; bool intrinsic_default=2; }` + `texture_id=3` |
| `StarredModelsSnapshot` | `revision=1; model_hashes=2` | `model_hashes=1`（上游编号）+ `revision=15` |
| `AuthorizedModelsSnapshot` | 同上（本地独有消息，为对称一起改） | `model_hashes=1; revision=15` |

`SelectModelRequest` 的 Java 侧同步改了两处：`ClientProtocolGateway.selectModel` 直接写扁平 oneof，
`ControlHandler.handleSelectModel` 读 `model_id`（要求 32 字节）或 `intrinsic_default`；`ModelReferenceCodec`
仍服务于状态同步里的 `ModelReference`，没有改动。

**协议版本号升到 `0.2.0-unstable`**（`ProtocolVersion.CURRENT`）。wire 变了就必须让旧对端在握手阶段被拒，
而不是按新布局误读——这正是 9.7 节说的 `HandshakeHandler` 的严格版本比较在起作用。

对齐后 24 个同名消息的差异只剩三类：

- **20 个完全一致**（`EntityRef`、`MolangVariable`、`ModelReference`、`GameplayState`、`AnimationState`、
  `RoamingState`、`ProjectileModelState`、`VehicleModelState`、`RouletteAnimationSelection`…）；
- **2 个只多一个 15 号本地字段**（`PlayerStateReport.sequence`、`PlayerStateUpdate.revision`），上游作为
  未知字段跳过；
- **`ServerHello` 是有意不同的**：本地是设计过的握手（`protocol_version` + 特性位 + 各类策略/限制），
  上游只有 `protocol_version` + `sync_roaming`。这一条不打算改——要改等于放弃版本协商和特性门控。

验证：`ProtocolWireLayoutTest` 扩到 6 个用例，逐个用「解码字段号」的方式锁住
`SelectModelRequest`（0x0A/0x10/0x1A）、`PlayerStateReport`/`Update`（1,2,3 + 15）与两个快照（1 + 15）；
`gradlew build` 通过，56 个测试 0 失败 3 跳过。
### 9.13 写入音频会改变模型哈希，顺手把 profile 版本推到 3

`RawModelSource.readFile` 每读一个文件都会把它喂给 `ModelHashCanonicalizer`，所以 9.9 节补上音频收集之后，
**带声音的模型其 `model_hash` 会变**（多出 `sound|...` 条目）——这本身是对的，因为上游也是这么算的，
但它会让旧的转换产物（按旧哈希命名的容器、星标/授权列表里的哈希）对不上。因此把
`ModelParser.PARSER_PROFILE_VERSION` 从 `2` 提到 `3`：`ConversionProfileInputs` 带着它参与
`ConversionProfileId`，缓存目录随之换新，旧产物不会被错误复用。

另外修正 §七 表里的一处判断：`RegisterRenderStateModifierEvent` 不是「本地没接」，而是**上游自己也没有发布点**
（对 `dev/1.20` 主源码全量 grep，除定义文件外无任何引用）。所以本地的状态与上游一致，该项由 🟡 改为 ✅。
## 10. 后续收尾（2026-11-29）

### 10.1 读上游容器：按结构判定布局（已落地，取代 9.10 的限制）

9.10 节留下的「上游产出的 `.mxc` 打不开」已经解决，做法不是放宽版本比较，而是**让内容自己证明布局**：

- 容器层（`AssetContainerConstant` / `AssetContainerReader` / `AssetContainerView`）：preamble、header、TLV 属性、
  chunk 表在 0.1.x 与 0.2.x 之间没有变化（常量逐项比对一致），因此 minor 版本接受区间
  `[MIN_READABLE_MINOR_VER=1, CURRENT_MINOR_VER=2]`，major/patch/qualifier 仍然严格相等，区间外照旧拒绝；
- 模型层（`ModelFileView`）：schema 版本等于当前 `0.2.0-unstable` 直接放行；等于上游 `0.1.0-unstable` 时，
  必须满足 `hasAlignedManifestLayout`——manifest 里 `Info.properties.model_id` 为 32 字节，且与容器属性
  `PROP_MODEL_ID` 完全一致。

为什么这样能区分「上游文件」和「对齐前的本地旧缓存」：两者都自称 `0.1.0-unstable`，但旧本地文件把
`Info.properties` 写在 4 号位，新读者在 2 号位读到的是别的消息（settings/metadata），解出来的 `model_id`
要么长度不对、要么与容器属性里的模型哈希对不上；而 `PROP_MODEL_ID` 是两代写入器都会从模型哈希写出的属性，
巧合相等的概率可以忽略。于是旧缓存依旧被明确拒绝（需要重新转换），上游文件正常打开。

测试：`UpstreamContainerCompatTest`（当前版本可读 / 上游版本+对齐 manifest 可读 / 旧布局抛
`UnsupportedEncodingException` / 哈希不匹配抛异常）与 `AssetContainerVersionTest`（minor 1、2 接受，
0、3、patch 不符、qualifier 不符均拒绝）。容器有完整性校验，直接改文件字节会被 `Container verification failed`
拒绝，所以 minor 版本的接受用单元测试而不是字节补丁验证。

验证：`gradlew build` 通过，62 个测试 0 失败 3 跳过。
### 10.2 `/ysm export`：上游同样禁用，不存在功能缺口

之前把「本地 export 被禁用」列为缺口是误判。证据（`origin/dev/1.20:src/main/java/com/elfmcys/ysm/command/sub/ExportCommand.java`）：

```java
private static int export(CommandContext<CommandSourceStack> context, String extra) {
    context.getSource().sendFailure(Component.literal("当前模型格式尚未稳定，禁止导出"));
//  var source = context.getSource();
//  var model = StringArgumentType.getString(context, MODEL_ID);
//  ModelExportService.export(model, extra) ...
```

上游的 `export` 命令体同样是直接失败，真正的导出调用（`ModelExportService.export(...)`）整段被注释；
参数 `model_id`/`extra` 的子命令也注释掉了。`ModelExporter`/`ModelExportService` 在上游只被**测试**引用
（`ModelExporterTest`、`ModelExportServiceTest` 等），生产路径没有活着的调用方。

所以本地 `ExportCommand.reject()` 回 `commands.yes_steve_model.export.unstable` 与上游行为一致，
不需要为了「对齐」去移植 `ModelExporter` 及其 `ManagedContainer`/`PreviewStore` 依赖——那属于超出上游的新功能。
若以后要开放导出，再按上游 `ModelExporter` 的思路做（重写 Info.export、按 offset 顺序搬运 chunk、原子提交）。

### 10.3 坏内置音频：不做二进制修补，改为显式告警

`builtin/wine_fox/14_momo/sounds/fly_on.ogg` 的结构（自写 Ogg 页解析器 dump）：

```
page 0 off=0   seq=0 type=02 granule=0     OpusHead  (19 字节)
page 1 off=47  seq=1 type=00 granule=0     OpusTags  (52 字节)
page 2 off=127 seq=2 type=04 granule=32439 单页 34 个 Opus 包，6399 字节，EOS
```

整段音频挤在一个 EOS 页里，末页 granule（32439）与 34 个包应解出的采样数对不上，探测器的结论是
`Opus granule precedes decoded packets`。要在容器层"修"就得按 Opus TOC 重算 granule，等于替这段音频
**编造时序**（还可能改变可听长度），没有编码器、也没有参考副本可校对——仓库里的 `YesSteveModel.zip`
只是 `build/resources/main` 的打包，内容同源同坏。系统里也没有 ffmpeg/opusenc/sox 可用。

因此选择安全的处理：**不改动资源本身**，但让被跳过的音频不再静默丢失。
`RawModelAssembler.writeSounds` 现在对两种情况各打一条 WARN：
`Skipping unrecognized file <dir>/<name>`（探测器不认识的文件）与
`Skipping unplayable audio <dir>/<name>: <诊断>`（认识但不可播放，比如这个文件）。
上游对应的做法是记录 `RawModelDiagnostic`（`UNKNOWN_AUDIO`/`INVALID_AUDIO`），本地没有诊断汇总通道，
用日志达到同样的「作者能发现」效果。

要真正恢复 `fly_on` 音效，需要用 opusenc/ffmpeg 重新编码该资源后替换（上游仓库里的同一文件也是坏的）。

### 10.4 会话/目录/传输协议：与上游互通在原理上就不成立，保留握手拒绝

`gradle.properties` 两侧对照：

| | 上游 `dev/1.20` | 本地 |
| --- | --- | --- |
| `mod_version` | `3.0-dev-forge+mc1.20.1` | `3.0-dev-fabric+mc26.3` |
| 加载器 | Forge/NeoForge | Fabric（`fabric_loader_version=0.19.5`） |

上游跑在 **MC 1.20.1 + Forge**，本地跑在 **MC 26.3 + Fabric**。两者不在同一个 Minecraft 协议世代，
1.20.1 的客户端根本连不上 26.3 的服务端（连 Vanilla 握手都过不了），所以「和上游 1.20.1 的
`model_session` 握手成功」没有可实现的对象——不是工作量大，是没有意义。为此回退本地的目录/传输子系统
只会白白丢掉 26.3 的移植成果。

对齐落在**线格式**层面（已完成，见 9.12）：24 个同名消息里 20 个字节级一致、2 个只多一个 15 号本地字段、
`ServerHello` 因版本协商/特性门控有意不同。运行时安全由 `HandshakeHandler` 保证：
`protocol_version` 不等于 `ProtocolVersion.CURRENT`（当前 `0.2.0-unstable`）或缺必需特性即拒绝，
不会按错误布局误解析对端数据。
### 10.5 会话层：`ServerHello` 补回上游 `sync_roaming = 2`，并列出消息映射

按「同 MC 版本下与上游格式一致」的要求，先把能直接对齐的字段补上：上游 `ServerHello` 是
`{string protocol_version = 1; bool sync_roaming = 2;}`，本地一直把 2 号位 `reserved`（预留兼容位），
现在改为 `bool sync_roaming = 2`，由 `HandshakeHandler.createServerHello` 写入
`!ServerConfig.LOW_BANDWIDTH_USAGE.get()`——与 `PlayerStateReportPolicy` 里是否请求 `ROAMING` 段是同一个条件，
所以该标志与实际漫游同步行为一致。`ProtocolWireLayoutTest` 新增用例锁住 1、2 号字段。

上游 `model_session.proto` 与本地协议的消息对应关系（同名或同语义）：

| 上游消息 | 本地对应 | 关系 |
| --- | --- | --- |
| `ServerHello{protocol_version, sync_roaming}` | `HandshakeV0.ServerHello` | **字段号一致**（1、2），本地扩展在 3、5、6、7、8、9 |
| `SessionResponse` / `SessionDecision` | 无 | 本地用版本/特性校验 + disconnect 表达拒绝，没有单独的接受/拒绝消息 |
| `SessionFullFragment` / `SessionDeltaFragment` | `ModelList` / `CatalogDelta` + `AssetFragment`（`TRANSFER_KIND_CATALOG_FULL/DELTA`） | 都是「全量/增量目录 + 分片」，但字段与分包单位不同 |
| `CatalogPublication` | `ModelEntry` | 语义对应（模型 id、层级路径、访问策略），本地另带 `descriptor_hash`、`container_preamble`、`schema_manifest` |
| `GrantCollectionOperation` | `AuthorizedModelsSnapshot` | 都是授权模型哈希集合，本地另带 `revision=15` |
| `PackPresentation` / `PackPresentationCollectionOperation` | `ModelPackEntry` / `CatalogDelta.packs` | 对应；本地多 `translations`、`access_policy` |
| `DefaultAnimation` / `DefaultAnimationCollectionOperation` | `HandshakeV0.AnimationName` + 默认动画协商（`DefaultAnimationNegotiation`） | 本地把默认动画放在握手契约里，没有独立的集合操作消息 |
| `MetadataPrefixRequest` / `MetadataPrefixFragment` | `ModelAssetManifest.container_preamble` / `schema_manifest` + `AssetFragment` | 对应「先拿容器前导与 manifest」 |
| `ModelChunkRequest` / `ChunkMember` / `ChunkFragment` | `AssetResourceRequest` / `ModelChunk` / `AssetFragment` | 对应「按 chunk 请求与分片下发」，本地带编码/对齐/哈希等更多元数据 |
| `PresentationPageRequest` / `PreviewFragment` / `IconFragment` / `PackCoverFragment` | `AssetSelector`（`model_preview`/`presentation`/`pack_cover`）+ `AssetFragment` | 上游按 slot 分页，本地按 selector 批量 |
| `ResourceTransferCancel` / `ResourceTransferFailure` | `ModelAssetBatchCancel` / `ModelAssetBatchFailure` | 对应，错误码集合不同 |
| `SelectModelRequest` | `ControlV0.SelectModelRequest` | **完全一致**（9.12 已对齐） |
| `SelectModelResult` | 无 | 本地用状态同步/授权快照体现选择结果，没有单独回执 |

结论：会话层的**共享字段编号已对齐**，但目录/传输的**消息集是重新设计的**（epoch/revision 增量目录、
selector 批量资源请求、zstd 分片）。要让这些消息也与上游逐字段一致，只能按上游消息集重写该子系统，
属于另立项目（见 10.4：跨 MC 版本本来也不存在可对讲的对端）。
## 11. Native 仓库同步（2026-11-29）

### 11.1 已合并上游并修通构建

`YesSteveModel-Native` 的 `dev` 已合并 `origin/dev` 的 7 个新提交（渲染器热路径、MSVC/win7 兼容、
建库单元测试、入口脚本 test/benchmark 等），合并提交 `2d4185b`，随后两个修复提交：

- `2425420`：`render.cc` 合并时多写的右括号（4 处）；`opus_decoder.cc` 里上游新增的
  `RestorePaused` 直接把 `&函数` 当作 `EntryRegistrar` 的 auto 非类型模板实参，MSVC 14.50 报 C2102，
  改为与 `YSM_JNI_ENTRY` 宏一致的 constexpr 函数指针间接形式；
- `6d782b7`：文档——升级依赖版本前必须删掉 `third-party/<name>/src` 暂存目录，否则
  `exports_sources` 会把旧源码带进缓存、补丁打在旧文件上（tracy 0.13.1→0.14.1 实测复现）。

17 个依赖按上游版本号升级，但保留本机可用的「archive 直链 + sha256」获取方式；
`bootstrap.cmd setup && bootstrap.cmd build native` 全量构建通过。

### 11.2 但新 dll 暂时没有替换进 Java 仓库

新构建出的 `ysm.dll` 在 Java 侧**初始化失败**：

```
[YSM Native/ERROR] [init.cc:23]: Failed to bind native function: Class not found: com/elfmcys/ysm/natives/...
java.lang.UnsatisfiedLinkError: unsupported JNI version 0xFFFFFFFF ...
```

原因是 `modules/java/src/entry.cc` 的 `BindEntry` **遇到找不到的类就立即返回失败**（没有跳过逻辑），
而上游这次给 native 增加了这些 Java 绑定类的注册项：

- `natives/storage/Native{BakeIndex,CacheCatalog,CacheRemote,Coordination,FileIdAllocator,PlayerData,StorageResult}`
- `natives/sound/AudioNormalizer`
- `natives/NativeCancellation`

这些类**上游 Java `dev/1.20` 里同样不存在**（该仓库也只有这一个远程分支），即上游 native 已经走在
上游 Java 前面。本地自然也没有，所以 `src/main/resources/META-INF/native/ysm.dll` 仍保留合并前构建的
版本（12140032 字节；该资源不入 git，恢复时是从旧构建缓存 `build/tmp/.cache/expanded/...` 里取回的）。
`gradlew build --rerun-tasks` 验证通过，native 正常初始化（`Simd type: AVX2`），63 个测试 0 失败。

要启用新 dll，只有两条路：为上述类补齐 Java 绑定（上游 dev/1.20 没有可参照的实现，需要自行编写），
或在 native 构建里裁掉这些没有 Java 对应类的模块。这属于后续工作，不在本次同步范围内。
### 11.3 启用新 dll 的进一步结论（同日补充）

尝试过「补声明 / 整体移植 natives 包」两条路，结论是需要一次更大的 Java 侧同步，而不是补几个类：

1. **上游 Java 有两个来源**：本地 `origin` 是 fork `ProjectRedFeather/YesSteveModel`（`dev/1.20` = `74c53b58`），
   官方 `YesSteveModel/YesSteveModel` 的 `dev/1.20` 已到 **`3ec70681`**。之前所有「上游没有这些类」的判断
   都是基于 fork；官方分支里 `natives/storage/Native*`、`natives/sound/AudioNormalizer` 等**都已存在**，
   另有 `CacheStorageTypes`/`StorageResult`/`StorageProbe` 等配套类。已把官方仓库加为 `upstream` 远程。
2. **新 native 不只是新增入口**：描述符逐项比对（`build/debug-signatures.ps1` 的思路）发现 6 个已有 API 变了：
   `NativeHeapBuffer.nAlloc`（`(II)J` → `(II)Ljava/nio/ByteBuffer;`）、`NativeRenderer.nRender`
   （参数表整体变为 `([IJIJJIJIJJ)I`）、`Zstd.nZstd`（参数变为 `J[BIII`）、`NativeBakedModel.nBake`
   （返回 `ByteBuffer` → `long`）、`OpusDecoder.nFeed`（返回 `boolean` → `int`）、
   `NativeLegacyImporter.nImport`（返回外层类 → `NativeLegacyImportResult$Output`）。
   这些都要连调用点一起改，光补声明无法让 `RegisterNatives` 通过。
3. **整体移植 `natives/` 包不可行**：直接 `git checkout upstream/dev/1.20 -- .../natives` 后编译出现约 100 个
   缺失符号——它还依赖上游更新的 proto/util/geckolib 层。要启用新 dll，得按官方上游同步这些层，
   属于一次独立的大版本升级，而不是「补 Java 绑定类」。

因此当前状态保持：**Java 侧继续用合并前构建的 dll（12140032 字节），`gradlew build --rerun-tasks` 全绿
（63 测试 0 失败，native 正常初始化 `Simd type: AVX2`）**；native 源码则已完成上游同步并能独立构建。
若之后要启用新 native，应以官方 `upstream/dev/1.20`（`3ec70681`）为基准做 Java 侧分层同步，
第一步就是 `natives/buffer`、`natives/render`、`natives/compress`（Zstd）、`natives/legacy`、`natives/sound`
这几个包及其调用点。
### 11.4 新 dll 已启用（`4008d6d6`，分支 `native/layered-sync` 已合回）

11.3 里判断「需要一次大版本分层同步」，实际落地时采用了**保留本地架构、逐点适配新 ABI**的做法，
没有照搬上游新的 buffer/storage 架构。提交 `4008d6d6` 后，合并上游构建的 `ysm.dll` 在 Java 侧
`JNI_OnLoad → BindEntry → RegisterNatives` 全部通过，`gradlew build --rerun-tasks` 全绿（63 测试 0 失败）。

适配清单（除 11.3 列的 6 处签名外，还补了一处运行期配置变化）：

| 位置 | 变化 | 本地适配 |
| --- | --- | --- |
| `NativeHeapBuffer.nAlloc` | 裸指针 → 直接 `ByteBuffer` | 从返回缓冲区取地址，生命周期仍走 `memByteBuffer` + `nFree` |
| `OpusDecoder.nFeed` | `boolean` → `int`（消费字节数） | 以 `< 0` 判定拒绝 |
| `NativeBakedModel.nBake` | 序列化 `ByteBuffer` → native 模型句柄 | `nBake` 取句柄后用 `nSerialize` 取字节（所有权同样移交），`BakeResult` 契约不变 |
| `NativeLegacyImporter.nImport` | 外层结果类 → `$Output` | 新增 `Output` record，调用点包装回外层类型 |
| `NativeRenderer.nRender` | 参数表变为 `([IJIJJIJIJJ)I` | 统一 `fallback = null` + `vertexAddress`/`byteCapacity` 宿主预留区间，补 `vertexCount`，`color` 为 `int`，按 `RenderResult.kSuccess = 1` 判定 |
| `NativeRuntime` 运行期配置 | 版本字段被移除 | Java 配置只打包低 3 位 `log_level`；native 配置只读 bit0/bit1 |
| `Zstd.nZstd` | 无变化（此前为比对脚本误报） | 不改 |

另按 `BindEntry` 的强制要求补齐了 9 个新绑定类与 6 个已有类上的上游新增方法声明，
并同步更新两个锁定旧 API 的契约测试（`NativeRuntimeTest`、`NativeLegacyImporterTest`）。