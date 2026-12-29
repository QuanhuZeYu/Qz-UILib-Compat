# UILib 可选 Mod 兼容规格

## 目标与边界

Qz-UILib-Compat 是独立 MIT Forge 1.7.10 Mod，modId 为 `qz_uilib_compat`，输出 Java8 字节码。单向消费 UILib 正式 Maven 产物与明确发布的 Minecraft development 接口 Jar，不读取相邻生产源码。主仓只持有原版宿主及中性 SPI；Angelica/Iris、lwjgl3ify/RFB 和 AE2 接入归本仓。按 Minecraft、Mod 和必要 ABI 分包，一个发行 Jar 内按 class 资源与方法 descriptor 选择适配；目标缺席时不加载其实现或应用其 Mixin。

## 职责与行为

正式发行宿主的 FML 依赖下界取实际消费的宿主版本。Git 开发坐标保留宿主必需关系，提交距离与哈希不参与兼容判断。Core 与宿主分文件安装，客户端装入 Iris 提供者时核对实际加载的顶点颜色接口。专服和未安装 Iris 的客户端不加载该提供者。

Compat 随包的 LWJGL3 绑定与宿主的 gl-renderer 必须配套。当前开发基线与 UILib beta7 的绑定都实现了 `GlImageResources.MipmapDriver`，beta6 正式版渲染库没有该接口。跨 GTNH 版本复用同一套 UILib 与 Compat 时，保持这些依赖一致。

UILib scene、信号、PaintPlan、字体、资源与 GPU backend 继续拥有呈现权威。兼容层仅提供有效宿主状态、外部 program/vertex ABI、原生事件事实及提交屏障，不复制渲染体系、不删除功能。中性 SPI 缺席时使用原版即时路径；已检测到的外部 ABI 不匹配须明确诊断。

Angelica 按字体与绘制入口分别选择适配。旧实例批次沿宿主即时绘制，读取 GLSM 的矩阵、当前颜色、法线和光照贴图。缺少可重绑 pass 的旧 Iris 由 UILib 绘制字体并恢复原程序。具有 segment 的字体按 pipeline helper 返回值选择精确 Mixin。2.2.19 已返回 void，仍使用静态 draw、VAO 和亮度，后续宿主从当前 GLContextState 读取。

Angelica 实际选中 SDL GPU 时，回放前通过 GLSM 读取当前颜色写入掩码、背面模板和多边形偏移，结束后恢复进入态。宿主缺少同帧写入保护时，每批顶点使用独立存储。OpenGL 沿用标准绑定，字体替换和私用字符映射仍由用户配置决定。

宿主提供逻辑显示列表时，录制 PaintPlan 与其源租约，回放时读取当前有效矩阵并申请当前字形资源。COMPILE_AND_EXECUTE 同时执行一次。暂停只有取得非 null recorder 才拥有恢复权，finally 归还该 recorder。普通回放不得 resume(null)。

AE2 monitor 的显示列表随字体替代开关及既有 FontTextService 排版代际变化重新生成。提供 DisplayListManager 的 Angelica 保留逻辑列表。仅有原生列表且字体替换开启时，跳过 glNewList/glEndList，逐帧执行原 AE2 绘制体，关闭后重建原生列表。保持存储、转换、吞吐监控的数量更新与六向放置，不固化 GPU 句柄或镜头矩阵。对应缺陷见 QuanhuZeYu/Qz-UILib#69。

GTNH 私用显示字符沿宿主中性 `textMapping()` 快照和共同格式解析映射到 Unicode 字符，统一完成测量、裁剪、换行与绘制；不修改业务原文，Compat 不添加字体资源、候选或字体引擎。映射完整覆盖 U+E000—U+E020 的三十三项：原二十项保持 GregTech `CustomGlyphs`（629e4105）通过 GTNHLib `GlyphReplacements`（d6dbd833）实际登记的对应关系，其中 ALEPH 对应 U+05D0；其余十三项采用 issue #53 中用户从对比图选定的相似显示替代。GALAXY 的 U+058D 仅为形似替代；问号使用 U+FE56，不宣称等价下标，不额外缩小或下移；硫黄使用普通炼金硫黄 U+1F70D。范围外字符保持原值。所需字形继续由 Core 的公开随包字体候选及同一 FT/HB 管线提供，不依赖系统字体补齐。

独立配置 `config/qz_uilib_compat.yaml` 使用 Core YAML 配置合同，仅声明布尔项 `gtnh.mapPrivateCharacters`，默认 true，首次启动生成。配置在 preInit 读取；编辑后 F3T 或重启生效。F3T 复用宿主既有资源 owner 通知 `resourcesReloaded()`，在捕获新字体代之前重新读取并发布稳定 ON/OFF 映射实例，后续字体发布沿既有代际使 AE2 等布局缓存失效。不新增页面、监听线程或文件轮询；热路径仅取快照。配置错误明确上抛、不覆盖文件或发布默认值；上次成功快照在错误时保持不变。共同加载入口无 Minecraft 客户端类依赖。

## 验证与安装

以下旧版组合共用同一份生产 JAR，验收需进入完整游戏。lwjgl3ify 2 由游戏输入队列递交按键、字符和指针，lwjgl3ify 3 采用 SDL 事件循环。

| GTNH | Angelica | 字体和物品状态 |
| --- | --- | --- |
| 2.6.0、2.6.1 | 1.0.0 alpha 40、50 | 即时字体，驱动固定管线 |
| 2.7.0 beta 4、2.7.0 至 2.7.4 | 1.0.0 beta 20、25、27、28、29 | 即时字体，驱动固定管线 |
| 2.8.0 至 2.8.4 | 1.0.0 beta 57、62、66b | 即时字体，驱动固定管线 |
| 2.9.0 beta 1、beta 2 | 2.1.32、2.1.50 | 即时字体和逻辑列表，静态模拟管线 |
| 2.9.0 RC 1 | 2.2.19 | 延期字体和逻辑列表，静态绘制入口 |

完整 build 检查 Java8 输出、产物边界、可选组件缺席路径、实际发行 Jar 的 descriptor、UniMixins 选择与显示列表暂停所有权。每组均验证同一个 Compat 构建。

| GTNH | Angelica | AE2 rv3-beta 版本 |
| --- | --- | --- |
| 2.9.0 beta 3 | 2.2.10 | 1050-GTNH |
| 2.9.0 RC 2 | 2.2.28 | 1080-GTNH |
| 2.9.0 | 2.2.43 | 1095-GTNH |
| 2.9.1、2.9.2 | 2.2.46 | 1104-GTNH |
| 2.9.3 | 2.2.53 | 1104-GTNH |

无窗口 SDL 验证保留原有 lwjgl3ify 3.0.31 宿主，另用 2.9.1 至 2.9.3 共用的 lwjgl3ify 3.1.0 及其 forgePatches 验证 RFB 插桩和输入顺序。

独立 Iris 像素场景使用 Angelica 2.2.10、2.2.28、2.2.43。2.2.46 和 2.2.53 的 Pass 在绑定时选择着色器变体，像素回放由完整游戏宿主验证。

默认从公开 Maven 坐标解析。`-PcompatPrismRoot` 选用整组实例，共用组件可从其中任一对应实例取得。启动器依赖 forgePatches 仍从 Maven 解析。`-P<ABI配置名>Jar=<文件>` 可单独指定输入，优先于两者。

安装输出 `build/install-manifest.json`，schemaVersion=1、host=legacy，列出精确文件和 Maven 依赖身份及 SHA256。安装必须显式选择目标实例。实机验收覆盖六向监控、移动和旋转镜头、数量变化、冷字形、开关来回切换与重进服。编译和 ABI 检查不外推为实机成功。
