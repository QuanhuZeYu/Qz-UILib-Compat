# Qz-UILib Compat

让 Forge 1.7.10 上的 UILib 与 GTNH 的渲染、输入和字体组件一起工作。**使用 GTNH 或通过 lwjgl3ify / RFB 运行 LWJGL3 时，请同时安装 UILib 和 Compat。** 其他 Minecraft 版本不使用此包。

## 选择配套版本

正式下载按[GTNH 版本搭配表](https://github.com/QuanhuZeYu/Qz-GTNH#uilib-怎么搭配)选择，升级时按同一行配对。保留 UILib beta6 时请使用正式版 Compat beta4，当前源码默认构建的 LWJGL3 绑定需要新版渲染库。

| 使用场景 | UILib 完整包 | Compat |
| --- | --- | --- |
| GTNH 2.9.0 正式版，使用[建筑师 0.1.0-beta3](https://github.com/QuanhuZeYu/Qz-GTNH#建筑师) | [5.0.0-beta7 · Forge 1.7.10 ZIP](https://github.com/QuanhuZeYu/Qz-UILib/releases/download/5.0.0-beta7/qz-uilib-minecraft-5.0.0-beta7-1.7.10.zip) | [下载 1.0.0-beta4 JAR](https://github.com/QuanhuZeYu/Qz-UILib-Compat/releases/download/1.0.0-beta4/qz_uilib_compat-1.0.0-beta4.jar) |
| GTNH 2.9.0 正式版，保留 UILib beta5 的旧组合 | [5.0.0-beta5 · Forge 1.7.10 ZIP](https://github.com/QuanhuZeYu/Qz-UILib/releases/download/5.0.0-beta5/qz-uilib-minecraft-5.0.0-beta5-1.7.10.zip) | [下载 1.0.0-beta3 JAR](https://github.com/QuanhuZeYu/Qz-UILib-Compat/releases/download/1.0.0-beta3/qz_uilib_compat-1.0.0-beta3.jar) |

若日志提示 `Quad.colorChannel` 缺失，请一并替换 ZIP 中同名的 Core 和字体适配库。

## 安装

1. 关闭游戏，移出旧版 UILib 组件和旧的 `qz_uilib_compat`。
2. 将同一版 UILib ZIP 内的所有 JAR 和配套的 Compat JAR 放进实例的 `mods`。
3. 保留整合包自带的 UniMixins，只需一份。GTNH 2.9.0 的配套版本为 [0.3.1](https://github.com/LegacyModdingMC/UniMixins/releases/tag/0.3.1)。

## 适配内容

开发版用同一个 Compat JAR 适配 GTNH 2.6.0、2.6.1、2.7.0 至 2.7.4、2.8.0 至 2.8.4 和 2.9.0 至 2.9.3。另支持 2.7.0 beta 4 和 2.9.0 的 beta、RC。请一起使用配套的 UILib。

- **Angelica / Iris**：处理字体绘制顺序与显示列表回放。
- **lwjgl3ify / RFB**：有 SDL 事件循环时启用增强输入，早期 GLFW 版本保留游戏的键鼠和文本输入。
- **AE2**：更新监控面板字体与缓存。
- **GTNH**：将私用字符映射为 Unicode，交给 UILib 绘制。映射默认开启；修改 `config/qz_uilib_compat.yaml` 中的 `gtnh.mapPrivateCharacters` 后按 F3+T 或重启生效。

仅启用已安装模组的适配，无需为了 Compat 额外安装 Angelica、Iris 或 AE2。

<details>
<summary>从源码构建与验证</summary>

开发分支的上游版本见 [gradle.properties](gradle.properties)。已有对应的本地 Maven 仓库时，直接把下方 `<URI>` 换成仓库地址。独立检出时可先运行第一条命令，用它输出的 `QZ_BASELINE_REPOSITORY` 作为 `<URI>`。

```text
node tools/uilib-baseline.mjs --repository build/ci/baseline
./gradlew build -PuilibRepository=<URI>
```

`build` 会检查实际模组接口和 SDL 输入。可用 `-PcompatPrismRoot=<Prism 根目录>` 指定本机整合包，输入来源及摘要见 `build/reports/abi-inputs.json`。

`deviceCheck` 检查字形像素和 lwjgl3ify 3.0.31 窗口输入。`irisPassTargetScenario` 检查 Angelica 2.2.10、2.2.28、2.2.43 的绘制目标。GTNH 2.9.1 至 2.9.3 的 Iris 绘制与窗口输入请在完整整合包中验证。

[兼容规格](specs/2026-10-21-compat-spec.md) · [生产构建与安装清单](build.gradle) · [ABI 与设备验证](gradle/verification.gradle)

</details>

## 许可

自有代码采用 [MIT](LICENSE)；随附组件的[第三方通知](https://github.com/QuanhuZeYu/Qz-UILib-Platform/blob/5.0.0-beta6/THIRD-PARTY-NOTICES.md) 保留原有许可。
