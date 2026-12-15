# Contributing

Use a small synthetic image or a code-generated test pattern to reproduce a problem. State the operating system, QuPath version, extension version, image metadata and the minimum steps. The [synthetic demo](src/test/java/qupath/ext/quiet/export/SyntheticDemoTest.java) is a working starting point.

**Protect research data.** Reports, discussions and pull requests may be public. Do not attach real slides, project folders, specimen identifiers, private paths, credentials, complete logs or unsanitized screenshots. Manifests and generated scripts may contain filenames and local paths. Inspect staged changes before committing.

For a code change, include a focused test, update both user guides when behavior changes and run the [build and JAR checks](docs/BUILD.md). Retain the original notices and mark changes to upstream files. Preserve the separation between original data and rendered output.

Please report custom-variant issues here. Only take an issue upstream after reproducing it independently in the corresponding upstream version.

## 中文

请用最小模拟数据复现，附系统、QuPath 与插件版本、图像元数据和操作步骤。公开反馈中请勿包含真实切片、工程、样本标识、个人路径、密钥、完整日志及未脱敏截图。导出清单和脚本也可能包含本地路径。提交代码时请补充对应测试，更新中英文说明，保留上游来源和修改标记，按[构建文档](docs/BUILD.md)验证 JAR。

## Contributors and contributions

| Contributor or tool | Role | Contribution |
| --- | --- | --- |
| [Michael Nelson](https://github.com/uw-loci/qupath-extension-image-export-toolkit/blob/v1.5.1/src/main/java/qupath/ext/quiet/QuietExtension.java#L29) | Original QuIET author | Developed the original QuIET extension and its export framework. |
| [Blite02](https://github.com/Blite02) | Primary maintainer | Maintains QuIET-IF and leads the design and development of its fluorescence export features. |
| [ttzccccc](https://github.com/ttzccccc) | Testing and feedback | Tested the plugin, verified export features and shared feedback on the workflow. |
| ChatGPT & Codex (OpenAI) | AI development tools | Assisted with code changes, debugging, automated tests and documentation. |

## 贡献者及贡献

| 贡献者或工具 | 角色 | 主要贡献 |
| --- | --- | --- |
| [Michael Nelson](https://github.com/uw-loci/qupath-extension-image-export-toolkit/blob/v1.5.1/src/main/java/qupath/ext/quiet/QuietExtension.java#L29) | 原版 QuIET 作者 | 开发原版 QuIET 插件及其图像导出框架。 |
| [Blite02](https://github.com/Blite02) | 主要维护者 | 负责 QuIET-IF 的功能设计、二次开发、免疫荧光图像导出优化和项目维护。 |
| [ttzccccc](https://github.com/ttzccccc) | 测试与反馈 | 参与插件实际测试，验证导出功能并反馈使用体验。 |
| ChatGPT & Codex (OpenAI) | AI 开发辅助工具 | 辅助代码开发、调试、自动化测试及文档编写。 |
