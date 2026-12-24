# MCP 接入

通过 `site.muyin.demoguard.mcp` 包向 Halo MCP Server 暴露演示站防护设置查看、危险请求判定预演与防护启停工具。

## 依赖与注册

- `build.gradle`：`ext` 新增 `mcpServerApiVersion = '1.5.0'`，`compileOnly` / `testImplementation` 引入 `run.halo.mcpserver:api`。
- `plugin.yaml`：`spec.pluginDependencies` 追加可选依赖 `"mcp-server?": ">=1.5.0 & <2.0.0"`。
- `DemoGuardMcpConfiguration`：`@ConditionalOnClass(name = "run.halo.mcpserver.api.McpToolProvider")` 条件注册 `McpToolSupport` 与 `DemoGuardMcpToolProvider`（依赖 `ReactiveSettingFetcher`、`DemoGuardPolicyService`、`ReactiveExtensionClient`、`PluginContext`）。

## 工具清单（3 个，只读 2）

| 工具 | 说明 |
| --- | --- |
| `get_demo_guard_setting` | 读取 `general` 分组设置并套用 `DemoGuardSetting.defaults()`，输出 `enabled`、`blockWriteRequests`、`blockDeleteRequests`、`demoRoleIdentifiers`、`protectedPathPatterns`、`allowedPathPatterns`（均以列表形式返回） |
| `evaluate_demo_guard_request` | 输入 `method`（GET/POST/PUT/PATCH/DELETE）与 `path`，复用 `DemoGuardPolicyService.isProtectedRequest` 预演；输出 `protectedRequest` 与 `blockedForDemoPrincipal`（= 启用且受保护）。不查询调用者身份 |
| `set_demo_guard_enabled` | 仅修改设置中的 `enabled`，其它设置与其它设置分组原样保留；值未变化时不写 ConfigMap（幂等） |

## 约定

- 读取设置复用 `ReactiveSettingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)`，缺失时回退 `DemoGuardSetting.defaults()`（默认关闭）。
- 写入设置直接更新插件 ConfigMap（`PluginContext#getConfigMapName()`）的 `general` 键：ConfigMap 不存在时创建，存在时仅替换 `general` 键；`general` 分组用 Jackson 序列化 `DemoGuardSetting`。
- 响应 Schema 的 `additionalProperties: false`；错误码：输入枚举非法 → `INVALID_ARGUMENT`，资源不存在 → `NOT_FOUND`，冲突 → `CONFLICT`，授权失败 → `FORBIDDEN`，内部 4.5 秒超时 → `TOOL_TIMEOUT`，写入异常 → `INTERNAL` 且不泄漏异常正文。
- 不提供完整设置写入工具，避免 MCP 调用覆盖控制台表单中的设置；权限由 MCP Server 统一控制。

## 验证

```bash
./gradlew test --tests 'site.muyin.demoguard.*' -x processResources -x processUiResources
```
