# QuIET-IF 中文指南

**QuPath 图像导出工具箱 · 免疫荧光增强版**

[English](README.md) · [构建与验证](docs/BUILD.md) · [版本记录](CHANGELOG.md)

在 QuPath 中一次导出每个标注区域的单通道图和合并图。假设选中 20 个面积型 Annotation，每个区域有 3 个通道，同时勾选 Merge，就会得到 **80 张展示图**。同一区域的四张图共用裁剪坐标和比例尺。

**QuIET-IF** 基于 **[Michael Nelson](https://github.com/uw-loci/qupath-extension-image-export-toolkit/blob/v1.5.1/src/main/java/qupath/ext/quiet/QuietExtension.java#L29)** 开发、由 **UW-LOCI** 发布的 [QuPath Image Export Toolkit（QuIET）v1.5.1](https://github.com/uw-loci/qupath-extension-image-export-toolkit/tree/v1.5.1) 二次开发。感谢 Michael Nelson 和原项目贡献者以 Apache 2.0 许可证开放源代码。

**[Blite02](https://github.com/Blite02)** 是 QuIET-IF 的主要维护者。本版在原有导出向导中实现逐标注批量导出空间对齐的单通道图与合并图、实时预览校准比例尺，以及按实际裁剪范围估算输出尺寸。

**Windows 和 macOS 共用一个 JAR**，目标为 QuPath 0.7.0 和 0.7.1。Apple 芯片和 Intel Mac 需要选择对应的 QuPath 主程序，插件文件相同。Windows 测试已通过，Mac 原生验证待完成。详见 [Mac 安装与排查](docs/MAC.md) 和 [测试范围](docs/BUILD.md)。

| 红色分量 | 绿色分量 | 蓝色分量 | 合并图 |
|:---:|:---:|:---:|:---:|
| ![红色](docs/images/Red.png) | ![绿色](docs/images/Green.png) | ![蓝色](docs/images/Blue.png) | ![合并](docs/images/Merge.png) |

**免疫荧光实图示例**　QuIET-IF 从同一张 RGB 荧光图像的同一标注区域导出红、绿、蓝三个颜色分量和合并图。每幅图均为 616 × 407 像素，降采样倍数为 1，比例尺为 20 µm。原始导出文件由 TIFF 无损转为 PNG，像素值保持不变。点击任一图片可查看原尺寸。

## 安装与恢复

扩展名称为 **QuIET-IF**，菜单入口保留在 **Extensions → QuIET**。

1. 在分发包或已发布的 [Releases](https://github.com/Blite02/qupath-extension-image-export-toolkit-IF/releases) 中找到 `qupath-extension-image-export-toolkit-1.5.1-IF-custom.2-all.jar` 和 `SHA256SUMS.txt`。可用下方命令核对校验值。
2. 保存项目，完全退出 QuPath。Mac 上按 ⌘Q。将已有的 QuIET 或旧版 QuIET-IF JAR 移出扩展目录并留作备份。两个版本共用同一个扩展入口，**只能加载一个**。
3. 打开 QuPath，将新版 JAR 从访达或文件资源管理器拖到主窗口。重启 QuPath，打开至少包含一张图像的项目，再打开目标图像。日常使用无需另装 JDK 或 Gradle。
4. 进入 **Extensions → QuIET → Image Export… → Rendered Image**，检查是否出现 **Annotation & Channel Export · IF**。如部分参数未显示，可切换到 Advanced 模式。
5. 需要恢复原版时，保存项目并关闭 QuPath，移出定制 JAR，再放回备份的原版。

```powershell
Get-FileHash -Algorithm SHA256 .\qupath-extension-image-export-toolkit-1.5.1-IF-custom.2-all.jar
```

macOS 终端中，在 JAR 和校验文件所在文件夹执行

```sh
shasum -a 256 -c SHA256SUMS.txt
```

## 第一次批量导出

1. 勾选 **Annotation & Channel Export · IF**。取消勾选会使用原有导出流程。
2. 将 **Export Region** 设为 **All Annotations**，Render Mode 选 None，关闭标注与检测轮廓。需要筛选时可选多个分类和未分类，结合名称、父子层级筛选。只导出当前选中的标注时，请使用 **Selected Annotations** 并只选择当前打开的切片。
3. 同时勾选 **Export individual channels**、**Export merged image** 和 **Select all channels (each slide)**。要包含隐藏通道，请取消 **Export visible channels only**。指定通道时先取消全选，再按名称选择。灰度开关只影响单通道。
4. 先用 **Per-Image Saved Settings** 读取各图保存的显示设置。若多张切片需要相同亮度范围，可使用相容的 Current Viewer Settings 或 Saved Preset，导出后检查清单中的各通道范围。请勿把单张图单独调亮后的结果用于比较组间信号强弱。
5. 建议先用 TIFF、Downsample 1。**Scale Bar** 选 **Publication White**，右下角，长度留空自动适配，或输入 `50` 表示 50 µm。点击 **Live preview on current image**，在预览窗打开时调整字体、粗细、间距和边距。首次预览取当前图的首个匹配区域。
6. **Save defaults** 保存参数。选空文件夹，核对切片列表、通道匹配、预计数量、最大裁剪尺寸和警告后点击 **Export**。默认按切片和标注分文件夹，遇到同名输出自动重命名。取消时已写出的文件保留。
7. 查看 `export_info.txt` 和 `export_manifest.csv`，确认成功、跳过、失败情况以及通道、坐标、显示范围和比例尺信息。

## 使用边界

- **Rendered Image** 经显示映射，用于展示。合成 RGB 的 R、G、B 是颜色分量，无法还原合成前各荧光标记的原始强度。定量请回到原始数据。
- **Also save raw OME-TIFF** 另存区域所在平面的 1× 外接矩形，保留源通道，不烧录比例尺、文字或黑色轮廓外遮罩。源图为 RGB 时，原始导出仍为 RGB。
- 水平比例尺依据像素宽度和有效降采样计算。校准缺失或指定长度放不下时会提示并省略，固定长度不会自动缩短。
- 多切片按通道名称匹配。请核对不一致项，必要时分组导出。内存和磁盘预估无法涵盖全部解码器及缓存开销，超大区域建议提高降采样倍数或使用 Tiled Export。
- 叠加层或 GeoJSON 导出前请保存项目。部分原有叠加按首平面绘制，多 Z/T 图像使用前需核对平面。IF 导出脚本依赖本定制版 JAR。
- 自动测试使用模拟数据。Mac 实机测试、其他 QuPath 版本及不同设备厂商的数据仍需验证。反馈问题请遵守[隐私说明](CONTRIBUTING.md)。

## 贡献者及贡献

| 贡献者或工具 | 角色 | 主要贡献 |
| --- | --- | --- |
| [Michael Nelson](https://github.com/uw-loci/qupath-extension-image-export-toolkit/blob/v1.5.1/src/main/java/qupath/ext/quiet/QuietExtension.java#L29) | 原版 QuIET 作者 | 开发原版 QuIET 插件及其图像导出框架。 |
| [Blite02](https://github.com/Blite02) | 主要维护者 | 负责 QuIET-IF 的功能设计、二次开发、免疫荧光图像导出优化和项目维护。 |
| [ttzccccc](https://github.com/ttzccccc) | 测试与反馈 | 参与插件实际测试，验证导出功能并反馈使用体验。 |
| ChatGPT & Codex (OpenAI) | AI 开发辅助工具 | 辅助代码开发、调试、自动化测试及文档编写。 |

## 许可与引用

本项目保留原有向导和其他导出模式，按 [Apache 2.0](LICENSE) 分发。来源与修改说明见 [NOTICE](NOTICE)。

论文中请记录实际使用的定制版本、[上游 QuIET](https://github.com/uw-loci/qupath-extension-image-export-toolkit/tree/v1.5.1) 及 [QuPath 论文，Bankhead 等，2017](https://doi.org/10.1038/s41598-017-17204-5)，并说明图像显示范围等处理步骤。
