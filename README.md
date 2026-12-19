# ExtendedAE_Plus_Supergiant

本分支适用于 Minecraft 1.12.2、Outlands 0.14.0 和 AE2 Supergiant 1.2.5。原版功能说明仅供参考，本分支不包含超级装配矩阵。

ExtendedAE Plus 是一个面向 Applied Energistics 2 与 ExtendedAE 的功能增强附属模组，专注于样板（Pattern）相关的效率与易用性提升。

## Outlands 构建

使用 JDK 25 和项目自带的 Gradle Wrapper。首次生成 Minecraft 开发环境还需要 JDK 8，可通过 `JAVA_HOME_8` 指定。在 `libs/` 放入以下依赖，也可以通过 `-PmodsDir=路径` 指定目录。

- `AppliedEnergistics2-Supergiant-1.2.5.jar`
- `HadEnoughItems_1.12.2-4.38.1.jar`
- `TheOneProbe-CE-1.12-1.4.1.jar`
- `mousetweaks-1.12.2-3.2.1.jar`

运行 `./gradlew build` 后，从 `build/libs/` 选择 `ExtendedAE_Plus_Outlands-1.0.1.jar`。保留原有模组 ID `extendedae_plus`，请勿与 Supergiant 分支的同名模组同时安装。

## 功能简介

- **处理样板数量缩放**
  - 一键倍增/除法
  - 仅作用于处理样板；自动跳过合成样板

- **样板终端界面增强**
  - 在样板供应器/访问终端界面增加倍增、切换等按钮与交互
  - 支持快速隐藏/显示样板槽位

- **样板上传到供应器**
  - 在终端内直接将样板上传至指定样板供应器

- **无线终端兼容**
  - 兼容 ExtendedAE 的无线样板访问终端
  - 兼容 AE2WTLib 提供的通用无线终端
---
如需更详细的开发/构建与排错说明，可在仓库提交 Issue 讨论。
---

[![QQ群](https://img.shields.io/badge/QQ群-1051490623-brightgreen?style=for-the-badge&logo=tencent-qq)](https://qm.qq.com/cgi-bin/qm/qr?k=8GZaFv9ZTz3X9lWZPtqBBG6kY6nLwV3Z&jump_from=webapi) **← 请暂时添加 QQ 群下载使用**



## 许可证

本项目源代码依据 GNU Lesser General Public License v3.0 or later（LGPL-3.0-or-later）发布，详见 [LICENSE](LICENSE)。

项目自有资源文件采用 All Rights Reserved（ARR，保留所有权利），涵盖 `src/main/resources/` 和 `src/generated/resources/` 中的手写及生成资源。详见 [LICENSE-RESOURCES](LICENSE-RESOURCES)。

源代码许可要点：
- 允许以闭源方式链接/使用本库；
- 对本库的修改需继续以 LGPL-3.0 公开源码；
- 以 jar 形式分发通常已满足“可重新链接”的要求。

## 第三方声明（节选）

本项目在构建/运行时可能使用以下第三方组件（非完整列表）：

- Applied Energistics 2（AE2）：MIT License
- SpongePowered Mixin：MIT License
- Configuration（by Toma）：MIT License
- AE2Things-Forge（by Technici4n）：MIT License

请查阅各上游项目以获取完整与最新的许可证信息。第三方组件的许可证与版权归其各自作者所有。
