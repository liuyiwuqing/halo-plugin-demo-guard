package site.muyin.demoguard.mcp;

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.plugin.PluginContext;
import run.halo.app.plugin.ReactiveSettingFetcher;
import site.muyin.demoguard.service.DemoGuardPolicyService;

/** MCP API 由 mcp-server 插件类加载器提供，Provider 不参与组件扫描。 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(name = "run.halo.mcpserver.api.McpToolProvider")
public class DemoGuardMcpConfiguration {
    @Bean
    McpToolSupport demoGuardMcpToolSupport() {
        return new McpToolSupport();
    }

    @Bean
    DemoGuardMcpToolProvider demoGuardMcpToolProvider(McpToolSupport support,
                                                      ReactiveSettingFetcher settingFetcher,
                                                      DemoGuardPolicyService policyService,
                                                      ReactiveExtensionClient client,
                                                      PluginContext pluginContext) {
        return new DemoGuardMcpToolProvider(support, settingFetcher, policyService, client, pluginContext);
    }
}
