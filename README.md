# Qz-UILib-Compat

Forge 1.7.10 的可选兼容 Mod，**1.0.0-beta3** 配套 **Qz-UILib 5.0.0-beta5**。

## 安装

1. 安装 [Qz-UILib Minecraft 5.0.0-beta5](https://github.com/QuanhuZeYu/Qz-UILib/releases/tag/5.0.0-beta5) 的 Forge 1.7.10 完整安装包。
2. 安装 [UniMixins 0.3.1](https://github.com/LegacyModdingMC/UniMixins/releases/tag/0.3.1) 的 `+unimixins-all-1.7.10-0.3.1.jar`；整合包已提供时保留一份。
3. 将本版本的 [兼容包](https://github.com/QuanhuZeYu/Qz-UILib-Compat/releases/download/1.0.0-beta3/qz_uilib_compat-1.0.0-beta3.jar) 放入实例的 `mods`，移除旧版 Compat。

Angelica、lwjgl3ify/RFB 和 AE2 均按需使用；只有已安装的目标 Mod 才启用相应适配。

## 适配内容

- Angelica/Iris：字体提交顺序与显示列表回放。
- lwjgl3ify/RFB：增强输入与 LWJGL3 接入。
- AE2：监控面板的字体与缓存更新。
- GTNH：私用字符映射到 Unicode，沿用 UILib 字体渲染。

GTNH 映射默认开启；在 `config/qz_uilib_compat.yaml` 中设置 `gtnh.mapPrivateCharacters`，按 F3+T 或重启生效。

## 开发接入

开发分支锁定的上游版本见 [gradle.properties](gradle.properties)。已有对应 Maven 目录时直接传 `-PuilibRepository=<URI>`；独立检出时按锁定提交准备依赖，再将下方 `<URI>` 换成输出的 `QZ_BASELINE_REPOSITORY`：

```text
node tools/uilib-baseline.mjs --repository build/ci/baseline
./gradlew build -PuilibRepository=<URI>
```

`build` 会检查真实模组接口和 SDL 输入。加 `-PcompatPrismRoot=<Prism 根目录>` 可读取本机整合包，来源和哈希见 `build/reports/abi-inputs.json`。需要验证实际窗口和字形像素时，运行 `./gradlew deviceCheck -PuilibRepository=<URI>`。

[兼容规格](specs/2026-10-21-compat-spec.md) · [生产构建与安装清单](build.gradle) · [ABI 与设备验证](gradle/verification.gradle)

## 许可

自有代码采用 [MIT](LICENSE)；随附组件的[第三方通知](https://github.com/QuanhuZeYu/Qz-UILib-Platform/blob/5.0.0-beta5/THIRD-PARTY-NOTICES.md) 保留原有许可。
