package site.muyin.demoguard;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import run.halo.app.plugin.BasePlugin;
import run.halo.app.plugin.PluginContext;

/**
 * 演示站防护插件入口。
 *
 * @author Lywq
 * @since 1.0.0
 */
@Slf4j
@Component
public class DemoGuardPlugin extends BasePlugin {

    public DemoGuardPlugin(PluginContext pluginContext) {
        super(pluginContext);
    }

    @Override
    public void start() {
        log.info("DemoGuard plugin started.");
    }

    @Override
    public void stop() {
        log.info("DemoGuard plugin stopped.");
    }
}
