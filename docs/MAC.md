# QuIET-IF 1.5.1-IF-custom.2 · macOS

**Mac 用户只需一个文件**　`qupath-extension-image-export-toolkit-1.5.1-IF-custom.2-all.jar`

同一个插件适用于两种 Mac 的安装流程。Apple 芯片和 Intel 的区别在于 QuPath 主程序。请在苹果菜单 → 关于本机中查看芯片类型，按 [QuPath 安装说明](https://qupath.readthedocs.io/en/stable/docs/intro/installation.html#macos) 选择相符的 QuPath 0.7.0 或 0.7.1。已有这两个版本之一且能正常打开图片时，无需重装。无需单独安装 Java、Gradle 或编程软件。

**验证范围**　[macOS 自动测试](https://github.com/Blite02/qupath-extension-image-export-toolkit-IF/actions/runs/50740303009)覆盖 Apple 芯片和 Intel Mac 上的 QuPath 0.7.0、0.7.1。四组均通过插件加载、模拟图导出、预览和重启检查。Intel 测试使用 JavaFX 软件渲染。插件不会更改用户电脑的渲染设置。首次使用建议先导出一个标注。

## 安装和升级

1. 打开 QuPath 的 **Extensions → Manage extensions**，检查是否已有 QuIET 或 QuIET-IF。安装过的用户请先保存项目，按 **⌘Q** 完全退出，将旧 JAR 移到扩展目录之外备份。原版和各改进版共用相同入口，只保留一份。通过目录管理器安装过的版本请先在管理器中移除并重启。
2. 如果下载的是 ZIP，解压一次。保留 JAR 的完整文件名。打开 QuPath，从访达把 **JAR** 拖入 QuPath 主窗口，按提示选择可写的用户目录。JAR 由 QuPath 加载，无需双击运行或解压它。
3. 再按 **⌘Q** 退出并重新打开 QuPath。打开有图像的项目和一张荧光图。
4. 进入 **Extensions → QuIET → Image Export… → Rendered Image**。确认出现 **Annotation & Channel Export · IF**。部分设置需要在 Advanced 模式查看。

## 一分钟检查

- 在测试图上画两个矩形，保持 **All Annotations**。勾选 **Export individual channels**、**Export merged image**、**Select all channels (each slide)**，取消 **Export visible channels only**，关闭额外原始数据导出。
- 有效像素校准下选择 **Publication White**，长度用 Auto。预览清晰后，选一个新的本地空文件夹，核对预计数量再点 Export。
- 对三通道样例，预期为 **2 × (3 + 1) = 8 张展示图**。检查单通道和 Merge 的裁剪范围、比例尺位置和导出清单。关掉再打开 QuPath，确认保存的默认选项仍在。
- 已合成 RGB 只能拆分颜色分量，渲染图用于展示。原始荧光强度定量请使用源数据。

## 常见情况

| 现象 | 处理 |
| --- | --- |
| 双击后提示无法打开 JAR | 回到 QuPath 主窗口拖入 JAR。无需修改系统安全设置。 |
| 看不到菜单或只看到旧版 | 在扩展管理器核对加载版本，检查是否同时加载两份。确认安装在 QuPath 用户扩展目录，勿写入应用程序包。 |
| 菜单是灰色 | 打开含至少一张图像的项目，再打开目标图像。 |
| 无法写入文件 | 先选访达中可写的本地新文件夹。外置卷、同步盘和网络卷需要单独检查写入权限。 |
| 比例尺未出现 | 核实像素宽度校准、标尺长度与可用空间，查看 export_info.txt。缺失校准时不会伪造 µm。 |
| 希望恢复原版 | 保存并完全退出，移出新版 JAR，放回原有 JAR 后重启。 |

反馈请附芯片类型、macOS 和 QuPath 版本、JAR 文件名、出错步骤和脱敏提示。请勿附真实组织切片、患者信息、完整路径和项目文件。

## English quick start

Use the same JAR on Apple silicon and Intel. Choose the appropriate [QuPath host](https://qupath.readthedocs.io/en/stable/docs/intro/installation.html#macos) for your processor. [Automated macOS checks](https://github.com/Blite02/qupath-extension-image-export-toolkit-IF/actions/runs/50740303009) passed on both architectures with QuPath 0.7.0 and 0.7.1. The Intel test used JavaFX software rendering. The extension leaves your rendering settings unchanged. Start with a test project.

1. Save, quit completely with **⌘Q**, and move any older QuIET or QuIET-IF JAR outside the extensions folder. If managed through a catalog, uninstall that copy using the extension manager. Load only one version.
2. Open QuPath and drag the JAR from Finder onto its main window. Select a writable user directory if prompted. Quit and relaunch.
3. Open a project with an image. Go to **Extensions → QuIET → Image Export… → Rendered Image**. Enable **Annotation & Channel Export · IF**.
4. Try two rectangles on a three-channel sample, with individual channels, all channels and Merge enabled. Expect eight rendered images. Review calibration, alignment and the manifest. A composite RGB file provides color components only.
5. To roll back, quit, move this JAR out and restore the previous JAR.

[QuPath extension installation](https://qupath.readthedocs.io/en/stable/docs/intro/extensions.html) · [QuIET-IF project](https://github.com/Blite02/qupath-extension-image-export-toolkit-IF) · [Original QuIET 1.5.1 by Michael Nelson, UW-LOCI](https://github.com/uw-loci/qupath-extension-image-export-toolkit/tree/v1.5.1)

QuIET-IF primary maintainer · Blite02　/　Apache 2.0
