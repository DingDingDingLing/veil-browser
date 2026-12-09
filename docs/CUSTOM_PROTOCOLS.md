# 自定义协议映射

## 1. 方向

自定义协议 → HTTPS 目标，由 VeilBrowser 在当前 WebView 内打开：

```text
myproto://chat/room?x=1#top
        ↓
https://service.example.com/chat/room?x=1#top
```

浏览器**不实现**任意自定义加密协议的握手。真正的加密与业务协议由 HTTPS
目标服务处理；本功能负责把自定义协议 URL 安全地翻译成 HTTPS 地址。

## 2. 规则字段

| 字段 | 说明 |
|---|---|
| 名称 | 可选，用于列表展示 |
| 自定义协议 | 例如 `myproto`；不能使用 `http/https/file/intent` 等系统协议 |
| 允许来源站点 | 例如 `example.com, *.example.com`；留空表示任意站点（不推荐） |
| 目标 HTTPS 模板 | 例如 `https://service.example.com/{host}{path}{query}` |

## 3. 占位符

| 占位符 | 含义 | 示例 |
|---|---|---|
| `{host}` | 自定义协议 URL 的 host | `myproto://chat/...` → `chat` |
| `{path}` | 路径，保留 `/` | `/room` |
| `{query}` | 查询串，自动带 `?` | `?x=1` |
| `{queryRaw}` | 查询串，不带 `?` | `x=1` |
| `{fragment}` | 片段，不带 `#` | `top` |
| `{url}` | 完整原始自定义 URL（URL 编码） | `myproto%3A%2F%2F...` |

查询串中的 `=`、`&` 会保留，不会被编码成 `%3D` / `%26`。

## 4. 示例

### 聊天服务

```text
myproto://chat/room?x=1
来源：example.com
目标：https://service.example.com/{host}{path}{query}
结果：https://service.example.com/chat/room?x=1
```

### IPFS 网关

```text
ipfs://QmHash/file.txt
来源：example.com
目标：https://ipfs.io/ipfs/{host}{path}
结果：https://ipfs.io/ipfs/QmHash/file.txt
```

## 5. 解析行为

1. 点击网页链接、`location.href`、子 frame 导航或地址栏输入自定义协议；
2. 查找启用且协议名匹配的规则；
3. 校验当前页面 host 是否在「允许来源站点」内（支持 `*.example.com`）；
4. 替换占位符，目标必须以 `https://` 开头；
5. 在当前 WebView 内加载目标地址，并写入「自定义协议」日志。

以下情况会**拦截**，不会回落到外部应用：

- 规则已禁用；
- 当前来源站点不在允许列表；
- 目标不是 HTTPS 或 URL 非法；
- 协议名与系统协议冲突。

## 6. 管理入口

`设置 → 协议控制 → 自定义协议映射 → 协议映射规则`

支持添加、编辑、删除、启用/停用。规则只保存在本机。

## 7. 安全建议

- 尽量填写「允许来源站点」，不要留空；
- 目标只允许 HTTPS，避免自定义协议降级到明文；
- 自定义协议不要与系统协议重名；
- 目标服务应在网关侧继续校验路径/权限，不能只依赖浏览器规则。

## 8. 限制

- 只翻译 URL 的 host/path/query/fragment，不转发请求体、Header 或 Cookie 到另一个域；
- 不实现自定义加密协议本身；
- 目标服务不可达时，由 WebView 显示网络错误。
