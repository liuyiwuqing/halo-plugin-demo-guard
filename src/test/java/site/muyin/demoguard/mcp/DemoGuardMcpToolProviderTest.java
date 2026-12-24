package site.muyin.demoguard.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.plugin.PluginContext;
import run.halo.app.plugin.ReactiveSettingFetcher;
import run.halo.mcpserver.api.McpToolDefinition;
import run.halo.mcpserver.api.McpToolInvocation;
import site.muyin.demoguard.model.DemoGuardSetting;
import site.muyin.demoguard.service.impl.DefaultDemoGuardPolicyService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DemoGuardMcpToolProviderTest {
    private ReactiveSettingFetcher settingFetcher;
    private ReactiveExtensionClient client;
    private PluginContext pluginContext;
    private Map<String, McpToolDefinition> tools;

    @BeforeEach
    void setUp() {
        settingFetcher = Mockito.mock(ReactiveSettingFetcher.class);
        client = Mockito.mock(ReactiveExtensionClient.class);
        pluginContext = Mockito.mock(PluginContext.class);
        when(pluginContext.getConfigMapName()).thenReturn("plugin-demo-guard-config");
        var support = new McpToolSupport();
        var provider = new DemoGuardMcpToolProvider(support, settingFetcher,
                new DefaultDemoGuardPolicyService(Mockito.mock(run.halo.app.core.user.service.RoleService.class)),
                client, pluginContext);
        tools = provider.tools().collectList().block().stream()
                .collect(java.util.stream.Collectors.toMap(t -> t.name(), t -> t));
    }

    private McpToolResult testCall(String name, Map<String, Object> args) {
        var result = tools.get(name).handler().execute(new McpToolInvocation(name, args));
        return new McpToolResult(result.block(), args);
    }

    record McpToolResult(run.halo.mcpserver.api.McpToolResult raw, Map<String, Object> args) {
        boolean failed() { return raw.error(); }
        String errorCode() {
            var error = raw.structuredContent().get("error");
            return error == null ? null : (String) ((Map<?, ?>) error).get("code");
        }
        Map<String, Object> content() { return raw.structuredContent(); }
    }

    @Test
    void registersThreeToolsWithOnlySetEnabledWritable() {
        assertThat(tools.keySet()).containsExactlyInAnyOrder(
                "get_demo_guard_setting", "evaluate_demo_guard_request", "set_demo_guard_enabled");
        assertThat(tools.get("get_demo_guard_setting").annotations().readOnlyHint()).isTrue();
        assertThat(tools.get("evaluate_demo_guard_request").annotations().readOnlyHint()).isTrue();
        assertThat(tools.get("set_demo_guard_enabled").annotations().readOnlyHint()).isFalse();
        assertThat(tools.get("set_demo_guard_enabled").annotations().idempotentHint()).isTrue();
    }

    @Test
    void getSettingAppliesDefaultsWhenMissing() {
        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)).thenReturn(Mono.empty());
        var result = testCall("get_demo_guard_setting", Map.of());
        assertThat(result.failed()).isFalse();
        assertThat(result.content()).containsEntry("enabled", false)
                .containsEntry("blockWriteRequests", true)
                .containsEntry("blockDeleteRequests", true)
                .containsEntry("allowedPathPatterns", List.of("/apis/console.demoguard.muyin.site/**"));
    }

    @Test
    void evaluateBlocksProtectedWriteWhenEnabled() {
        var setting = DemoGuardSetting.defaults().setEnabled(true);
        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)).thenReturn(Mono.just(setting));
        var blocked = testCall("evaluate_demo_guard_request", Map.of("method", "POST", "path", "/apis/content.halo.run/v1alpha1/posts"));
        assertThat(blocked.failed()).isFalse();
        assertThat(blocked.content()).containsEntry("protectedRequest", true).containsEntry("blockedForDemoPrincipal", true);

        var allowed = testCall("evaluate_demo_guard_request", Map.of("method", "GET", "path", "/apis/content.halo.run/v1alpha1/posts"));
        assertThat(allowed.content()).containsEntry("protectedRequest", false).containsEntry("blockedForDemoPrincipal", false);
    }

    @Test
    void evaluateDisabledNeverBlocks() {
        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)).thenReturn(Mono.empty());
        var result = testCall("evaluate_demo_guard_request", Map.of("method", "DELETE", "path", "/apis/content.halo.run/v1alpha1/posts/abc"));
        assertThat(result.content()).containsEntry("protectedRequest", true)
                .containsEntry("blockedForDemoPrincipal", false);
    }

    @Test
    void rejectsInvalidArguments() {
        var result = testCall("evaluate_demo_guard_request", Map.of("method", "TRACE", "path", "/apis/x"));
        assertThat(result.failed()).isTrue();
        assertThat(result.errorCode()).isEqualTo("INVALID_ARGUMENT");
        var missing = testCall("set_demo_guard_enabled", Map.of());
        assertThat(missing.errorCode()).isEqualTo("INVALID_ARGUMENT");
    }

    @Test
    void setEnabledCreatesConfigMapWhenMissingAndKeepsOtherGroups() throws Exception {
        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)).thenReturn(Mono.empty());
        when(client.fetch(ConfigMap.class, "plugin-demo-guard-config")).thenReturn(Mono.empty());
        when(client.create(any(ConfigMap.class))).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        var result = testCall("set_demo_guard_enabled", Map.of("enabled", true));
        assertThat(result.failed()).isFalse();
        assertThat(result.content()).containsEntry("enabled", true);
        var captor = org.mockito.ArgumentCaptor.forClass(ConfigMap.class);
        verify(client).create(captor.capture());
        var json = new ObjectMapper().readTree(captor.getValue().getData().get(DemoGuardSetting.GROUP));
        assertThat(json.get("enabled").asBoolean()).isTrue();
        assertThat(json.get("protectedPathPatterns").asText()).isEqualTo("/apis/**");
    }

    @Test
    void setEnabledUpdatesExistingConfigMapAndPreservesOtherKeys() throws Exception {
        var existing = new ConfigMap();
        existing.setMetadata(new Metadata());
        existing.getMetadata().setName("plugin-demo-guard-config");
        var data = new LinkedHashMap<String, String>();
        data.put("other-group", "{\"keep\":true}");
        existing.setData(data);
        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class))
                .thenReturn(Mono.just(DemoGuardSetting.defaults()));
        when(client.fetch(ConfigMap.class, "plugin-demo-guard-config")).thenReturn(Mono.just(existing));
        when(client.update(any(ConfigMap.class))).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        var result = testCall("set_demo_guard_enabled", Map.of("enabled", true));
        assertThat(result.failed()).isFalse();
        assertThat(existing.getData()).containsEntry("other-group", "{\"keep\":true}");
        var json = new ObjectMapper().readTree(existing.getData().get(DemoGuardSetting.GROUP));
        assertThat(json.get("enabled").asBoolean()).isTrue();
        assertThat(json.get("blockDeleteRequests").asBoolean()).isTrue();
        verify(client, never()).create(any(ConfigMap.class));
    }

    @Test
    void setEnabledDoesNotWriteWhenValueUnchanged() {
        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class))
                .thenReturn(Mono.just(DemoGuardSetting.defaults().setEnabled(true)));
        var result = testCall("set_demo_guard_enabled", Map.of("enabled", true));
        assertThat(result.failed()).isFalse();
        assertThat(result.content()).containsEntry("enabled", true);
        verify(client, never()).fetch(any(Class.class), anyString());
        verify(client, never()).update(any(ConfigMap.class));
        verify(client, never()).create(any(ConfigMap.class));
    }

    @Test
    void writeFailureMapsToInternalWithoutLeakingMessage() {
        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)).thenReturn(Mono.empty());
        when(client.fetch(ConfigMap.class, "plugin-demo-guard-config")).thenReturn(Mono.empty());
        when(client.create(any(ConfigMap.class))).thenReturn(Mono.error(new IllegalStateException("secret-detail")));
        var result = testCall("set_demo_guard_enabled", Map.of("enabled", true));
        assertThat(result.failed()).isTrue();
        assertThat(result.errorCode()).isEqualTo("INTERNAL");
        assertThat(result.content().get("error").toString()).doesNotContain("secret-detail");
    }
}
