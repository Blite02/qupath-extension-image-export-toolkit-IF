# Contributing

Use a small synthetic image or a code-generated test pattern to reproduce a problem. State the operating system, QuPath version, extension version, image metadata and the minimum steps. The [synthetic demo](src/test/java/qupath/ext/quiet/export/SyntheticDemoTest.java) is a working starting point.

**Protect research data.** Reports, discussions and pull requests may be public. Do not attach real slides, project folders, specimen identifiers, private paths, credentials, complete logs or unsanitized screenshots. Manifests and generated scripts may contain filenames and local paths. Inspect staged changes before committing.

For a code change, include a focused test, update both user guides when behavior changes and run the [build and JAR checks](docs/BUILD.md). Retain the original notices and mark changes to upstream files. Preserve the separation between original data and rendered output.

Please report custom-variant issues here. Only take an issue upstream after reproducing it independently in the corresponding upstream version.

## 中文

请用最小模拟数据复现，附系统、QuPath 与插件版本、图像元数据和操作步骤。公开反馈中请勿包含真实切片、工程、样本标识、个人路径、密钥、完整日志及未脱敏截图。导出清单和脚本也可能包含本地路径。提交代码时请补充对应测试，更新中英文说明，保留上游来源和修改标记，按[构建文档](docs/BUILD.md)验证 JAR。
