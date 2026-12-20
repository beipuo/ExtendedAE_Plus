# ExtendedAE_Plus_Supergiant

本分支适用于 Minecraft 1.12.2、Cleanroom 和 AE2 Supergiant 1.2.6。原版功能说明仅供参考，本分支不包含超级装配矩阵。

ExtendedAE Plus 是一个面向 Applied Energistics 2 与 ExtendedAE 的功能增强附属模组，专注于样板（Pattern）相关的效率与易用性提升。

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

## 无线收发器与频道

- 将收发器直接贴在已供电的 ME 控制器上。只有同一个有效控制器网络的接触面提供容量，隔着线缆不能取频道。默认每面 32 个频道，倍率跟随 AE2S。
- 直连控制器即可供本机使用。要给远处供网，将本机调为发送模式，远端调为同频接收模式。标签收发器在同标签内自动选择有控制器输入的发送端。接收端不能叠加容量。
- 用频道卡潜行右键绑定收发器，携带已启用的卡放置设备。也可以从收发器的非控制器面接出线缆。无线设备与有线分支共用发送端的容量。
- 每条独立分支从一个控制器面取频道，单根普通线缆和致密线缆仍受各自容量限制。不要把两个输出接回同一条线，也不要把输出接入另一个控制器网络。
- TOP 显示整个频道池的实际用量。潜行可查看各输入面、本机无线与有线用量、余量和等待数量。四面直连时，如果本地和远端各有 8 台各用一个频道的设备，合计显示 16 / 128。水晶装配器本身不占频道。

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
