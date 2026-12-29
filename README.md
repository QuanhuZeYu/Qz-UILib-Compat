# Qz-UILib Compat

让 Forge 1.7.10 上的 UILib 与 GTNH 的渲染、输入和字体组件一起工作。**使用 GTNH 或通过 lwjgl3ify / RFB 运行 LWJGL3 时，请同时安装 UILib 和 Compat。** 其他 Minecraft 版本不使用此包。

## 选择配套版本

**GTNH 2.6.0 至 2.9.3 共用同一份 Compat JAR。** 新装或升级请用第一行。Compat 1.0.0-beta6 要求 UILib 的 Minecraft 主模组至少为 5.0.0-beta9。

| 使用场景 | UILib 完整包 | Compat |
| --- | --- | --- |
| GTNH 2.6.0 至 2.9.3 通用版 | [5.0.0-beta9 · Forge 1.7.10 ZIP](https://github.com/QuanhuZeYu/Qz-UILib/releases/download/5.0.0-beta9/qz-uilib-minecraft-5.0.0-beta9-1.7.10.zip) | [下载 1.0.0-beta6 JAR](https://github.com/QuanhuZeYu/Qz-UILib-Compat/releases/download/1.0.0-beta6/qz_uilib_compat-1.0.0-beta6.jar) |
| 保留 UILib beta8 的旧组合 | [5.0.0-beta8 · Forge 1.7.10 ZIP](https://github.com/QuanhuZeYu/Qz-UILib/releases/download/5.0.0-beta8/qz-uilib-minecraft-5.0.0-beta8-1.7.10.zip) | [下载 1.0.0-beta5 JAR](https://github.com/QuanhuZeYu/Qz-UILib-Compat/releases/download/1.0.0-beta5/qz_uilib_compat-1.0.0-beta5.jar) |
| GTNH 2.9.0 正式版，保留 UILib beta7 的旧组合 | [5.0.0-beta7 · Forge 1.7.10 ZIP](https://github.com/QuanhuZeYu/Qz-UILib/releases/download/5.0.0-beta7/qz-uilib-minecraft-5.0.0-beta7-1.7.10.zip) | [下载 1.0.0-beta4 JAR](https://github.com/QuanhuZeYu/Qz-UILib-Compat/releases/download/1.0.0-beta4/qz_uilib_compat-1.0.0-beta4.jar) |
| GTNH 2.9.0 正式版，保留 UILib beta5 的旧组合 | [5.0.0-beta5 · Forge 1.7.10 ZIP](https://github.com/QuanhuZeYu/Qz-UILib/releases/download/5.0.0-beta5/qz-uilib-minecraft-5.0.0-beta5-1.7.10.zip) | [下载 1.0.0-beta3 JAR](https://github.com/QuanhuZeYu/Qz-UILib-Compat/releases/download/1.0.0-beta3/qz_uilib_compat-1.0.0-beta3.jar) |

保留 UILib beta6 时沿用 Compat beta4。其他旧组合见 [GTNH 版本搭配表](https://github.com/QuanhuZeYu/Qz-GTNH#uilib-怎么搭配)。

## 安装

1. 关闭游戏，移出旧版 UILib、Core、字体适配库和 Compat，保留配置文件。
2. 解压 UILib 完整包，把里面的 **全部 JAR** 和单独下载的 **Compat JAR** 放进实例的 `mods`。同名组件也要一起替换。
3. GTNH 保留整合包自带的一份 UniMixins。自行组装 Forge 1.7.10 环境时可安装 [UniMixins 0.3.1](https://github.com/LegacyModdingMC/UniMixins/releases/tag/0.3.1) 的 `+unimixins-all` 包。

UILib 5.0.0-beta9 完整包使用 Core 5.0.0-beta7 和 Platform 5.0.0-beta8。若日志提示 `Quad.colorChannel` 或 `MipmapDriver` 缺失，请先检查是否混用了旧组件。

## 适配内容

通用版覆盖 GTNH 2.6.0、2.6.1、2.7.0 至 2.7.4、2.8.0 至 2.8.4 和 2.9.0 至 2.9.3。另支持 2.7.0 beta 4、2.9.0 beta 1 至 3 和 RC 1、RC 2。

- **Angelica / Iris** 按版本选择字体绘制和显示列表回放方式。
- **Angelica SDL GPU** 支持在 Vulkan 和 D3D12 下继续使用 UILib 字体。曾为解决缺字关闭 `replaceVanillaFont` 或 `mapPrivateCharacters` 时，升级后可重新开启并重启游戏。
- **lwjgl3ify / RFB** 沿用 UILib 的缩略图过滤和文字渲染设置。有 SDL 事件循环时启用增强输入，早期 GLFW 版本保留游戏的键鼠和文本输入。
- **AE2** 在字体设置变化后更新监控面板的显示缓存。
- **GTNH** 默认将私用字符映射为 Unicode 显示。可在 `config/qz_uilib_compat.yaml` 把 `gtnh.mapPrivateCharacters` 设为 `false` 关闭映射。修改后按 F3+T 或重启游戏生效。

仅启用已安装模组的适配，无需为了 Compat 额外安装 Angelica、Iris 或 AE2。

<details>
<summary>从源码构建与验证</summary>

按 [gradle.properties](gradle.properties) 中的版本准备 Core、Platform 和 Minecraft 的 Maven ZIP，再构建 Compat。

```text
python tools/prepare-upstreams.py
./gradlew build
```

已有包含上述依赖的 Maven 仓库时，直接运行 `./gradlew build -PuilibRepository=<URI>`。接入 Compat 可下载 [Maven 开发包](https://github.com/QuanhuZeYu/Qz-UILib-Compat/releases/download/1.0.0-beta6/qz-uilib-compat-1.0.0-beta6-maven.zip)，坐标为 `club.heiqi.uilib:qz_uilib_compat:1.0.0-beta6`。

`build` 会检查实际模组接口和 SDL 输入。可用 `-PcompatPrismRoot=<Prism 根目录>` 指定本机整合包，输入来源及摘要见 `build/reports/abi-inputs.json`。

`deviceCheck` 检查字形像素和 lwjgl3ify 3.0.31 窗口输入。`irisPassTargetScenario` 检查 Angelica 2.2.10、2.2.28、2.2.43 的绘制目标。GTNH 2.9.1 至 2.9.3 的 Iris 绘制与窗口输入请在完整整合包中验证。

[兼容规格](specs/2026-10-21-compat-spec.md) · [生产构建与安装清单](build.gradle) · [ABI 与设备验证](gradle/verification.gradle)

</details>

## 许可

自有代码采用 [MIT](LICENSE)。随附组件的[第三方通知](https://github.com/QuanhuZeYu/Qz-UILib-Platform/blob/5.0.0-beta8/THIRD-PARTY-NOTICES.md) 保留原有许可。
