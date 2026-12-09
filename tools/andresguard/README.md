# AndResGuard 配置（历史遗留）

这里的两个文件来自原工程根目录，是 **AndResGuard 资源混淆**的配置和资源映射：

- `proguard-resources.json`：AndResGuard 配置
- `resource_mapping.txt`：上一次资源混淆产生的映射文件

当前 `app/build.gradle` **没有接入** AndResGuard，这两个文件不参与构建。保留原因：

1. 如果以后要通过 AndResGuard 发布，可以直接复用规则；
2. `resource_mapping.txt` 是历史版本资源名映射，排查线上问题时可能有用。

如果确认不再使用资源混淆，可以整体删除本目录。
