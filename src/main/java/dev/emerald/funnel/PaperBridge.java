package dev.emerald.funnel;

import org.bukkit.plugin.java.JavaPlugin;

/** Paper owns this stable plugin. Only the implementation behind it changes. */
public final class PaperBridge extends JavaPlugin {
    private Runnable shutdown;

    @Override public void onEnable() {
        var manager = getServer().getPluginManager().getPlugin("EmeraldMain");
        if (manager != null && manager.isEnabled()) {
            try {
                var mount = manager.getClass().getMethod("mountPaperV1", JavaPlugin.class, java.nio.file.Path.class);
                shutdown = (Runnable) mount.invoke(manager, this, getFile().toPath());
                return;
            } catch (NoSuchMethodException legacy) {
                getLogger().info("EmeraldMain の更新機能がないため単独起動します");
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Paper module startup failed", error);
            }
        }
        var local = new FunnelArmorPlugin(this, false);
        shutdown = local::onDisable;
        local.onEnable();
    }

    @Override public void onDisable() {
        if (shutdown != null) shutdown.run();
        shutdown = null;
    }
}
