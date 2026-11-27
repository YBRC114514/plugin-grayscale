package io.github.ybrc114514.grayscale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import run.halo.app.plugin.BasePlugin;
import run.halo.app.plugin.PluginContext;

/**
 * Plugin entry point. The plugin keeps no persistent data of its own: every state is derived from
 * the settings ConfigMap and the current time.
 */
@Component
public class GrayscalePlugin extends BasePlugin {

    private static final Logger log = LoggerFactory.getLogger(GrayscalePlugin.class);

    private final PluginContext context;

    public GrayscalePlugin(PluginContext pluginContext) {
        super(pluginContext);
        this.context = pluginContext;
    }

    @Override
    public void start() {
        log.info("Plugin [{}] started, version {}", context.getName(), context.getVersion());
    }

    @Override
    public void stop() {
        log.info("Plugin [{}] stopped", context.getName());
    }
}
