package site.muyin.demoguard.mcp;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpMethod;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.plugin.PluginContext;
import run.halo.app.plugin.ReactiveSettingFetcher;
import run.halo.mcpserver.api.McpToolDefinition;
import run.halo.mcpserver.api.McpToolProvider;
import site.muyin.demoguard.model.DemoGuardSetting;
import site.muyin.demoguard.service.DemoGuardPolicyService;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static site.muyin.demoguard.mcp.McpSchemas.bool;
import static site.muyin.demoguard.mcp.McpSchemas.choice;
import static site.muyin.demoguard.mcp.McpSchemas.fields;
import static site.muyin.demoguard.mcp.McpSchemas.object;
import static site.muyin.demoguard.mcp.McpSchemas.text;

/** 演示站防护插件 MCP 工具：设置查看、危险请求判定预演与启停切换。 */
public final class DemoGuardMcpToolProvider implements McpToolProvider {
    private final McpToolSupport support;
    private final ReactiveSettingFetcher settingFetcher;
    private final DemoGuardPolicyService policyService;
    private final ReactiveExtensionClient client;
    private final PluginContext pluginContext;

    DemoGuardMcpToolProvider(McpToolSupport support, ReactiveSettingFetcher settingFetcher,
                             DemoGuardPolicyService policyService, ReactiveExtensionClient client,
                             PluginContext pluginContext) {
        this.support = support;
        this.settingFetcher = settingFetcher;
        this.policyService = policyService;
        this.client = client;
        this.pluginContext = pluginContext;
    }

    @Override
    public Flux<McpToolDefinition> tools() {
        return Flux.just(
                support.tool("get_demo_guard_setting", "查看演示站防护设置", "Get the demo guard settings with defaults applied: enabled, blockWriteRequests, blockDeleteRequests, demoRoleIdentifiers, protectedPathPatterns, allowedPathPatterns. Read-only.",
                        true, true, object(fields()), settingOutput(),
                        args -> setting().map(McpViews::setting)),
                support.tool("evaluate_demo_guard_request", "预演危险请求判定", "Evaluate whether a request (method + raw path) would be blocked for demo principals under the current settings. Read-only; does not look up the caller identity.",
                        true, true, object(fields("method", choice("GET", "POST", "PUT", "PATCH", "DELETE"),
                                "path", text(512)), "method", "path"), evaluateOutput(),
                        args -> evaluate((String) args.get("method"), (String) args.get("path"))),
                support.tool("set_demo_guard_enabled", "启用或停用演示站防护", "Toggle only the enabled flag in the general setting group, preserving all other settings. Idempotent.",
                        false, true, object(fields("enabled", bool()), "enabled"), settingOutput(),
                        args -> setEnabled(Boolean.TRUE.equals(args.get("enabled")))));
    }

    private Mono<DemoGuardSetting> setting() {
        return settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)
                .defaultIfEmpty(DemoGuardSetting.defaults());
    }

    private Mono<Map<String, Object>> evaluate(String method, String path) {
        return setting().map(setting -> {
            boolean protectedRequest = policyService.isProtectedRequest(HttpMethod.valueOf(method), path, setting);
            return McpViews.evaluate(setting.enabledOrDefault(), method, path, protectedRequest);
        });
    }

    /** 只改 general 分组里的 enabled，其它设置分组原样保留；值未变化时不写入。 */
    private Mono<Map<String, Object>> setEnabled(boolean enabled) {
        return settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(optional -> {
                    var current = optional.orElseGet(DemoGuardSetting::defaults);
                    boolean unchanged = optional.isPresent() && Boolean.valueOf(enabled).equals(current.getEnabled());
                    var updated = copy(current).setEnabled(enabled);
                    if (unchanged) {
                        return Mono.just(updated);
                    }
                    boolean exists = optional.isPresent();
                    return loadConfigMap().flatMap(configMap -> {
                        var data = configMap.getData();
                        if (data == null) {
                            data = new LinkedHashMap<>();
                            configMap.setData(data);
                        }
                        data.put(DemoGuardSetting.GROUP, serialize(updated));
                        return exists ? client.update(configMap) : client.create(configMap);
                    }).thenReturn(updated);
                })
                .map(McpViews::setting);
    }

    private Mono<ConfigMap> loadConfigMap() {
        String name = pluginContext.getConfigMapName();
        return client.fetch(ConfigMap.class, name)
                .switchIfEmpty(Mono.fromSupplier(() -> {
                    var configMap = new ConfigMap();
                    var metadata = new Metadata();
                    metadata.setName(name);
                    configMap.setMetadata(metadata);
                    configMap.setData(new LinkedHashMap<>());
                    return configMap;
                }));
    }

    private static String serialize(DemoGuardSetting setting) {
        try {
            return new ObjectMapper().writeValueAsString(setting);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("演示站防护设置序列化失败", e);
        }
    }

    private static DemoGuardSetting copy(DemoGuardSetting source) {
        return new DemoGuardSetting()
                .setEnabled(source.getEnabled())
                .setDemoRoleIdentifiers(source.getDemoRoleIdentifiers())
                .setBlockWriteRequests(source.getBlockWriteRequests())
                .setBlockDeleteRequests(source.getBlockDeleteRequests())
                .setProtectedPathPatterns(source.getProtectedPathPatterns())
                .setAllowedPathPatterns(source.getAllowedPathPatterns());
    }

    private static Map<String, Object> settingOutput() {
        var properties = new LinkedHashMap<String, Object>();
        properties.put("enabled", Map.of("type", "boolean"));
        properties.put("blockWriteRequests", Map.of("type", "boolean"));
        properties.put("blockDeleteRequests", Map.of("type", "boolean"));
        properties.put("demoRoleIdentifiers", Map.of("type", "array", "items", Map.of("type", "string")));
        properties.put("protectedPathPatterns", Map.of("type", "array", "items", Map.of("type", "string")));
        properties.put("allowedPathPatterns", Map.of("type", "array", "items", Map.of("type", "string")));
        return McpSchemas.object(properties, "enabled", "blockWriteRequests", "blockDeleteRequests",
                "demoRoleIdentifiers", "protectedPathPatterns", "allowedPathPatterns");
    }

    private static Map<String, Object> evaluateOutput() {
        var properties = new LinkedHashMap<String, Object>();
        properties.put("enabled", Map.of("type", "boolean"));
        properties.put("method", Map.of("type", "string"));
        properties.put("path", Map.of("type", "string"));
        properties.put("protectedRequest", Map.of("type", "boolean"));
        properties.put("blockedForDemoPrincipal", Map.of("type", "boolean"));
        return McpSchemas.object(properties, "enabled", "method", "path", "protectedRequest",
                "blockedForDemoPrincipal");
    }
}
