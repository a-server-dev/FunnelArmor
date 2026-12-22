package dev.emerald.funnel;

import dev.emerald.funnel.wiki.PlugWikiClient;

import com.sun.net.httpserver.HttpServer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.ArrayList;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;

public final class FunnelArmorPlugin implements Listener, CommandExecutor, TabCompleter {
    private final JavaPlugin owner;
    static boolean hotStart;

    public FunnelArmorPlugin(JavaPlugin owner, boolean hot) {
        this.owner = owner;
        hotStart = hot;
    }

    public boolean readyToSwap() {
        return (wiki == null || wiki.idle()) && !fieldEquipment.occupied();
    }

    private org.bukkit.configuration.file.FileConfiguration getConfig() { return owner.getConfig(); }

    private InputStream getResource(String name) {
        return getClass().getResourceAsStream("/" + name);
    }
    private NamespacedKey itemKey;
    private NamespacedKey displayKey;
    private NamespacedKey variantKey;
    private NamespacedKey formationKey;
    private NamespacedKey finFormationKey;
    private final Map<UUID, List<ItemDisplay>> activeDrones = new ConcurrentHashMap<>();
    private long visualTick = 0;
    private final Map<UUID, Long> lastShots = new ConcurrentHashMap<>();
    private final Set<UUID> shieldGuards = ConcurrentHashMap.newKeySet();
    private final Map<UUID, List<ItemDisplay>> shieldDisplays = new ConcurrentHashMap<>();
    private final Map<UUID, Long> shieldToggleTicks = new ConcurrentHashMap<>();
    private final Set<UUID> finBarrierGuards = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Double> finBarrierProgress = new ConcurrentHashMap<>();
    private final Map<UUID, Float> finBarrierYaws = new ConcurrentHashMap<>();
    private final Map<UUID, List<ItemDisplay>> finBarrierDisplays = new ConcurrentHashMap<>();
    /** Five non-colliding white stained-glass BlockDisplays: 4 walls and a roof. */
    private final Map<UUID, List<ItemDisplay>> finGlassDisplays = new ConcurrentHashMap<>();
    private final Map<UUID, Long> finBarrierToggleTicks = new ConcurrentHashMap<>();
    /** 0 = docked, 1 = protective wall; retained while closing. */
    private final Map<UUID, Double> shieldProgress = new ConcurrentHashMap<>();
    private final Map<UUID, Long> shotAnimationStart = new ConcurrentHashMap<>();
    private final Map<UUID, Vector> shotAimTargets = new ConcurrentHashMap<>();
    private long animationTick = 0;
    /** Variant 3 autonomous pursuit of the closest mob chosen on click. */
    private static final class QubeleyAttackState {
        final UUID targetId;
        final long beganAt;
        final long motionSeed;
        final Location launchOrigin;
        long lastShotTick;
        int nextShooter;
        long returningAt = -1;
        QubeleyAttackState(UUID targetId, long tick, long motionSeed,
                           Location launchOrigin) {
            this.targetId = targetId;
            this.beganAt = tick;
            this.lastShotTick = tick;
            this.motionSeed = motionSeed;
            this.launchOrigin = launchOrigin.clone();
        }
    }
    private final Map<UUID, QubeleyAttackState> qubeleyAttacks = new ConcurrentHashMap<>();
    private final Map<UUID, List<ItemDisplay>> qubeleyAttackDisplays = new ConcurrentHashMap<>();
    private final Map<UUID, Long> qubeleyToggleTicks = new ConcurrentHashMap<>();
    /** Cooldowns survive item swaps, deaths, and reconnects until expiry. */
    private final Map<UUID, Long> qubeleyCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> shieldCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, Long> finBarrierCooldowns = new ConcurrentHashMap<>();
    private final Map<UUID, BarrierDurability.State> finBarrierHealth = new ConcurrentHashMap<>();
    private final Map<UUID, BarrierDurability.State> shieldHealth = new ConcurrentHashMap<>();
    private HttpServer httpServer;
    private byte[] packBytes;
    private String sha1;
    private Path packPath;
    private AerialCombat aerialCombat;
    private TwinBusterCombat twinBusterCombat;
    private GnSwordCombat gnSwordCombat;
    private GnSwordIICombat gnSwordIICombat;
    private GundamMeleeCombat meleeCombat;
    private BrauBroWaistCannons brauBroWaistCannons;
    private GundamHeavyWeapons heavyWeapons;
    private GundamAdvancedWeapons advancedWeapons;
    private GundamFieldEquipment fieldEquipment;
    private GundamMotionWeapons motionWeapons;
    private final Map<UUID, String> lastObservedPackStatus = new ConcurrentHashMap<>();

    /** Copy bundled comments explicitly: copyDefaults only copies values. */
    private void mergeJapaneseConfigComments() {
        var config=getConfig();
        org.bukkit.configuration.file.YamlConfiguration defaults=new org.bukkit.configuration.file.YamlConfiguration();
        defaults.options().parseComments(true);
        try(var stream=getResource("config.yml")){
            if(stream==null)return;
            defaults.load(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8));
        }catch(java.io.IOException|org.bukkit.configuration.InvalidConfigurationException ex){
            owner.getLogger().log(java.util.logging.Level.WARNING,"Cannot load Japanese configuration comments",ex);
            return;
        }
        config.options().parseComments(true);
        config.options().setHeader(defaults.options().getHeader());
        mergeConfigEntries(config, defaults);
        owner.saveConfig();
    }

    static void mergeConfigEntries(ConfigurationSection current,
                                   ConfigurationSection defaults) {
        for (var entry : defaults.getValues(false).entrySet()) {
            String key = entry.getKey();
            Object existing = current.get(key, null);
            if (entry.getValue() instanceof ConfigurationSection section) {
                if (existing == null) existing = current.createSection(key);
                if (existing instanceof ConfigurationSection target) {
                    mergeConfigEntries(target, section);
                }
            } else if (existing == null) {
                current.set(key, entry.getValue());
            }
            var comments = defaults.getComments(key);
            if (!comments.isEmpty()) current.setComments(key, comments);
            var inlineComments = defaults.getInlineComments(key);
            if (!inlineComments.isEmpty()) current.setInlineComments(key, inlineComments);
        }
    }

    public void onEnable() {
        owner.saveDefaultConfig();
        // One-time migration of the previous Hammer default; preserve subsequent edits.
        if(!getConfig().getBoolean("migration.hammer-one-second",false)){
            if(getConfig().getInt("motion-weapons.hammer.cooldown-ticks",80)==80)
                getConfig().set("motion-weapons.hammer.cooldown-ticks",20);
            getConfig().set("migration.hammer-one-second",true);
            owner.saveConfig();
        }
        DamageSettings.upgradeOnce(owner);
        mergeJapaneseConfigComments();
        itemKey = new NamespacedKey(owner, "funnel_weapon");
        displayKey = new NamespacedKey(owner, "funnel_drone_display");
        variantKey = new NamespacedKey(owner, "funnel_variant");
        formationKey = new NamespacedKey(owner, "funnel_formation");
        finFormationKey = new NamespacedKey(owner, "fin_funnel_formation");
        try {
            Path folder = owner.getDataFolder().toPath();
            Files.createDirectories(folder);
            packPath = folder.resolve("FunnelArmor-pack.zip");
            try (InputStream stream = getResource("funnel-pack.zip")) {
                if (stream == null) throw new IOException("Bundled funnel-pack.zip not found");
                packBytes = stream.readAllBytes();
                Path temp = Files.createTempFile(folder, "pack-", ".tmp");
                try {
                    Files.write(temp, packBytes);
                    Files.move(temp, packPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                            java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } finally { Files.deleteIfExists(temp); }
            }

            sha1 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(packBytes));
            startHttp();
        } catch (Exception ex) {
            if (hotStart) throw new IllegalStateException("Resource pack initialization failed", ex);
            owner.getLogger().severe("Resource pack initialization failed: " + ex.getMessage());
        }
        Bukkit.getPluginManager().registerEvents(this, owner);
        if (!hotStart) cleanupOrphans();
        aerialCombat = new AerialCombat(owner, displayKey);
        aerialCombat.start();
        twinBusterCombat = new TwinBusterCombat(owner);
        twinBusterCombat.start();
        gnSwordCombat = new GnSwordCombat(owner);
        gnSwordCombat.start();
        gnSwordIICombat = new GnSwordIICombat(owner);
        gnSwordIICombat.start();
        meleeCombat = new GundamMeleeCombat(owner);
        meleeCombat.start();
        brauBroWaistCannons = new BrauBroWaistCannons(owner);
        brauBroWaistCannons.start();
        heavyWeapons = new GundamHeavyWeapons(owner);
        heavyWeapons.start();
        advancedWeapons = new GundamAdvancedWeapons(owner);
        advancedWeapons.start();
        fieldEquipment = new GundamFieldEquipment(owner);
        fieldEquipment.start();
        motionWeapons=new GundamMotionWeapons(owner);
        motionWeapons.start();
        Bukkit.getScheduler().runTaskTimer(owner,WeaponCooldowns::refreshOnline,1L,5L);
        Bukkit.getScheduler().runTaskTimer(owner, this::updateDrones, 10L, Math.max(1L, getConfig().getLong("drones.update-ticks", 2L)));
        Bukkit.getScheduler().runTaskTimer(owner, this::updateShields, 1L, 1L);
        // Refresh previously issued equipment when it is in a player's inventory.
        Bukkit.getScheduler().runTaskTimer(owner, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) refreshControllerIcons(player);
        }, 20L, 40L);
        if (owner.getCommand("funnel") != null) {
            owner.getCommand("funnel").setExecutor(this);
            owner.getCommand("funnel").setTabCompleter(this);
        }
        startWiki();
        owner.getLogger().info("FunnelArmor " + owner.getPluginMeta().getVersion()
                + " ready. Built-in resource pack SHA1: " + sha1);
    }
    private PlugWikiClient wiki;

    private void startWiki() {
        String root = getConfig().getString("wiki-root", "FunnelArmor");
        if (root == null || root.isBlank()) return;
        try {
            wiki = new PlugWikiClient(owner, root);
            wiki.publishResources();
            owner.getServer().getScheduler().runTask(owner, this::updateWiki);
        } catch (RuntimeException ex) {
            owner.getLogger().warning("[PlugWiki] 掲載を開始できませんでした: " + ex.getMessage());
        }
    }

    private void updateWiki() {
        if (wiki == null) return;
        try {
            if (!wiki.isAvailable()) return;
            var cfg = getConfig();
            wiki.putPage("設定一覧", "# ファンネルの設定\n\n共通ビームの設定値です。専用の性能を持つ装備もあります。\n\n"
                + "| 項目 | 設定値 |\n|:--|--:|\n"
                + "| ダメージ | " + DamageSettings.read(cfg,"beam.damage",0.5) + " HP |\n"
                + "| 射程 | " + cfg.getDouble("beam.range",32.0) + " ブロック |\n"
                + "| 再使用間隔 | " + Math.max(1,cfg.getInt("beam.cooldown-ticks",12)) / 20.0 + " 秒 |\n"
                + "| フィン先端の開き | " + FinTipAngleSetting.effective(cfg.get("fin-barrier.fin-tip-open-degrees")) + "° |\n");
        } catch (RuntimeException ex) {
            owner.getLogger().warning("[PlugWiki] 一覧を更新できませんでした: " + ex.getMessage());
        }
    }

    public void onDisable() {
        RifleLight.clear();
        if (wiki != null) { wiki.close(); wiki = null; }
        if (aerialCombat != null) aerialCombat.stop();
        if (twinBusterCombat != null) twinBusterCombat.stop();
        if (gnSwordCombat != null) gnSwordCombat.stop();
        if (gnSwordIICombat != null) gnSwordIICombat.stop();
        if (meleeCombat != null) meleeCombat.stop();
        if (brauBroWaistCannons != null) brauBroWaistCannons.stop();
        if (heavyWeapons != null) heavyWeapons.stop();
        if (advancedWeapons != null) advancedWeapons.stop();
        if (fieldEquipment != null) fieldEquipment.stop();
        if (motionWeapons != null) motionWeapons.stop();
        lastObservedPackStatus.clear();
        if (httpServer != null) httpServer.stop(0);
        lastShots.clear();
        shieldToggleTicks.clear();
        shieldProgress.clear();
        shotAnimationStart.clear();
        shotAimTargets.clear();
        for (UUID uuid : new ArrayList<>(qubeleyAttacks.keySet())) stopQubeleyAttack(uuid);
        for (UUID uuid : new ArrayList<>(qubeleyAttackDisplays.keySet())) stopQubeleyAttack(uuid);
        qubeleyToggleTicks.clear();
        qubeleyCooldowns.clear();
        shieldCooldowns.clear();
        finBarrierCooldowns.clear();
        finBarrierHealth.clear();
        shieldHealth.clear();
        for (UUID uuid : new ArrayList<>(shieldGuards)) stopShield(uuid);
        for (UUID uuid : new ArrayList<>(finBarrierGuards)) stopFinBarrier(uuid);
        for (UUID uuid : new ArrayList<>(finBarrierDisplays.keySet())) stopFinBarrier(uuid);
        for (UUID uuid : new ArrayList<>(finGlassDisplays.keySet())) stopFinBarrier(uuid);
        for (UUID uuid : new ArrayList<>(shieldDisplays.keySet())) removeShieldDisplays(uuid);
        for (UUID uuid : new ArrayList<>(activeDrones.keySet())) removeDrones(uuid);
    }
    private void startHttp() {
        if (httpServer != null) httpServer.stop(0);
        httpServer = null;
        // GitHub raw, Releases or another external download host requires no
        // inbound HTTP listener (and no port forwarding) on the Paper machine.
        if (usesGithubRaw() || usesGitHubReleases()
                || !getConfig().getBoolean("pack.embedded-http.enabled", false)
                || packBytes == null
                || !getConfig().getString("pack.external-url", "").isBlank()
                || !getConfig().getString("pack.external-base-url", "").isBlank()) return;
        try {
            String bind = getConfig().getString("pack.embedded-http.bind-host", "0.0.0.0");
            int port = getConfig().getInt("pack.embedded-http.port", 8765);
            httpServer = HttpServer.create(new InetSocketAddress(bind, port), 0);
            httpServer.createContext("/funnel-pack.zip", exchange -> {
                try {
                    if (!"GET".equals(exchange.getRequestMethod()) && !"HEAD".equals(exchange.getRequestMethod())) {
                        exchange.sendResponseHeaders(405, -1); return;
                    }
                    exchange.getResponseHeaders().set("Content-Type", "application/zip");
                    exchange.getResponseHeaders().set("Cache-Control", "no-cache");
                    if ("HEAD".equals(exchange.getRequestMethod())) {
                        exchange.getResponseHeaders().set("Content-Length", Integer.toString(packBytes.length));
                        exchange.sendResponseHeaders(200, -1);
                    } else {
                        owner.getLogger().info("Resource-pack download: " + exchange.getRemoteAddress() + " requested " + exchange.getRequestURI());
                        exchange.sendResponseHeaders(200, packBytes.length);
                        exchange.getResponseBody().write(packBytes);
                    }
                } finally { exchange.close(); }
            });
            httpServer.start();
            owner.getLogger().info("Pack HTTP listening on " + bind + ":" + port + " (configured URL: " + publicUrl() + ")");
        } catch (IOException ex) {
            owner.getLogger().warning("Cannot start pack HTTP server: " + ex.getMessage());
            httpServer = null;
        }
    }
    private boolean usesGithubRaw() {
        // Default true even if the server has an old config.yml.
        // Explicit external URLs always take precedence.
        return getConfig().getBoolean("pack.github-raw.enabled", true)
                && getConfig().getString("pack.external-url", "").isBlank()
                && getConfig().getString("pack.external-base-url", "").isBlank();
    }
    private boolean usesGitHubReleases() {
        return !usesGithubRaw()
                && getConfig().getBoolean("pack.github-releases.enabled", true)
                && getConfig().getString("pack.external-url", "").isBlank()
                && getConfig().getString("pack.external-base-url", "").isBlank();
    }
    private String publicUrl() {
        return publicUrl(null);
    }
    private String publicUrl(Player player) {
        String external = getConfig().getString("pack.external-url", "").trim();
        if (!external.isEmpty()) return external;
        String externalBase = getConfig().getString("pack.external-base-url", "").trim();
        if (!externalBase.isEmpty()) return ResourcePackUrl.fromBase(externalBase, sha1);
        if (usesGithubRaw()) {
            return ResourcePackUrl.githubRaw(
                    getConfig().getString("pack.github-raw.repository", "a-server-dev/FunnelArmor"),
                    sha1);
        }
        if (usesGitHubReleases()) {
            return ResourcePackUrl.githubRelease(
                    getConfig().getString("pack.github-releases.repository", "a-server-dev/FunnelArmor"),
                    sha1);
        }
        String host = getConfig().getString("pack.embedded-http.public-host", "auto").trim();
        if (host.equalsIgnoreCase("auto") || host.isBlank()) {
            // This is the hostname the player used to connect. It avoids accidentally
            // sending 127.0.0.1 to players who connected using a remote address.
            java.net.InetSocketAddress virtualHost = player == null ? null : player.getVirtualHost();
            if (virtualHost != null && virtualHost.getHostString() != null && !virtualHost.getHostString().isBlank()) {
                host = virtualHost.getHostString();
            } else {
                host = "127.0.0.1";
            }
        }
        if (host.contains(":") && !host.startsWith("[")) host = "[" + host + "]";
        return "http://" + host + ":" + getConfig().getInt("pack.embedded-http.port", 8765) + "/funnel-pack.zip";
    }
    private boolean applyPack(Player player) {
        if (sha1 == null) { player.sendMessage("§cリソースパックが生成されていません。"); return false; }
        if (!usesGithubRaw() && !usesGitHubReleases()
                && getConfig().getString("pack.external-url", "").isBlank()
                && getConfig().getString("pack.external-base-url", "").isBlank()
                && httpServer == null) {
            player.sendMessage("§cパック配信サーバーが起動していません。plugins/FunnelArmor/FunnelArmor-pack.zip を手動適用してください。");
            return false;
        }
        String url;
        try {
            url = publicUrl(player);
        } catch (IllegalArgumentException ex) {
            player.sendMessage("§cリソースパックの公開URL設定が不正です: " + ex.getMessage());
            owner.getLogger().warning("Invalid resource-pack URL: " + ex.getMessage());
            return false;
        }
        player.setResourcePack(url, sha1, getConfig().getBoolean("pack.require", false),
                Component.text("ファンネル用3Dモデルを表示するリソースパックです。"));
        // player.sendMessage("§bファンネルのパックを要求しました: §7" + url);
        // owner.getLogger().info("Requested resource pack for " + player.getName() + " from " + url);
        if (url.contains("127.0.0.1") && player.getAddress() != null
                && !player.getAddress().getAddress().isLoopbackAddress()) {
            player.sendMessage("§e警告: URLが127.0.0.1です。別PCの場合は config.yml の pack.embedded-http.public-host にサーバーの到達可能なホスト名/IPを設定してください。");
        }
        return true;
    }
    private ItemStack weapon(int variant) {
        if (variant < 1 || variant > 4) throw new IllegalArgumentException("Invalid drone variant");
        ItemStack stack = new ItemStack(Material.LEATHER_HORSE_ARMOR);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text("§b◆ " + switch (variant) {
            case 1 -> "フィン・ファンネル（6基）";
            case 2 -> "重装ファンネル（6基）";
            case 3 -> "キュベレイ・ビット（12基）";
            default -> "シールド・ファンネル（3基）";
        }));
        meta.lore(controllerLore(variant, variant == 1 ? "格納" : "周回"));
        meta.setItemModel(new NamespacedKey("funnel", switch (variant) {
            case 1 -> "funnel_drone_1";
            case 3 -> "funnel_drone_3";
            case 4 -> "funnel_drone_4";
            default -> "funnel_drone_2"; // legacy prototype retained for existing items only
        }));
        meta.getPersistentDataContainer().set(variantKey, PersistentDataType.INTEGER, variant);
        meta.getPersistentDataContainer().set(formationKey, PersistentDataType.STRING, FormationMode.ORBIT.id());
        if (variant == 1) meta.getPersistentDataContainer().set(
                finFormationKey, PersistentDataType.STRING, FinFormationMode.STORED.id());
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }
    private boolean applyOfficialIcon(ItemStack item) {
        if (item == null || item.getType() != Material.LEATHER_HORSE_ARMOR || !item.hasItemMeta())
            return false;
        ItemMeta meta = item.getItemMeta();
        String desired = null;
        if (meta.getPersistentDataContainer().has(itemKey, PersistentDataType.BYTE)) {
            Integer variant = meta.getPersistentDataContainer().get(variantKey, PersistentDataType.INTEGER);
            if (variant != null) desired = switch (variant) {
                case 1 -> "funnel_drone_1";
                case 3 -> "funnel_drone_3";
                case 4 -> "funnel_drone_4";
                default -> null; // no migration for old prototype variant 2
            };
        } else if (meta.getPersistentDataContainer().has(
                new NamespacedKey(owner, "aerial_controller"), PersistentDataType.BYTE)) {
            desired = "aerial_v2_bit_01";
        }
        if (desired == null) return false;
        NamespacedKey expected = new NamespacedKey("funnel", desired);
        if (expected.equals(meta.getItemModel())) return false;
        meta.setItemModel(expected);
        item.setItemMeta(meta); // preserve all existing PDC and state
        return true;
    }

    private void refreshControllerIcons(Player player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            boolean iconChanged = applyOfficialIcon(item);
            boolean loreChanged = refreshEquipmentLore(item);
            if (iconChanged || loreChanged) inventory.setItem(slot, item);
        }
    }

    private final Map<String, List<Component>> catalogLore = new HashMap<>();

    private boolean refreshEquipmentLore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        List<Component> lore = currentEquipmentLore(item, meta);
        if (lore == null || lore.equals(meta.lore())) return false;
        meta.lore(lore);
        item.setItemMeta(meta);
        return true;
    }

    private List<Component> currentEquipmentLore(ItemStack item, ItemMeta meta) {
        var data = meta.getPersistentDataContainer();
        if (isWeapon(item)) {
            int variant = data.getOrDefault(variantKey, PersistentDataType.INTEGER, 1);
            String oldFormation = data.get(formationKey, PersistentDataType.STRING);
            var finMode = data.get(finFormationKey, PersistentDataType.STRING);
            String formation = variant == 1
                ? (finMode == null ? FinFormationMode.fromLegacy(oldFormation) : FinFormationMode.orDefault(finMode)).displayName()
                : FormationMode.forVariant(variant, oldFormation).displayName();
            return controllerLore(variant, formation);
        }
        if (data.has(new NamespacedKey(owner, "aerial_controller"), PersistentDataType.BYTE))
            return AerialCombat.lore(item.getType());
        if (data.has(new NamespacedKey(owner, "epyon_temporary_shield"), PersistentDataType.BYTE))
            return EpyonOffhand.shieldLore();
        if (data.has(new NamespacedKey(owner, "twin_buster_weapon"), PersistentDataType.BYTE))
            return twinBusterCombat.lore(item);
        if (data.has(new NamespacedKey(owner, "gn_sword_v_weapon"), PersistentDataType.BYTE))
            return gnSwordCombat.lore(item);
        if (data.has(new NamespacedKey(owner, "gn_sword_ii_weapon"), PersistentDataType.BYTE))
            return gnSwordIICombat.lore(item);

        String type = null;
        if (data.has(new NamespacedKey(owner, "beam_saber_weapon"), PersistentDataType.BYTE)) type = "saber";
        else if (data.has(new NamespacedKey(owner, "heat_hawk_weapon"), PersistentDataType.BYTE)) type = "hawk";
        else if (data.has(new NamespacedKey(owner, "brau_bro_controller"), PersistentDataType.BYTE)) type = "brau";
        else {
            for (String key : List.of("heavy_weapon_type", "advanced_weapon", "motion_weapon", "field_equipment")) {
                type = data.get(new NamespacedKey(owner, key), PersistentDataType.STRING);
                if (type != null) break;
            }
        }
        if (type == null || !FunnelGiftCatalog.ALL.contains(type)) return null;
        return catalogLore.computeIfAbsent(type, key -> createGift(key).getItemMeta().lore());
    }

    private boolean isWeapon(ItemStack stack) {
        return stack != null && stack.getType() == Material.LEATHER_HORSE_ARMOR && stack.hasItemMeta()
                && stack.getItemMeta().getPersistentDataContainer().has(itemKey, PersistentDataType.BYTE);
    }
    private int selectedVariant(Player player) {
        ItemStack stack = player.getInventory().getItemInMainHand();
        if (!isWeapon(stack)) return 0;
        Integer variant = stack.getItemMeta().getPersistentDataContainer().get(variantKey, PersistentDataType.INTEGER);
        return variant == null ? 1 : Math.max(1, Math.min(4, variant));
    }
    private FormationMode selectedFormation(Player player) {
        ItemStack stack = player.getInventory().getItemInMainHand();
        if (!isWeapon(stack)) return FormationMode.ORBIT;
        String saved = stack.getItemMeta().getPersistentDataContainer()
                .get(formationKey, PersistentDataType.STRING);
        return FormationMode.forVariant(selectedVariant(player), saved);
    }
    private FinFormationMode selectedFinFormation(Player player) {
        ItemStack stack = player.getInventory().getItemInMainHand();
        if (!isWeapon(stack) || selectedVariant(player) != 1) return FinFormationMode.STORED;
        var pdc = stack.getItemMeta().getPersistentDataContainer();
        String saved = pdc.get(finFormationKey, PersistentDataType.STRING);
        if (saved != null) return FinFormationMode.orDefault(saved);
        return FinFormationMode.fromLegacy(pdc.get(formationKey, PersistentDataType.STRING));
    }

    private List<Component> controllerLore(int variant, String formation) {
        return List.of(
            Component.text("§b右クリック: ビーム攻撃"),
            Component.text("§dしゃがみ＋右クリック: 陣形切替"),
            controllerActionLore(variant),
            Component.text("§7現在の陣形: " + formation + "（" + droneCount(variant) + "基）"));
    }

    private Component controllerActionLore(int variant) {
        return Component.text(switch (variant) {
            case 1 -> "§7持ち替えキー: 4基で三角錐バリアを展開 / 収納";
            case 3 -> "§7持ち替えキー: 最寄りのモブを12基で追撃 / 帰還";
            case 4 -> "§7持ち替えキー: シールドの展開 / 収納";
            default -> "§7射程32 / ダメージ0.5HP";
        });
    }

    private void changeFinFormation(Player player, FinFormationMode mode) {
        ItemStack stack = player.getInventory().getItemInMainHand();
        if (!isWeapon(stack) || selectedVariant(player) != 1) return;
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(finFormationKey, PersistentDataType.STRING, mode.id());
        meta.lore(controllerLore(1, mode.displayName()));
        stack.setItemMeta(meta);
        player.getInventory().setItemInMainHand(stack);
    }

    private void changeFormation(Player player, FormationMode mode) {
        ItemStack stack = player.getInventory().getItemInMainHand();
        if (!isWeapon(stack)) {
            player.sendMessage("§cファンネルをメインハンドに持ってください。");
            return;
        }
        int variant = selectedVariant(player);
        if (!mode.availableFor(variant)) {
            player.sendMessage("§cキュベレイ・ビットは螺旋陣形に対応していません。");
            return;
        }
        ItemMeta meta = stack.getItemMeta();
        meta.getPersistentDataContainer().set(formationKey, PersistentDataType.STRING, mode.id());
        meta.lore(controllerLore(variant, mode.displayName()));
        stack.setItemMeta(meta);
        player.getInventory().setItemInMainHand(stack);
        // player.sendMessage("§bファンネル展開モード: §f" + mode.displayName());
    }
    private int displayedVariant(ItemDisplay display) {
        ItemStack stack = display.getItemStack();
        if (stack == null || !stack.hasItemMeta()) return 0;
        Integer variant = stack.getItemMeta().getPersistentDataContainer().get(variantKey, PersistentDataType.INTEGER);
        return variant == null ? 0 : variant;
    }
    private void cleanupOrphans() {
        for (World world : Bukkit.getWorlds()) {
            for (ItemDisplay display : world.getEntitiesByClass(ItemDisplay.class)) {
                if (display.getPersistentDataContainer().has(displayKey, PersistentDataType.BYTE)) display.remove();
            }
            for (BlockDisplay display : world.getEntitiesByClass(BlockDisplay.class)) {
                if (display.getPersistentDataContainer().has(displayKey, PersistentDataType.BYTE)) display.remove();
            }
        }
    }
    private void removeDrones(UUID uuid) {
        List<ItemDisplay> displays = activeDrones.remove(uuid);
        if (displays == null) return;
        for (ItemDisplay d : displays) if (d.isValid()) d.remove();
    }
    private boolean finBarrierActive(Player player) {
        return player.isOnline() && !player.isDead() && selectedVariant(player) == 1
                && finBarrierGuards.contains(player.getUniqueId())
                && finBarrierProgress.getOrDefault(player.getUniqueId(), 0.0) >= 0.999;
    }
    private void stopFinBarrier(UUID id) {
        finBarrierHealth.remove(id);
        finBarrierGuards.remove(id);
        finBarrierProgress.remove(id);
        finBarrierYaws.remove(id);
        List<ItemDisplay> old = finBarrierDisplays.remove(id);
        if (old != null) for (ItemDisplay d : old) if (d.isValid()) d.remove();
        removeFinGlass(id);
        finBarrierToggleTicks.remove(id);
    }
    /** Uses the plugin-wide monotonic tick, never world time, for cooldowns. */
    private long remainingCooldown(Map<UUID, Long> cooldowns, UUID id) {
        return Math.max(0L, cooldowns.getOrDefault(id, 0L) - animationTick);
    }
    private void showBarrierCooldown(Player player, long remaining) {
        player.sendActionBar(Component.text("§cバリア冷却中: あと "
                + ((remaining + 19) / 20) + "秒"));
    }
    private void toggleFinBarrier(Player player) {
        if (selectedVariant(player) != 1) {
            player.sendMessage("§cフィン・ファンネルをメインハンドに持ってください。");
            return;
        }
        UUID id = player.getUniqueId();
        if (!finBarrierGuards.contains(id)) {
            long remaining = remainingCooldown(finBarrierCooldowns, id);
            if (remaining > 0) { showBarrierCooldown(player, remaining); return; }
        }
        long tick = player.getWorld().getGameTime();
        Long prev = finBarrierToggleTicks.get(id);
        if (prev != null && tick >= prev && tick - prev < 5) return;
        finBarrierToggleTicks.put(id, tick);
        boolean deployed = FinBarrierToggleState.toggle(finBarrierGuards, id);
        if (deployed) {
            finBarrierYaws.putIfAbsent(id, player.getLocation().getYaw());
            finBarrierHealth.put(id, new BarrierDurability.State(0, 0));
        } else finBarrierHealth.remove(id);
        updateFinBarrierDisplays(player, finBarrierProgress.getOrDefault(id, 0.0));
    }
    private Location finBarrierFrame(Player player) {
        Location frame = player.getLocation();
        frame.setYaw(finBarrierYaws.getOrDefault(player.getUniqueId(), frame.getYaw()));
        return frame;
    }

    private Location finBarrierLocation(Player player, int i, double progress) {
        FinBarrierGeometry.Point pose = FinBarrierGeometry.pose(i, progress);
        Location point = finBarrierFrame(player);
        double yaw = Math.toRadians(point.getYaw());
        point.add(Math.cos(yaw) * pose.right() - Math.sin(yaw) * pose.forward(),
                pose.up(), Math.sin(yaw) * pose.right() + Math.cos(yaw) * pose.forward());
        point.setYaw(0);
        point.setPitch(0);
        return point;
    }

    private static final int FIN_BARRIER_DISPLAYS = FinBarrierGeometry.VERTICES.size() * 3;

    private void updateFinBarrierDisplays(Player player, double progress) {
        UUID id = player.getUniqueId();
        List<ItemDisplay> displays = finBarrierDisplays.get(id);
        boolean rebuild = displays == null || displays.size() != FIN_BARRIER_DISPLAYS;
        if (!rebuild) for (ItemDisplay d : displays) {
            if (!d.isValid() || d.getWorld() != player.getWorld()) { rebuild = true; break; }
        }
        if (rebuild) {
            List<ItemDisplay> old = finBarrierDisplays.remove(id);
            if (old != null) for (ItemDisplay d : old) if (d.isValid()) d.remove();
            List<ItemDisplay> created = new ArrayList<>(FIN_BARRIER_DISPLAYS);
            try {
                for (int slot = 0; slot < FIN_BARRIER_DISPLAYS; slot++) {
                    final int finIndex = slot / 3;
                    final String model = "funnel_drone_1_barrier_" + switch (slot % 3) {
                                case 0 -> "upper";
                                case 1 -> "lower";
                                default -> "core";
                            };
                    ItemDisplay display = player.getWorld().spawn(
                            finBarrierLocation(player, finIndex, progress),
                            ItemDisplay.class, d -> {
                        ItemStack stack = new ItemStack(Material.LEATHER_HORSE_ARMOR);
                        ItemMeta meta = stack.getItemMeta();
                        meta.setItemModel(new NamespacedKey("funnel", model));
                        meta.getPersistentDataContainer().set(
                                variantKey, PersistentDataType.INTEGER, 1);
                        stack.setItemMeta(meta);
                        d.setItemStack(stack);
                        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                        d.setPersistent(false);
                        d.setGravity(false);
                        d.setInvulnerable(true);
                        d.setTeleportDuration(1);
                        d.setInterpolationDuration(1);
                        d.getPersistentDataContainer().set(
                                displayKey, PersistentDataType.BYTE, (byte) 1);
                    });
                    created.add(display);
                }
                finBarrierDisplays.put(id, created);
                displays = created;
            } catch (RuntimeException ex) {
                for (ItemDisplay d : created) if (d.isValid()) d.remove();
                stopFinBarrier(id);
                owner.getLogger().warning("Fin barrier display failed: " + ex.getMessage());
                return;
            }
        }
        float scale = (float) Math.max(0.1, Math.min(3.0,
                getConfig().getDouble("drones.model-scale", 1.45)));
        // Signed: positive opens in the corrected direction; negative reverses.
        double opening = FinTipAngleSetting.effective(
                getConfig().get("fin-barrier.fin-tip-open-degrees"));
        float yaw = finBarrierFrame(player).getYaw();
        for (int vertex = 0; vertex < FinBarrierGeometry.VERTICES.size(); vertex++) {
            Location location = finBarrierLocation(player, vertex, progress);
            Quaternionf emitter = FinBarrierGeometry.emitterRotation(vertex, yaw);
            for (int part = 0; part < 3; part++) {
                ItemDisplay display = displays.get(vertex * 3 + part);
                var arm = part == 2 ? new FinBarrierGeometry.ArmPose(0, 0, 0)
                        : FinBarrierGeometry.armPose(part == 0, progress, opening, scale);
                display.teleport(location);
                display.setTransformation(new Transformation(
                        FinBarrierGeometry.emitterOffset(emitter, scale, arm),
                        new Quaternionf(emitter).rotateZ((float) Math.toRadians(arm.angleDegrees())),
                        new Vector3f(scale, scale, scale), new Quaternionf()));
            }
        }
    }
    private void removeFinGlass(UUID id) {
        List<ItemDisplay> old = finGlassDisplays.remove(id);
        if (old != null) for (ItemDisplay pane : old) if (pane.isValid()) pane.remove();
    }

    private void updateFinGlass(Player player) {
        UUID id = player.getUniqueId();
        if (!getConfig().getBoolean("fin-barrier.glass-enabled", true)) {
            removeFinGlass(id);
            return;
        }
        List<ItemDisplay> current = finGlassDisplays.get(id);
        if (current == null || current.stream().anyMatch(d -> !d.isValid() || d.getWorld() != player.getWorld())) {
            removeFinGlass(id);
            current = new ArrayList<>(FinBarrierGeometry.FACES.size());
            try {
                ItemStack stack = new ItemStack(Material.PAPER);
                ItemMeta meta = stack.getItemMeta();
                meta.setItemModel(new NamespacedKey("funnel", "fin_barrier_face"));
                stack.setItemMeta(meta);
                for (var face : FinBarrierGeometry.FACES) {
                    current.add(player.getWorld().spawn(player.getLocation(), ItemDisplay.class, d -> {
                        d.setItemStack(stack);
                        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                        d.setBrightness(new Display.Brightness(15, 15));
                        d.setGravity(false);
                        d.setInvulnerable(true);
                        d.setPersistent(false);
                        d.setTeleportDuration(1);
                        d.setInterpolationDuration(1);
                        d.getPersistentDataContainer().set(displayKey, PersistentDataType.BYTE, (byte) 1);
                    }));
                }
                finGlassDisplays.put(id, current);
            } catch (RuntimeException ex) {
                for (ItemDisplay panel : current) if (panel.isValid()) panel.remove();
                owner.getLogger().warning("Cannot create fin-barrier faces: " + ex.getMessage());
                return;
            }
        }
        List<Location> vertices = new ArrayList<>(FinBarrierGeometry.VERTICES.size());
        for (int i = 0; i < FinBarrierGeometry.VERTICES.size(); i++)
            vertices.add(finBarrierLocation(player, i, 1));
        for (int i = 0; i < FinBarrierGeometry.FACES.size(); i++) {
            var face = FinBarrierGeometry.FACES.get(i);
            Location origin = vertices.get(face.first()).clone();
            Vector x = vertices.get(face.second()).toVector().subtract(origin.toVector());
            Vector y = vertices.get(face.third()).toVector().subtract(origin.toVector());
            Vector normal = x.clone().crossProduct(y).normalize();
            // Map the texture's unit triangle to the actual three emitters.
            origin.setYaw(0);
            origin.setPitch(0);
            ItemDisplay panel = current.get(i);
            panel.teleport(origin);
            panel.setTransformationMatrix(new Matrix4f().set(
                    (float) x.getX(), (float) x.getY(), (float) x.getZ(), 0,
                    (float) y.getX(), (float) y.getY(), (float) y.getZ(), 0,
                    (float) normal.getX(), (float) normal.getY(), (float) normal.getZ(), 0,
                    0, 0, 0, 1));
        }
        if (animationTick % 4 != 0) return;
        var pink = new Particle.DustOptions(Color.fromRGB(250, 134, 251), .65f);
        for (int i = 0; i < vertices.size(); i++) {
            Location start = vertices.get(i);
            for (int j = i + 1; j < vertices.size(); j++) {
                Vector edge = vertices.get(j).toVector().subtract(start.toVector());
                for (int step = 0; step < 12; step++)
                    player.getWorld().spawnParticle(Particle.DUST,
                            start.clone().add(edge.clone().multiply(step / 12.0)), 1, 0, 0, 0, 0, pink);
            }
        }
    }
    private boolean finBarrierIntersects(Player player, Projectile projectile) {
        Vector motion = projectile.getVelocity();
        if (motion.lengthSquared() < 1.0e-8) return false;
        Location base = finBarrierFrame(player);
        double yaw = Math.toRadians(base.getYaw());
        Vector right = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
        Vector front = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Vector rel = projectile.getLocation().toVector().subtract(base.toVector());
        Vector from = rel.clone().subtract(motion);
        Vector to = rel.clone().add(motion.clone().multiply(1.5));
        return Double.isFinite(FinBarrierGeometry.entryT(
                from.dot(right), from.getY(), from.dot(front),
                to.dot(right), to.getY(), to.dot(front)));
    }
    private void updateFinBarriers() {
        Set<UUID> tracked = new HashSet<>(finBarrierGuards);
        tracked.addAll(finBarrierDisplays.keySet());
        for (UUID id : tracked) {
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline() || player.isDead() || selectedVariant(player) != 1) {
                stopFinBarrier(id);
                continue;
            }
            boolean opening = finBarrierGuards.contains(id);
            double previous = finBarrierProgress.getOrDefault(id, 0.0);
            int duration = Math.max(1, Math.min(60, getConfig().getInt(
                    opening ? "fin-barrier.deploy-ticks" : "fin-barrier.retract-ticks", 10)));
            double progress = FinBarrierGeometry.approach(previous, opening, duration);
            finBarrierProgress.put(id, progress);
            if (!opening && progress <= 0) { stopFinBarrier(id); continue; }
            updateFinBarrierDisplays(player, progress);
            if (!finBarrierActive(player)) {
                removeFinGlass(id);
                continue;
            }
            updateFinGlass(player);
            for (Projectile projectile : player.getWorld().getNearbyEntitiesByType(
                    Projectile.class, player.getLocation(), 4.0, 4.0, 4.0)) {
                if (!projectile.isValid() || projectile.getShooter() == player) continue;
                if (finBarrierIntersects(player, projectile)) interceptProjectile(player, projectile);
            }
        }
    }
    private boolean shieldActive(Player player) {
        return player.isOnline() && !player.isDead() && selectedVariant(player) == 4
                && shieldGuards.contains(player.getUniqueId())
                && shieldProgress.getOrDefault(player.getUniqueId(), 0.0) >= 0.999;
    }
    private void removeShieldDisplays(UUID uuid) {
        List<ItemDisplay> displays = shieldDisplays.remove(uuid);
        if (displays == null) return;
        for (ItemDisplay display : displays) if (display.isValid()) display.remove();
    }
    private void stopShield(UUID uuid) {
        shieldHealth.remove(uuid);
        shieldGuards.remove(uuid);
        shieldProgress.remove(uuid);
        removeShieldDisplays(uuid);
    }
    private void toggleShield(Player player) {
        if (selectedVariant(player) != 4) {
            player.sendMessage("§cユニコーン風シールドファンネルをメインハンドに持ってください。");
            return;
        }
        UUID id = player.getUniqueId();
        if (!shieldGuards.contains(id)) {
            long remaining = remainingCooldown(shieldCooldowns, id);
            if (remaining > 0) { showBarrierCooldown(player, remaining); return; }
        }
        long tick = player.getWorld().getGameTime();
        Long last = shieldToggleTicks.get(player.getUniqueId());
        if (last != null && tick >= last && tick - last < 5) return;
        shieldToggleTicks.put(player.getUniqueId(), tick);
        if (shieldGuards.contains(player.getUniqueId())) {
            shieldGuards.remove(player.getUniqueId());
            shieldHealth.remove(player.getUniqueId());
            // player.sendMessage("§7シールドファンネルを収納します。");
        } else {
            shieldGuards.add(player.getUniqueId());
            shieldHealth.put(player.getUniqueId(), new BarrierDurability.State(0, 0));
            shieldProgress.putIfAbsent(player.getUniqueId(), 0.0);
            // Spawn behind the shoulders, then glide forward over several ticks.
            updateShieldDisplays(player, shieldProgress.get(player.getUniqueId()));
            // player.sendMessage("§b3枚のシールドファンネルを前方に展開します。");
        }
    }
    private Location shieldLocation(Player player, int index, double progress) {
        double yaw = Math.toRadians(player.getLocation().getYaw());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);
        ShieldAnimationGeometry.Pose pose = ShieldAnimationGeometry.pose(index, progress);
        Location pos = player.getLocation().add(
                rightX * pose.right() + forwardX * pose.forward(),
                pose.up(), rightZ * pose.right() + forwardZ * pose.forward());
        // v0.7.1 model was shown back-to-front with +180. Use the opposite side.
        // If a user-defined model swaps faces, this offset is configurable.
        pos.setYaw(player.getLocation().getYaw()
                + (float) getConfig().getDouble("shield.facing-yaw-offset", 0.0)
                + (float) pose.yawOffset());
        pos.setPitch(0);
        return pos;
    }
    private void updateShieldDisplays(Player player, double progress) {
        UUID id = player.getUniqueId();
        List<ItemDisplay> displays = shieldDisplays.get(id);
        boolean respawn = displays == null || displays.size() != 3;
        if (!respawn) for (ItemDisplay d : displays) {
            if (!d.isValid() || d.getWorld() != player.getWorld()) { respawn = true; break; }
        }
        if (respawn) {
            removeShieldDisplays(id);
            List<ItemDisplay> created = new ArrayList<>(3);
            try {
                for (int i = 0; i < 3; i++) {
                    final int index = i;
                    ItemDisplay display = player.getWorld().spawn(shieldLocation(player, index, progress), ItemDisplay.class, d -> {
                        ItemStack item = new ItemStack(Material.LEATHER_HORSE_ARMOR);
                        ItemMeta meta = item.getItemMeta();
                        meta.setItemModel(new NamespacedKey("funnel", "funnel_drone_4"));
                        meta.getPersistentDataContainer().set(variantKey, PersistentDataType.INTEGER, 4);
                        item.setItemMeta(meta);
                        d.setItemStack(item);
                        d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                        float scale = (float) Math.max(0.1, Math.min(3.0,
                                getConfig().getDouble("drones.model-scale", 1.45) * 1.1));
                        d.setTransformation(new Transformation(new Vector3f(0, 0, 0),
                                new AxisAngle4f(), new Vector3f(scale, scale, scale), new AxisAngle4f()));
                        d.setPersistent(false);
                        d.setGravity(false);
                        d.setInvulnerable(true);
                        // One-tick interpolation avoids trailing noticeably behind the moving player.
                        d.setTeleportDuration(1);
                        d.setInterpolationDuration(1);
                        d.getPersistentDataContainer().set(displayKey, PersistentDataType.BYTE, (byte) 1);
                    });
                    created.add(display);
                }
                shieldDisplays.put(id, created);
                displays = created;
            } catch (RuntimeException ex) {
                for (ItemDisplay d : created) if (d.isValid()) d.remove();
                stopShield(id);
                owner.getLogger().warning("Failed to spawn shield funnels: " + ex.getMessage());
                return;
            }
        }
        for (int i = 0; i < 3; i++) {
            ItemDisplay display = displays.get(i);
            ShieldAnimationGeometry.Pose pose = ShieldAnimationGeometry.pose(i, progress);
            display.teleport(shieldLocation(player, i, progress));
            float scale = (float) Math.max(0.1, Math.min(3.0,
                    getConfig().getDouble("drones.model-scale", 1.45) * 1.1));
            display.setTransformation(new Transformation(new Vector3f(0, 0, 0),
                    new AxisAngle4f((float) Math.toRadians(pose.rollDegrees()), 0f, 0f, 1f),
                    new Vector3f(scale, scale, scale), new AxisAngle4f()));
        }
    }
    private boolean shieldIntersects(Player player, Projectile projectile) {
        Vector motion = projectile.getVelocity();
        if (motion.lengthSquared() < 1.0e-6) return false;
        Location owner = player.getLocation();
        double yaw = Math.toRadians(owner.getYaw());
        Vector front = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Vector right = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
        Vector relative = projectile.getLocation().toVector().subtract(owner.toVector());
        Vector from = relative.clone().subtract(motion);
        Vector to = relative.clone().add(motion.clone().multiply(1.5));
        return ShieldGuardGeometry.intercepts(
                from.dot(right), from.getY(), from.dot(front),
                to.dot(right), to.getY(), to.dot(front));
    }
    private void registerBarrierHit(Player player, double incomingDamage) {
        UUID id = player.getUniqueId();
        Map<UUID, BarrierDurability.State> states;
        boolean fin = finBarrierActive(player);
        if (fin) states = finBarrierHealth;
        else if (shieldActive(player)) states = shieldHealth;
        else return;
        double damage = Double.isFinite(incomingDamage)
                ? Math.max(0.0, incomingDamage) : 0.0;
        BarrierDurability.State next = states.getOrDefault(id,
                new BarrierDurability.State(0, 0)).absorb(damage);
        states.put(id, next);
        int maxHits = Math.max(1, getConfig().getInt("barrier-durability.max-hits", 5));
        double maxDamage = Math.max(0.1, getConfig().getDouble(
                "barrier-durability.max-absorbed-damage", 20.0));
        if (next.broken(maxHits, maxDamage)) {
            long until = animationTick + Math.max(1,
                    getConfig().getInt("barrier-durability.cooldown-ticks", 200));
            if (fin) {
                finBarrierGuards.remove(id);
                finBarrierHealth.remove(id);
                finBarrierCooldowns.put(id, until);
                WeaponCooldowns.show(player,"fin",until-animationTick);
            } else {
                shieldGuards.remove(id);
                shieldHealth.remove(id);
                shieldCooldowns.put(id, until);
                WeaponCooldowns.show(player,"shield",until-animationTick);
            }
            player.getWorld().playSound(player.getLocation(), Sound.ITEM_SHIELD_BREAK, 0.9f, 1.05f);
            player.sendMessage("§cバリア耐久限界！ §7(" + next.hits() + "回 / "
                    + String.format(Locale.ROOT, "%.1f", next.totalDamage()) + "ダメージ)");
        }
    }
    private void interceptProjectile(Player player, Projectile projectile) {
        double estimated = projectile instanceof AbstractArrow arrow
                ? arrow.getDamage() : 0.0;
        interceptProjectile(player, projectile, estimated);
    }
    private void interceptProjectile(Player player, Projectile projectile, double damage) {
        if (!projectile.isValid()) return;
        Location hit = projectile.getLocation();
        projectile.remove();
        player.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, hit, 9, 0.18, 0.18, 0.18, 0.04);
        player.getWorld().playSound(hit, Sound.ITEM_SHIELD_BLOCK, 0.6f, 1.3f);
        registerBarrierHit(player, damage);
    }
    private void updateShields() {
        animationTick++;
        updateFinBarriers();
        updateQubeleyAttacks();
        Set<UUID> tracked = new HashSet<>(shieldGuards);
        tracked.addAll(shieldDisplays.keySet());
        for (UUID uuid : tracked) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null || !player.isOnline() || player.isDead() || selectedVariant(player) != 4) {
                stopShield(uuid);
                continue;
            }
            boolean opening = shieldGuards.contains(uuid);
            double previous = shieldProgress.getOrDefault(uuid, 0.0);
            int duration = Math.max(1, Math.min(60, getConfig().getInt(
                    opening ? "shield.deploy-ticks" : "shield.retract-ticks", 12)));
            double progress = ShieldAnimationGeometry.approach(previous, opening, duration);
            shieldProgress.put(uuid, progress);
            if (!opening && progress <= 0.0) {
                stopShield(uuid);
                continue;
            }
            updateShieldDisplays(player, progress);
            if (!shieldActive(player)) continue;
            for (Projectile projectile : player.getWorld().getNearbyEntitiesByType(
                    Projectile.class, player.getLocation(), 5.0, 3.5, 5.0)) {
                if (!projectile.isValid() || projectile.getShooter() == player) continue;
                if (shieldIntersects(player, projectile)) interceptProjectile(player, projectile);
            }
        }
        // Remove completed recoil animations; one tick update cadence.
        shotAnimationStart.entrySet().removeIf(entry -> animationTick - entry.getValue() > 8);
        shotAimTargets.keySet().removeIf(uuid -> !shotAnimationStart.containsKey(uuid));
    }
    @EventHandler(ignoreCancelled = true)
    public void onProjectileDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || !(event.getDamager() instanceof Projectile projectile)
                || projectile.getShooter() == player) return;
        if (finBarrierActive(player)) {
            if (finBarrierIntersects(player, projectile)) {
                double incoming = event.getFinalDamage();
                event.setCancelled(true);
                interceptProjectile(player, projectile, incoming);
                return;
            }
        }
        if (!shieldActive(player)) return;
        double yaw = Math.toRadians(player.getLocation().getYaw());
        Vector front = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
        Vector relative = projectile.getLocation().toVector().subtract(player.getLocation().toVector());
        if (ShieldGuardGeometry.blocksImpact(relative.dot(front), projectile.getVelocity().dot(front))) {
            double incoming = event.getFinalDamage();
            event.setCancelled(true);
            interceptProjectile(player, projectile, incoming);
        }
    }

    /** Direct strikes are absorbed by the active barrier (front-facing for Unicorn). */
    @EventHandler(ignoreCancelled = true)
    public void onMeleeDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || event.getDamager() instanceof Projectile
                || event.getDamager() == player) return;
        boolean blocked = finBarrierActive(player);
        if (!blocked && shieldActive(player)) {
            Vector facing = player.getLocation().getDirection().setY(0);
            Vector source = event.getDamager().getLocation().toVector()
                    .subtract(player.getLocation().toVector()).setY(0);
            blocked = facing.lengthSquared() > 1.0e-6 && source.dot(facing) >= 0;
        }
        if (!blocked) return;
        double damage = event.getFinalDamage();
        event.setCancelled(true);
        registerBarrierHit(player, damage);
        player.getWorld().playSound(player.getLocation(),
                Sound.ITEM_SHIELD_BLOCK, 0.55f, 1.1f);
    }


    /** Swap-hands input: pick a mob within eight blocks, or return active bits. */
    private void toggleQubeleyAttack(Player player) {
        if (selectedVariant(player) != 3) return;
        UUID id = player.getUniqueId();
        long tick = player.getWorld().getGameTime();
        Long previous = qubeleyToggleTicks.get(id);
        if (previous != null && tick >= previous && tick - previous < 5) return;
        qubeleyToggleTicks.put(id, tick);

        QubeleyAttackState existing = qubeleyAttacks.get(id);
        if (existing != null) {
            beginQubeleyReturn(id, player);
            return;
        }
        long remaining = remainingCooldown(qubeleyCooldowns, id);
        if (remaining > 0) {
            player.sendActionBar(Component.text("§cキュベレイ・ビット冷却中: あと "
                    + ((remaining + 19) / 20) + "秒"));
            return;
        }
        // Config controls the lock-on search distance.
        double range = Math.max(1.0, Math.min(128.0,
                getConfig().getDouble("qubeley.target-range", 8.0)));
        Mob closest = null;
        double best = range * range;
        for (Mob mob : player.getWorld().getNearbyEntitiesByType(
                Mob.class, player.getLocation(), range, range, range)) {
            if (!mob.isValid() || mob.isDead()) continue;
            double distance = mob.getLocation().distanceSquared(player.getLocation());
            if (distance < best) { best = distance; closest = mob; }
        }
        if (closest == null) {
            return;
        }
        long seed = id.getMostSignificantBits()
                ^ id.getLeastSignificantBits()
                ^ closest.getUniqueId().getLeastSignificantBits()
                ^ animationTick * 0x9e3779b97f4a7c15L;
        removeDrones(id);
        qubeleyAttacks.put(id, new QubeleyAttackState(
                closest.getUniqueId(), animationTick, seed, player.getLocation()));
    }

    /** Turn target pursuit into an animated return without firing extra beams. */
    private void beginQubeleyReturn(UUID id, Player player) {
        QubeleyAttackState state = qubeleyAttacks.get(id);
        if (state == null || state.returningAt >= 0) return;
        state.returningAt = animationTick;
        int returnTicks = Math.max(1, Math.min(40,
                getConfig().getInt("qubeley.return-ticks", 10)));
        List<ItemDisplay> displays = qubeleyAttackDisplays.get(id);
        if (displays == null) return;
        for (int i = 0; i < displays.size(); i++) {
            ItemDisplay bit = displays.get(i);
            if (!bit.isValid() || bit.getWorld() != player.getWorld()) continue;
            double angle = (Math.PI * 2.0 * i) / 12.0;
            Location home = player.getLocation().clone().add(
                    Math.cos(angle) * 0.5, 1.4 + (i % 3) * 0.12,
                    Math.sin(angle) * 0.5);
            bit.setTeleportDuration(returnTicks);
            bit.teleport(home);
        }
    }

    /** Called when a return finishes or pursuit is forcibly interrupted. */
    private void finishQubeleyAttack(UUID id) {
        if (qubeleyAttacks.containsKey(id)) {
            qubeleyCooldowns.put(id, animationTick + Math.max(1,
                    getConfig().getInt("qubeley.cooldown-ticks", 200)));
            Player p=Bukkit.getPlayer(id);if(p!=null)WeaponCooldowns.show(p,"qubeley",qubeleyCooldowns.get(id)-animationTick);
        }
        stopQubeleyAttack(id);
    }

    private void stopQubeleyAttack(UUID id) {
        qubeleyAttacks.remove(id);
        List<ItemDisplay> old = qubeleyAttackDisplays.remove(id);
        if (old != null) for (ItemDisplay d : old) if (d.isValid()) d.remove();
    }

    private List<ItemDisplay> spawnQubeleyAttackDisplays(
            Player player, Mob target, QubeleyAttackState state) {
        List<ItemDisplay> created = new ArrayList<>(12);
        try {
            for (int index = 0; index < 12; index++) {
                final int slot = index;
                // During deployment these positions start by the player,
                // then move toward the selected mob over several ticks.
                Location pos = qubeleyAttackLocation(target, slot, state);
                ItemDisplay d = player.getWorld().spawn(pos, ItemDisplay.class, display -> {
                    ItemStack item = new ItemStack(Material.LEATHER_HORSE_ARMOR);
                    ItemMeta meta = item.getItemMeta();
                    meta.setItemModel(new NamespacedKey("funnel", "funnel_drone_3"));
                    meta.getPersistentDataContainer().set(
                            variantKey, PersistentDataType.INTEGER, 3);
                    item.setItemMeta(meta);
                    display.setItemStack(item);
                    display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    float scale = droneVisualScale(3);
                    display.setTransformation(new Transformation(new Vector3f(),
                            new AxisAngle4f(), new Vector3f(scale,scale,scale),
                            new AxisAngle4f()));
                    display.setPersistent(false);
                    display.setGravity(false);
                    display.setInvulnerable(true);
                    display.setTeleportDuration(1);
                    display.setInterpolationDuration(1);
                    display.getPersistentDataContainer().set(
                            displayKey, PersistentDataType.BYTE, (byte) 1);
                });
                created.add(d);
            }
        } catch (RuntimeException ex) {
            for (ItemDisplay d : created) if (d.isValid()) d.remove();
            throw ex;
        }
        return created;
    }

    private Location qubeleyAttackLocation(
            Mob target, int index, QubeleyAttackState state) {
        QubeleyAttackGeometry.Position offset = QubeleyAttackGeometry.position(
                index, animationTick - state.beganAt, state.motionSeed);
        Location center = target.getLocation().add(0,
                Math.max(0.5, target.getHeight() * 0.55), 0);
        Location destination = center.clone().add(
                offset.x(), offset.y(), offset.z());
        QubeleyAttackGeometry.Position launchOffset =
                QubeleyAttackGeometry.launchOffset(index,
                        state.launchOrigin.getYaw());
        Location origin = state.launchOrigin.clone().add(
                launchOffset.x(), launchOffset.y(), launchOffset.z());
        long elapsed = animationTick - state.beganAt;
        QubeleyAttackGeometry.Position path =
                QubeleyAttackGeometry.flightPosition(
                        new QubeleyAttackGeometry.Position(
                                origin.getX(), origin.getY(), origin.getZ()),
                        new QubeleyAttackGeometry.Position(
                                destination.getX(), destination.getY(), destination.getZ()),
                        index, elapsed);
        Location pos = destination.clone();
        pos.setX(path.x());
        pos.setY(path.y());
        pos.setZ(path.z());
        Vector toward = center.toVector().subtract(pos.toVector());
        QubeleyAttackGeometry.Aim aim = QubeleyAttackGeometry.toward(
                toward.getX(), toward.getY(), toward.getZ());
        pos.setYaw(aim.yaw());
        pos.setPitch(aim.pitch());
        return pos;
    }

    private void updateQubeleyAttacks() {
        for (UUID id : new ArrayList<>(qubeleyAttacks.keySet())) {
            QubeleyAttackState state = qubeleyAttacks.get(id);
            if (state == null) continue;
            Player player = Bukkit.getPlayer(id);
            if (player == null || !player.isOnline() || player.isDead()
                    || selectedVariant(player) != 3) {
                finishQubeleyAttack(id);
                continue;
            }
            if (state.returningAt >= 0) {
                if (animationTick - state.returningAt >= Math.max(1, Math.min(40,
                        getConfig().getInt("qubeley.return-ticks", 10)))) {
                    finishQubeleyAttack(id);
                }
                continue;
            }
            if (animationTick - state.beganAt >= Math.max(1,
                    getConfig().getInt("qubeley.pursuit-ticks", 100))) {
                beginQubeleyReturn(id, player);
                continue;
            }
            Entity entity = Bukkit.getEntity(state.targetId);
            if (!(entity instanceof Mob target) || !target.isValid() || target.isDead()
                    || target.getWorld() != player.getWorld()) {
                beginQubeleyReturn(id, player);
                continue;
            }
            double range = Math.max(1.0, Math.min(128.0,
                    getConfig().getDouble("qubeley.target-range", 8.0)));
            if (target.getLocation().distanceSquared(player.getLocation()) > range * range) {
                beginQubeleyReturn(id, player);
                continue;
            }
            List<ItemDisplay> displays = qubeleyAttackDisplays.get(id);
            boolean broken = displays == null || displays.size() != 12;
            if (!broken) for (ItemDisplay d : displays) {
                if (!d.isValid() || d.getWorld() != player.getWorld()) {
                    broken = true;
                    break;
                }
            }
            if (broken) {
                stopQubeleyAttackDisplays(id);
                try {
                    displays = spawnQubeleyAttackDisplays(player, target, state);
                    qubeleyAttackDisplays.put(id, displays);
                } catch (RuntimeException ex) {
                    owner.getLogger().warning("Qubeley attack displays failed: " + ex.getMessage());
                    finishQubeleyAttack(id);
                    continue;
                }
            }
            for (int i = 0; i < 12; i++) {
                ItemDisplay bit = displays.get(i);
                bit.setInterpolationDuration(1);
                bit.teleport(qubeleyAttackLocation(target, i, state));
            }

            // The first beam cannot fire while the twelve bits are still
            // flying away from the player toward their target positions.
            if (!QubeleyAttackGeometry.allArrived(
                    animationTick - state.beganAt)) continue;
            int interval = Math.max(2, Math.min(60,
                    getConfig().getInt("qubeley.fire-interval-ticks", 8)));
            if (animationTick - state.lastShotTick < interval) continue;
            int shooterIndex = state.nextShooter++ % 12;
            state.lastShotTick = animationTick;
            ItemDisplay shooter = displays.get(shooterIndex);
            // Snap the firing bit's muzzle onto the current mob location
            // on the exact tick of the beam, including vertical pitch.
            Location aim = target.getLocation().add(
                    0, Math.max(0.5, target.getHeight() * 0.55), 0);
            Location pose = shooter.getLocation();
            Vector aimVector = aim.toVector().subtract(pose.toVector());
            QubeleyAttackGeometry.Aim shootingAim = QubeleyAttackGeometry.toward(
                    aimVector.getX(), aimVector.getY(), aimVector.getZ());
            pose.setYaw(shootingAim.yaw());
            pose.setPitch(shootingAim.pitch());
            shooter.setInterpolationDuration(0);
            shooter.teleport(pose);
            // Start the visible beam at the cone's forward tip, not its center.
            Location muzzle = pose.clone().add(
                    aimVector.clone().normalize().multiply(0.18));
            Vector beam = aim.toVector().subtract(muzzle.toVector());
            double length = beam.length();
            if (length <= 0.001) continue;
            Vector dir = beam.clone().multiply(1.0 / length);
            RayTraceResult wall = player.getWorld().rayTraceBlocks(
                    muzzle, dir, length, FluidCollisionMode.NEVER, true);
            if (wall != null && wall.getHitPosition().distanceSquared(
                    muzzle.toVector()) < length * length - 0.04) continue;
            Particle.DustOptions dust = new Particle.DustOptions(
                    Color.fromRGB(223, 65, 165), 1.0f);
            for (double distance = 0; distance <= length; distance += 0.45) {
                Vector point = muzzle.toVector().add(
                        dir.clone().multiply(distance));
                player.getWorld().spawnParticle(Particle.DUST,
                        point.getX(), point.getY(), point.getZ(),
                        1, 0, 0, 0, 0, dust);
            }
            player.getWorld().spawnParticle(Particle.END_ROD, aim,
                    3, 0.1, 0.1, 0.1, 0.0);
            ShotSound.BIT.play(muzzle, 1.14f);
            if (target.isValid() && !target.isDead()) {
                BeamDamage.hit(target, DamageSettings.read(getConfig(),"qubeley.damage",0.5), player);
            }
        }
    }

    private void stopQubeleyAttackDisplays(UUID id) {
        List<ItemDisplay> old = qubeleyAttackDisplays.remove(id);
        if (old != null) for (ItemDisplay d : old) if (d.isValid()) d.remove();
    }

    private boolean hasController(Player player) {
        return player.isOnline() && !player.isDead() && isWeapon(player.getInventory().getItemInMainHand());
    }
    private int droneCount(int variant) {
        return FormationGeometry.countForVariant(variant);
    }
    /** Use the same per-variant scale for deployed and pursuit displays. */
    private float droneVisualScale(int variant) {
        return DroneModelScale.forVariant(variant,
                getConfig().getDouble("drones.model-scale", 1.45),
                getConfig().getDouble("qubeley.model-scale-multiplier", 0.25));
    }
    private List<ItemDisplay> spawnDrones(Player player) {
        List<ItemDisplay> displays = new ArrayList<>(droneCount(selectedVariant(player)));
        try {
            final int number = selectedVariant(player);
            if (number == 0) return displays;
            for (int index = 0; index < droneCount(number); index++) {
                ItemDisplay d = player.getWorld().spawn(droneLocation(player, number, index), ItemDisplay.class, display -> {
                    ItemStack item = new ItemStack(Material.LEATHER_HORSE_ARMOR);
                    ItemMeta meta = item.getItemMeta();
                    meta.setItemModel(new NamespacedKey("funnel", number == 1
                            && selectedFinFormation(player) == FinFormationMode.STORED
                            ? "funnel_drone_1_folded" : "funnel_drone_" + number));
                    meta.getPersistentDataContainer().set(variantKey, PersistentDataType.INTEGER, number);
                    item.setItemMeta(meta);
                    display.setItemStack(item);
                    display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    float visualScale = droneVisualScale(number);
                    display.setTransformation(new Transformation(
                        new Vector3f(0, 0, 0), new AxisAngle4f(),
                        new Vector3f(visualScale, visualScale, visualScale), new AxisAngle4f()));
                    display.setPersistent(false);
                    display.setGravity(false);
                    display.setInvulnerable(true);
                    display.setTeleportDuration(Math.min(59, Math.max(0, getConfig().getInt("drones.teleport-duration", 2))));
                    display.setInterpolationDuration(2);
                    display.getPersistentDataContainer().set(displayKey, PersistentDataType.BYTE, (byte)1);
                });
                displays.add(d);
            }
        } catch (RuntimeException ex) {
            for (ItemDisplay d : displays) if (d.isValid()) d.remove();
            throw ex;
        }
        return displays;
    }
    private boolean separateFunnelFormation(Player player) {
        UUID id = player.getUniqueId();
        return switch (selectedVariant(player)) {
            case 1 -> finBarrierDisplays.containsKey(id);
            case 3 -> qubeleyAttacks.containsKey(id);
            case 4 -> shieldDisplays.containsKey(id);
            default -> false;
        };
    }

    private void updateDrones() {
        visualTick += Math.max(1L, getConfig().getLong("drones.update-ticks", 2L));
        for (UUID uuid : new ArrayList<>(activeDrones.keySet())) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || !hasController(p) || !getConfig().getBoolean("drones.enabled", true)
                    || separateFunnelFormation(p)) {
                removeDrones(uuid);
            }
        }
        if (!getConfig().getBoolean("drones.enabled", true)) return;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!hasController(p) || separateFunnelFormation(p)) continue;
            List<ItemDisplay> displays = activeDrones.get(p.getUniqueId());
            if (displays == null) {
                displays = spawnDrones(p);
                activeDrones.put(p.getUniqueId(), displays);
            }
            for (int i = 0; i < displays.size(); i++) {
                ItemDisplay d = displays.get(i);
                if (!d.isValid() || d.getWorld() != p.getWorld()
                        || displayedVariant(d) != selectedVariant(p)
                        || displays.size() != droneCount(selectedVariant(p))) {
                    removeDrones(p.getUniqueId());
                    break;
                }
                updateDroneModel(p, d);
                d.teleport(droneLocation(p, selectedVariant(p), i));
                updateGunAim(p, d, false);
            }
        }
    }
    private void updateDroneModel(Player player, ItemDisplay display) {
        int variant = selectedVariant(player);
        String name = variant == 1 && selectedFinFormation(player) == FinFormationMode.STORED
                ? "funnel_drone_1_folded" : "funnel_drone_" + variant;
        NamespacedKey expected = new NamespacedKey("funnel", name);
        ItemStack stack = display.getItemStack();
        if (stack == null || !stack.hasItemMeta()) return;
        ItemMeta meta = stack.getItemMeta();
        if (expected.equals(meta.getItemModel())) return;
        meta.setItemModel(expected);
        stack.setItemMeta(meta);
        display.setItemStack(stack);
    }

    private AxisAngle4f finFoldRotation() {
        return new AxisAngle4f((float) Math.toRadians(
                getConfig().getDouble("fin-funnel.folded-roll-degrees", 90.0)),
                0f, 0f, 1f);
    }

    /**
     * Variant 1: deployed fin funnel's beam emitter is on local -X.
     * Variant 4: unicorn shield gun barrels are on local -Y.
     * Both snap toward the actual ray-trace result on the click frame,
     * stay aimed through tick 3, and return to the normal formation by tick 8.
     * Stored variant-1 funnels instead rest horizontal and cannot shoot.
     */
    private void updateGunAim(Player player, ItemDisplay display, boolean snapNow) {
        int variant = selectedVariant(player);
        Vector target = (variant == 1 || variant == 4)
                ? shotAimTargets.get(player.getUniqueId()) : null;
        Long start = shotAnimationStart.get(player.getUniqueId());
        float scale = droneVisualScale(variant);
        AxisAngle4f rotation = new AxisAngle4f();
        if (variant == 1 && selectedFinFormation(player) == FinFormationMode.STORED) {
            rotation = finFoldRotation();
        } else if (target != null && start != null) {
            Vector toward = target.clone().subtract(display.getLocation().toVector());
            double weight = FunnelGunAim.aimWeight(animationTick - start);
            if (variant == 1) {
                FinFunnelGunAim.Rotation aim = FinFunnelGunAim.toward(
                        toward.getX(), toward.getY(), toward.getZ(),
                        display.getLocation().getYaw());
                rotation = new AxisAngle4f((float) (aim.radians() * weight),
                        (float) aim.axisX(), (float) aim.axisY(), (float) aim.axisZ());
            } else if (variant == 4) {
                FunnelGunAim.Rotation aim = FunnelGunAim.toward(
                        toward.getX(), toward.getY(), toward.getZ(),
                        display.getLocation().getYaw());
                rotation = new AxisAngle4f((float) (aim.radians() * weight),
                        (float) aim.axisX(), (float) aim.axisY(), (float) aim.axisZ());
            }
        }
        display.setInterpolationDuration(snapNow ? 0 : 2);
        display.setTransformation(new Transformation(
                new Vector3f(0, 0, 0), rotation,
                new Vector3f(scale, scale, scale), new AxisAngle4f()));
    }
    private Location droneLocation(Player p, int variant, int index) {
        double speed = getConfig().getDouble("drones.angular-speed", 0.055);
        double radius = getConfig().getDouble("drones.orbit-radius", 1.65);
        double height = getConfig().getDouble("drones.height", 1.55);
        double bob = getConfig().getDouble("drones.bob-amplitude", 0.22);
        FormationGeometry.Position pos = variant == 1
                ? FinFormationGeometry.position(selectedFinFormation(p), index,
                        visualTick, speed, radius, height, bob)
                : FormationGeometry.position(selectedFormation(p), variant, index,
                        visualTick, speed, radius, height, bob);
        double yaw = Math.toRadians(p.getLocation().getYaw());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);
        Location loc = p.getLocation().add(
                rightX * pos.right() + forwardX * pos.forward(),
                pos.up(),
                rightZ * pos.right() + forwardZ * pos.forward());
        Long shotStart = shotAnimationStart.get(p.getUniqueId());
        if (shotStart != null) {
            double pulse = ShieldAnimationGeometry.shotPulse(animationTick - shotStart);
            loc.add(forwardX * pulse * getConfig().getDouble("drones.shot-recoil-blocks", 0.38),
                    pulse * 0.12,
                    forwardZ * pulse * getConfig().getDouble("drones.shot-recoil-blocks", 0.38));
        }
        if (variant == 1) {
            loc.setYaw(FinFunnelOrientation.finFormationYaw(
                    p.getLocation().getYaw(), selectedFinFormation(p),
                    pos.right(), pos.forward(),
                    getConfig().getDouble("fin-funnel.yaw-adjustment-degrees", 0.0)));
        } else {
            loc.setYaw(p.getLocation().getYaw() + (float) pos.yawOffset());
        }
        loc.setPitch(variant == 4 ? -12f : 0f);
        return loc;
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) {
        lastObservedPackStatus.remove(e.getPlayer().getUniqueId());
        stopShield(e.getPlayer().getUniqueId());
        stopFinBarrier(e.getPlayer().getUniqueId());
        finishQubeleyAttack(e.getPlayer().getUniqueId());
        qubeleyToggleTicks.remove(e.getPlayer().getUniqueId());
        shieldToggleTicks.remove(e.getPlayer().getUniqueId());
        shotAnimationStart.remove(e.getPlayer().getUniqueId());
        shotAimTargets.remove(e.getPlayer().getUniqueId());
        removeDrones(e.getPlayer().getUniqueId());
    }
    @EventHandler public void onChangedWorld(PlayerChangedWorldEvent e) {
        stopFinBarrier(e.getPlayer().getUniqueId());
        stopShield(e.getPlayer().getUniqueId());
        finishQubeleyAttack(e.getPlayer().getUniqueId());
        removeDrones(e.getPlayer().getUniqueId());
        shotAnimationStart.remove(e.getPlayer().getUniqueId());
    }
    @EventHandler public void onDeath(PlayerDeathEvent e) {
        stopFinBarrier(e.getEntity().getUniqueId());
        stopShield(e.getEntity().getUniqueId());
        finishQubeleyAttack(e.getEntity().getUniqueId());
        removeDrones(e.getEntity().getUniqueId());
        shotAnimationStart.remove(e.getEntity().getUniqueId());
        shotAimTargets.remove(e.getEntity().getUniqueId());
    }
    @EventHandler public void onPack(PlayerResourcePackStatusEvent e) {
        lastObservedPackStatus.put(e.getPlayer().getUniqueId(), e.getStatus().name());
        // owner.getLogger().info("Resource pack " + e.getPlayer().getName() + ": " + e.getStatus());
        switch (e.getStatus()) {
            case SUCCESSFULLY_LOADED -> { /* e.getPlayer().sendMessage("§a[FunnelArmor] リソースパックの適用に成功しました。"); */ }
            case FAILED_DOWNLOAD -> {
                e.getPlayer().sendMessage("§c[FunnelArmor] リソースパックのダウンロードに失敗しました。/funnel status のURLとクライアントのlogs/latest.logを確認してください。");
                owner.getLogger().warning("Resource-pack download failed for " + e.getPlayer().getName()
                        + ". Check public URL with /funnel status, and ask the player for client latest.log.");
            }
            case DECLINED -> e.getPlayer().sendMessage("§e[FunnelArmor] リソースパックが拒否されました。サーバー一覧のリソースパック設定を確認してください。");
            default -> { }
        }
    }
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwapController(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (player.isDead()) return;
        switch (selectedVariant(player)) {
            case 1 -> toggleFinBarrier(player);
            case 3 -> toggleQubeleyAttack(player);
            case 4 -> toggleShield(player);
            default -> { return; }
        }
        event.setCancelled(true);
    }

    @EventHandler public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getHand() != EquipmentSlot.HAND ||
                !isWeapon(event.getPlayer().getInventory().getItemInMainHand())) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (player.isSneaking()) {
            if (selectedVariant(player) == 1)
                changeFinFormation(player, selectedFinFormation(player).next());
            else changeFormation(player, selectedFormation(player)
                    .nextForVariant(selectedVariant(player)));
            return;
        }
        if (selectedVariant(player) == 3 && qubeleyAttacks.containsKey(player.getUniqueId())) return;
        if (selectedVariant(player) == 1 && (selectedFinFormation(player) == FinFormationMode.STORED
                || finBarrierDisplays.containsKey(player.getUniqueId()))) return;
        long tick = Bukkit.getCurrentTick();
        int cooldown = Math.max(1, getConfig().getInt("beam.cooldown-ticks", 12));
        Long previous = lastShots.get(player.getUniqueId());
        if (previous != null && tick >= previous && tick - previous < cooldown) return;
        lastShots.put(player.getUniqueId(), tick);
        shotAnimationStart.put(player.getUniqueId(), animationTick);
        fire(player);
    }
    private double firstBeamShieldHit(Player shooter, Location eye, Vector dir, double length) {
        double closest = Double.POSITIVE_INFINITY;
        Player closestOwner = null;
        if (length <= 0) return closest;
        Vector a = eye.toVector();
        Vector b = a.clone().add(dir.clone().multiply(length));
        for (Player owner : Bukkit.getOnlinePlayers()) {
            if (owner == shooter || owner.getWorld() != shooter.getWorld() || owner.isDead()) continue;
            Location origin = owner.getLocation();
            double yaw = Math.toRadians(origin.getYaw());
            Vector right = new Vector(Math.cos(yaw), 0, Math.sin(yaw));
            Vector front = new Vector(-Math.sin(yaw), 0, Math.cos(yaw));
            Vector ra = a.clone().subtract(origin.toVector());
            Vector rb = b.clone().subtract(origin.toVector());
            double aR = ra.dot(right), aF = ra.dot(front), aY = ra.getY();
            double bR = rb.dot(right), bF = rb.dot(front), bY = rb.getY();
            if (shieldActive(owner) && ShieldGuardGeometry.intercepts(aR, aY, aF, bR, bY, bF)) {
                double t = (aF - ShieldGuardGeometry.PLANE_DISTANCE) / (aF - bF);
                double hit = t * length;
                if (hit < closest) { closest = hit; closestOwner = owner; }
            }
            if (finBarrierActive(owner)) {
                double finYaw = Math.toRadians(finBarrierFrame(owner).getYaw());
                Vector finRight = new Vector(Math.cos(finYaw), 0, Math.sin(finYaw));
                Vector finFront = new Vector(-Math.sin(finYaw), 0, Math.cos(finYaw));
                double t = FinBarrierGeometry.entryT(ra.dot(finRight), aY, ra.dot(finFront),
                        rb.dot(finRight), bY, rb.dot(finFront));
                double hit = t * length;
                if (Double.isFinite(hit) && hit < closest) {
                    closest = hit;
                    closestOwner = owner;
                }
            }
        }
        if (closestOwner != null)
            registerBarrierHit(closestOwner, DamageSettings.read(getConfig(),"beam.damage",0.5));
        return closest;
    }

    private void fire(Player player) {
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        double range = getConfig().getDouble("beam.range", 32.0);
        RayTraceResult blockHit = world.rayTraceBlocks(eye, dir, range, FluidCollisionMode.NEVER, true);
        double blockDist = blockHit == null ? range : Math.sqrt(eye.toVector().distanceSquared(blockHit.getHitPosition()));
        RayTraceResult entityHit = world.rayTraceEntities(eye, dir, blockDist, 0.3,
                entity -> entity instanceof LivingEntity && entity != player && !entity.isDead());
        double dist = entityHit == null ? blockDist : eye.toVector().distance(entityHit.getHitPosition());
        double interception = firstBeamShieldHit(player, eye, dir, dist);
        boolean blockedByBarrier = Double.isFinite(interception) && interception <= dist + 1.0e-6;
        if (blockedByBarrier) dist = Math.max(0, interception);
        Vector target = eye.toVector().add(dir.clone().multiply(dist));
        if (selectedVariant(player) == 1 || selectedVariant(player) == 4) {
            shotAimTargets.put(player.getUniqueId(), target.clone());
            // Aim immediately during the click rather than waiting for the
            // normal 2-tick drone position refresh.
            List<ItemDisplay> firingDisplays = activeDrones.get(player.getUniqueId());
            if (firingDisplays != null) {
                for (ItemDisplay display : firingDisplays) {
                    if (display.isValid() && display.getWorld() == player.getWorld()) {
                        updateGunAim(player, display, true);
                    }
                }
            }
        } else {
            shotAimTargets.remove(player.getUniqueId());
        }
        double step = Math.max(0.1, getConfig().getDouble("beam.particle-step", 0.45));
        Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(75,224,255), 1.1f);
        List<ItemDisplay> drones = activeDrones.get(player.getUniqueId());
        int variant = selectedVariant(player);
        int count = droneCount(variant);
        for (int i = 0; i < count; i++) {
            Vector start = drones != null && drones.size() == count && drones.get(i).isValid()
                ? drones.get(i).getLocation().toVector()
                : droneLocation(player, variant, i).toVector();
            Vector beam = target.clone().subtract(start);
            double len = beam.length();
            for (double t=0; t<=len; t+=step) {
                Vector point = start.clone().add(beam.clone().multiply(t/Math.max(len,0.0001)));
                world.spawnParticle(Particle.DUST, point.getX(), point.getY(), point.getZ(), 1, 0,0,0,0, dust);
                if (t > 60) break;
            }
        }
        world.spawnParticle(Particle.END_ROD,target.getX(),target.getY(),target.getZ(),8,0.15,0.15,0.15,0.02);
        ShotSound.BIT.play(eye, .94f);
        if (blockedByBarrier) {
            world.spawnParticle(Particle.ELECTRIC_SPARK, target.getX(), target.getY(), target.getZ(),
                    10, 0.12, 0.12, 0.12, 0.04);
            world.playSound(target.toLocation(world), Sound.ITEM_SHIELD_BLOCK, 0.6f, 1.35f);
            return;
        }
        Entity hit = entityHit == null ? null : entityHit.getHitEntity();
        if (hit instanceof LivingEntity living) BeamDamage.hit(living,
                DamageSettings.read(getConfig(),"beam.damage",0.5), player);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command,
                                      String alias, String[] args) {
        if (!command.getName().equalsIgnoreCase("funnel")) return List.of();
        // Never disclose admin-only actions or offer player targets to non-admins.
        List<String> online = Bukkit.getOnlinePlayers().stream()
                .map(Player::getName).toList();
        return FunnelTabSuggestions.complete(args, FunnelCommandAccess.access(sender),
                sender instanceof Player,
                sender instanceof Player p ? selectedVariant(p) : 0, online);
    }

    private ItemStack createGift(String type) {
        return switch (type) {
            case "1" -> weapon(1);
            case "3" -> weapon(3);
            case "4" -> weapon(4);
            case "aerial" -> aerialCombat.giftItem();
            case "brau" -> brauBroWaistCannons.giftItem();
            case "buster" -> twinBusterCombat.giftItem();
            case "saber", "hawk" -> meleeCombat.giftItem(type);
            case "atomic", "mace", "satellite" -> heavyWeapons.giftItem(type);
            case "epyon", "heavyarms", "freedom" -> advancedWeapons.giftItem(type);
            case "hammer", "destiny" -> motionWeapons.giftItem(type);
            case "akatsuki", "waverider", "dendrobium", "basejabber", "crossbone", "sniper", "godfinger" -> fieldEquipment.giftItem(type);
            default -> throw new IllegalArgumentException("Unknown equipment type: " + type);
        };
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        FunnelCommandAccess.Access access=FunnelCommandAccess.access(sender);
        if (!access.permits(args)) {
            sender.sendMessage("§cこの/funnelコマンドを使用する権限がありません。");
            return true;
        }
        if (args.length == 0) {
            if(!access.admin()){
                if(access.pack())sender.sendMessage("§b/funnel pack");
                if(access.status())sender.sendMessage("§b/funnel status §7| §b/funnel <装備名> status");
                if(access.use())sender.sendMessage("§b/funnel formation <...> §7| §b/funnel shield §7| §b/funnel barrier");
                return true;
            }
            sender.sendMessage("§b/funnel give all [player]"
                + " §7| §b/funnel pack [player] §7| §b/funnel <装備名> status"
                + " §7| §b/funnel formation <...> §7| §b/funnel reload §7| §b/funnel status");
            return true;
        }
        if (args[0].equalsIgnoreCase("brau")) return brauBroWaistCannons.command(sender, args);
        if (GundamMotionWeapons.TYPES.contains(args[0].toLowerCase(Locale.ROOT))) return motionWeapons.command(sender,args);
        String equipmentType = args[0].toLowerCase(Locale.ROOT);
        if (GundamFieldEquipment.Kind.find(equipmentType) != null)
            return fieldEquipment.command(sender, equipmentType);
        if (GundamAdvancedWeapons.TYPES.contains(args[0].toLowerCase(Locale.ROOT))) return advancedWeapons.command(sender,args);
        if (args[0].equalsIgnoreCase("atomic") || args[0].equalsIgnoreCase("mace")
                || args[0].equalsIgnoreCase("satellite"))
            return heavyWeapons.command(sender, args);
        if (args[0].equalsIgnoreCase("aerial")) return aerialCombat.command(sender, args);
        if (args[0].equalsIgnoreCase("buster")) return twinBusterCombat.command(sender, args);
        if (args[0].equalsIgnoreCase("gn") || args[0].equalsIgnoreCase("gnv")) return gnSwordCombat.command(sender, args);
        if (args[0].equalsIgnoreCase("gn2")) return gnSwordIICombat.command(sender, args);
        if (args[0].equalsIgnoreCase("saber")) return meleeCombat.command(sender, args, "saber");
        if (args[0].equalsIgnoreCase("hawk")) return meleeCombat.command(sender, args, "hawk");
        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "give" -> {
                if (args.length < 2 || args.length > 3) {
                    sender.sendMessage("§c指定: /funnel give all [player]");
                    return true;
                }
                String kind = args[1].toLowerCase(Locale.ROOT);
                if (!FunnelGiftCatalog.supported(kind)) {
                    sender.sendMessage("§c対象が不明です。/funnel give all [player]");
                    return true;
                }
                Player target = args.length == 3 ? Bukkit.getPlayerExact(args[2])
                    : sender instanceof Player player ? player : null;
                if (target == null) {
                    sender.sendMessage("§c対象プレイヤーが見つかりません。コンソールでは [player] を指定してください。");
                    return true;
                }
                List<ItemStack> gifts = new ArrayList<>();
                for (String type : FunnelGiftCatalog.ALL) gifts.add(createGift(type));
                target.getInventory().addItem(gifts.toArray(ItemStack[]::new))
                    .values().forEach(overflow ->
                        target.getWorld().dropItemNaturally(target.getLocation(), overflow));
                sender.sendMessage("§a" + target.getName() + " に "
                    + gifts.size() + " 種類の装備（" + kind + "）を配布しました。");
            }
            case "formation" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§c展開モード変更はプレイヤーのみ利用できます。");
                    return true;
                }
                if (!hasController(player)) {
                    sender.sendMessage("§cファンネルをメインハンドに持ってください。");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("§b現在の展開: §f" + (selectedVariant(player) == 1
                            ? selectedFinFormation(player).displayName() : selectedFormation(player).displayName()));
                    sender.sendMessage(selectedVariant(player) == 1
                            ? "§7/stored 格納 /orbit 周回 /wings 左右展開 /rear 背面 /front 前方 /spiral 螺旋"
                            : selectedVariant(player) == 3
                                ? "§7/orbit 周回 /wings 左右展開 /rear 背面 /front 前方"
                                : "§7/orbit 周回 /wings 左右展開 /rear 背面 /front 前方 /spiral 螺旋");
                    sender.sendMessage(selectedVariant(player) == 3
                            ? "§7/funnel formation <orbit|wings|rear|front|next>"
                            : "§7/funnel formation <orbit|wings|rear|front|spiral|next>");
                    return true;
                }
                if (selectedVariant(player) == 1) {
                    FinFormationMode mode = args[1].equalsIgnoreCase("next")
                            ? selectedFinFormation(player).next() : FinFormationMode.parse(args[1]);
                    if (mode == null) {
                        sender.sendMessage("§c不明なフィン・ファンネル陣形です。stored / orbit / wings / rear / front / spiral");
                        return true;
                    }
                    changeFinFormation(player, mode);
                } else {
                    FormationMode mode = args[1].equalsIgnoreCase("next")
                            ? selectedFormation(player).nextForVariant(selectedVariant(player))
                            : FormationMode.parse(args[1]);
                    if (mode == null || !mode.availableFor(selectedVariant(player))) {
                        sender.sendMessage(selectedVariant(player) == 3
                                ? "§cキュベレイ・ビットの陣形: orbit / wings / rear / front（螺旋なし）"
                                : "§c不明な展開モードです。orbit / wings / rear / front / spiral");
                        return true;
                    }
                    changeFormation(player, mode);
                }
            }
            case "barrier" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cバリアはプレイヤー専用です。");
                    return true;
                }
                toggleFinBarrier(player);
            }
            case "shield" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cシールド防御はプレイヤー専用です。");
                    return true;
                }
                toggleShield(player);
            }
            case "pack" -> {
                Player target;
                if (args.length > 1) {
                    if (!FunnelCommandAccess.allowed(sender)) { sender.sendMessage("§c権限がありません。"); return true; }
                    target = Bukkit.getPlayerExact(args[1]);
                } else target = sender instanceof Player p ? p : null;
                if (target == null) { sender.sendMessage("§c対象プレイヤーが見つかりません。"); return true; }
                applyPack(target);
            }
            case "angle" -> {
                if (!FunnelCommandAccess.allowed(sender)) {
                    sender.sendMessage("§c権限がありません。");
                    return true;
                }
                if (args.length == 1) {
                    Object raw = getConfig().get("fin-barrier.fin-tip-open-degrees");
                    sender.sendMessage("§b現在のフィン先端角度: §f"
                            + FinTipAngleSetting.effective(raw)
                            + "° §7(config: " + raw + ")");
                    sender.sendMessage("§7/funnel angle <-15..15> で変更・保存できます。");
                    return true;
                }
                if (args.length != 2) {
                    sender.sendMessage("§c使用法: /funnel angle <-15..15>");
                    return true;
                }
                final double value;
                try {
                    value = FinTipAngleSetting.validate(args[1]);
                } catch (IllegalArgumentException ex) {
                    sender.sendMessage("§c角度は -15～15 の数値で指定してください。例: /funnel angle -6");
                    return true;
                }
                getConfig().set("fin-barrier.fin-tip-open-degrees", value);
                owner.saveConfig();
                updateWiki();
                sender.sendMessage("§aフィン先端角度を §f" + value
                        + "° §aに変更・保存しました（展開中のバリアにも反映）。");
            }
            case "reload" -> {
                if (!FunnelCommandAccess.allowed(sender)) { sender.sendMessage("§c権限がありません。"); return true; }
                owner.reloadConfig(); updateWiki(); startHttp();
                Object raw = getConfig().get("fin-barrier.fin-tip-open-degrees");
                sender.sendMessage("§a設定を再読み込みしました。フィン先端角度: §f"
                        + FinTipAngleSetting.effective(raw) + "° §7(config: " + raw + ")");
                sender.sendMessage("§7モデル変更はJAR更新とサーバー再起動が必要です。");
            }
            case "diagnose" -> {
                if (!FunnelCommandAccess.allowed(sender)) {
                    sender.sendMessage("§c権限がありません。"); return true;
                }
                if (!(sender instanceof Player p)) {
                    sender.sendMessage("§c/funnel diagnose はプレイヤーが実行してください。");
                    return true;
                }
                sender.sendMessage("§b[FunnelArmor診断] §f" + owner.getPluginMeta().getVersion());
                for (EquipmentSlot hand : List.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND)) {
                    ItemStack held = hand == EquipmentSlot.HAND
                            ? p.getInventory().getItemInMainHand()
                            : p.getInventory().getItemInOffHand();
                    ItemMeta meta = held.hasItemMeta() ? held.getItemMeta() : null;
                    String model = meta != null ? String.valueOf(meta.getItemModel()) : "none";
                    boolean legacy = isWeapon(held);
                    boolean aerial = meta != null && meta.getPersistentDataContainer().has(
                            new NamespacedKey(owner, "aerial_controller"), PersistentDataType.BYTE);
                    sender.sendMessage("§7" + hand + " §f" + held.getType() +
                            " §7model=§f" + model +
                            " §7legacy=§f" + legacy + " §7aerial=§f" + aerial);
                    if (meta != null) sender.sendMessage("§7PDC: §f" +
                            meta.getPersistentDataContainer().getKeys());
                }
                sender.sendMessage("§7Legacy variant (main): §f" + selectedVariant(p));
                sender.sendMessage("§7Last observed pack event: §f" +
                        lastObservedPackStatus.getOrDefault(p.getUniqueId(), "none/unknown"));
                sender.sendMessage("§7Server pack SHA1: §f" + sha1);
            }
            case "status" -> {
                sender.sendMessage("§bFunnelArmor version: §f" + owner.getPluginMeta().getVersion());
                Object raw = getConfig().get("fin-barrier.fin-tip-open-degrees");
                sender.sendMessage("§bFin tip angle: §f" + FinTipAngleSetting.effective(raw)
                        + "° §7(config: " + raw + ")");
                sender.sendMessage("§bPack SHA1: §f" + sha1);
                if(!access.admin())break;
                sender.sendMessage("§bPack URL: §f" + (sender instanceof Player p ? publicUrl(p) : publicUrl()));
                sender.sendMessage("§bConfigured public host: §f" + getConfig().getString("pack.embedded-http.public-host", "auto"));
                sender.sendMessage("§bPack bytes: §f" + (packBytes == null ? 0 : packBytes.length));
                sender.sendMessage("§bEmbedded HTTP: §f" + (httpServer == null ? "OFF" : "ON"));
                sender.sendMessage("§bPack file: §f" + packPath);
            }
            default -> sender.sendMessage("§c不明なサブコマンドです。");
        }
        return true;
    }
}
