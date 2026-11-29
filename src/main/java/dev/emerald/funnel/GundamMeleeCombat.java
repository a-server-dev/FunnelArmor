package dev.emerald.funnel;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.bukkit.Location;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.UUID;

/**
 * Vanilla resource-pack-powered melee weapons. All item IDs, state and models
 * are independent from the funnel, GN Sword V and Twin Buster Rifle systems.
 */
final class GundamMeleeCombat implements Listener {
    private enum Phase { OFF, EXTENDING, ACTIVE, RETRACTING }
    private record Transition(String itemId, boolean extending, long started) {}

    private final JavaPlugin plugin;
    private final NamespacedKey saberKey;
    private final NamespacedKey hawkKey;
    private final NamespacedKey uidKey;
    private final NamespacedKey saberPhaseKey;
    private final NamespacedKey saberStageKey;
    private final NamespacedKey hotKey;
    private final Map<UUID, Long> spinCooldowns = new HashMap<>();
    private final Set<UUID> spinDamage = new HashSet<>();
    private final Map<UUID, Transition> transitions = new HashMap<>();
    private final Map<UUID, Long> toggleCooldowns = new HashMap<>();
    private final Map<UUID, Long> saberHitCooldowns = new HashMap<>();
    private final Map<UUID, Long> hawkHitCooldowns = new HashMap<>();

    GundamMeleeCombat(JavaPlugin plugin) {
        this.plugin = plugin;
        saberKey = new NamespacedKey(plugin, "beam_saber_weapon");
        hawkKey = new NamespacedKey(plugin, "heat_hawk_weapon");
        uidKey = new NamespacedKey(plugin, "melee_weapon_id");
        saberPhaseKey = new NamespacedKey(plugin, "saber_phase");
        saberStageKey = new NamespacedKey(plugin, "saber_stage");
        hotKey = new NamespacedKey(plugin, "hawk_heated");
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getScheduler().runTaskTimer(plugin, this::update, 1L, 1L);
    }

    void stop() {
        for (Player player : Bukkit.getOnlinePlayers()) resetSabers(player.getInventory());
        transitions.clear();
        toggleCooldowns.clear();
        spinCooldowns.clear();
        spinDamage.clear();
        saberHitCooldowns.clear();hawkHitCooldowns.clear();
    }

    private long now() { return Bukkit.getCurrentTick(); }
    private boolean enabled(String type) {
        return plugin.getConfig().getBoolean(type + ".enabled", true);
    }
    private int ticks(String path, int fallback) {
        return Math.max(1, plugin.getConfig().getInt(path, fallback));
    }
    private double damage(String path, double fallback) {
        return Math.max(0, plugin.getConfig().getDouble(path, fallback));
    }
    private boolean saber(ItemStack item) {
        return item != null && (item.getType() == Material.DIAMOND_SWORD || item.getType() == Material.FEATHER) && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(saberKey, PersistentDataType.BYTE);
    }
    private boolean hawk(ItemStack item) {
        return item != null && (item.getType() == Material.DIAMOND_AXE || item.getType() == Material.FEATHER) && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(hawkKey, PersistentDataType.BYTE);
    }
    private String id(ItemStack item) {
        return item == null || !item.hasItemMeta() ? null :
                item.getItemMeta().getPersistentDataContainer().get(uidKey, PersistentDataType.STRING);
    }
    private Phase phase(ItemStack item) {
        if (!saber(item)) return Phase.OFF;
        String raw = item.getItemMeta().getPersistentDataContainer().get(
                saberPhaseKey, PersistentDataType.STRING);
        try { return raw == null ? Phase.OFF : Phase.valueOf(raw); }
        catch (IllegalArgumentException ignored) { return Phase.OFF; }
    }
    private int stage(ItemStack item) {
        if (!saber(item)) return 0;
        Integer result = item.getItemMeta().getPersistentDataContainer()
                .get(saberStageKey, PersistentDataType.INTEGER);
        return result == null ? 0 : Math.max(0, Math.min(4, result));
    }
    private boolean heated(ItemStack item) {
        return hawk(item) && Byte.valueOf((byte) 1).equals(item.getItemMeta()
                .getPersistentDataContainer().get(hotKey, PersistentDataType.BYTE));
    }

    private void setSaberState(ItemStack item, Phase phase, int stage) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(saberPhaseKey, PersistentDataType.STRING, phase.name());
        meta.getPersistentDataContainer().set(saberStageKey, PersistentDataType.INTEGER, stage);
        meta.setItemModel(new NamespacedKey("funnel", "beam_saber_" + stage));
        meta.displayName(Component.text("§dビームサーベル" + (phase == Phase.ACTIVE ? " §f[展開]" : "")));
        item.setItemMeta(meta);
    }

    private void setHawkState(ItemStack item, boolean heated) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(hotKey, PersistentDataType.BYTE, (byte)(heated ? 1 : 0));
        meta.setItemModel(new NamespacedKey("funnel", heated ? "heat_hawk_on" : "heat_hawk_off"));
        meta.displayName(Component.text(heated ? "§6ヒートホーク §c[加熱]" : "§7ヒートホーク"));
        item.setItemMeta(meta);
    }

    // Explicit neutral modifiers replace the diamond tool's default attack
    // attributes, retaining the former feather's vanilla attack cadence.
    private void preserveCombatAttributes(ItemMeta meta) {
        meta.removeAttributeModifier(Attribute.ATTACK_DAMAGE);
        meta.removeAttributeModifier(Attribute.ATTACK_SPEED);
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE,
                new AttributeModifier(new NamespacedKey(plugin, "melee_base_damage"), 0,
                        AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        meta.addAttributeModifier(Attribute.ATTACK_SPEED,
                new AttributeModifier(new NamespacedKey(plugin, "melee_base_speed"), 0,
                        AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
    }

    private ItemStack migrateHeld(Player player) {
        ItemStack old = player.getInventory().getItemInMainHand();
        Material target = saber(old) ? Material.DIAMOND_SWORD
                : hawk(old) ? Material.DIAMOND_AXE : null;
        if (target == null) return old;
        ItemMeta meta = old.getItemMeta();
        if (old.getType() == target && !meta.isUnbreakable()) return old;
        ItemStack migrated = old.getType() == target ? old.clone() : new ItemStack(target, old.getAmount());
        meta.setUnbreakable(false);
        preserveCombatAttributes(meta);
        if (!migrated.setItemMeta(meta)) return old;
        player.getInventory().setItemInMainHand(migrated);
        return migrated;
    }

    ItemStack giftItem(String type) {
        return "saber".equals(type) ? newSaber() : newHawk();
    }

    private ItemStack newSaber() {
        ItemStack item = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = item.getItemMeta();
        meta.setUnbreakable(false);
        preserveCombatAttributes(meta);
        meta.getPersistentDataContainer().set(saberKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(uidKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        meta.lore(java.util.List.of(
                Component.text("§e右クリック: ビーム刃の展開 / 収納"),
                Component.text("§7刃が完全に伸びたときのみ攻撃可能"),
                Component.text("§7伸び切る前や収納中は攻撃不可")));
        item.setItemMeta(meta);
        setSaberState(item, Phase.OFF, 0);
        return item;
    }

    private ItemStack newHawk() {
        ItemStack item = new ItemStack(Material.DIAMOND_AXE);
        ItemMeta meta = item.getItemMeta();
        meta.setUnbreakable(false);
        preserveCombatAttributes(meta);
        meta.getPersistentDataContainer().set(hawkKey, PersistentDataType.BYTE, (byte) 1);
        meta.getPersistentDataContainer().set(uidKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        meta.lore(java.util.List.of(
                Component.text("§e右クリック: ヒートホーク加熱 ON / OFF"),
                Component.text("§dしゃがみ＋右クリック: 回転斬り"),
                Component.text("§7加熱時: 近接ダメージ増加・短時間の燃焼"),
                Component.text("§7左クリック: 近接攻撃")));
        item.setItemMeta(meta);
        setHawkState(item, false);
        return item;
    }

    boolean command(CommandSender sender, String[] args, String type) {
        boolean isSaber = type.equals("saber");
        if (args.length >= 2 && args[1].equalsIgnoreCase("status")) {
            if (!(sender instanceof Player player)) sender.sendMessage("§cプレイヤー専用です。");
            else {
                ItemStack item = player.getInventory().getItemInMainHand();
                if (isSaber) sender.sendMessage(saber(item)
                        ? "§dビームサーベル: " + phase(item) + " / 刃の展開段階 " + stage(item) + "/4"
                        : "§7ビームサーベルをメインハンドに持ってください。");
                else sender.sendMessage(hawk(item)
                        ? "§6ヒートホーク: " + (heated(item) ? "加熱ON" : "加熱OFF")
                        : "§7ヒートホークをメインハンドに持ってください。");
            }
            return true;
        }
        sender.sendMessage("§b/funnel " + type + " status §7| 配布: /funnel give all [player]");
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND ||
                (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        Player player = event.getPlayer();
        ItemStack item = migrateHeld(player);
        boolean blade = saber(item),axe = hawk(item);
        if (!blade && !axe) return;
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setCancelled(true);
        long time = now();
        UUID owner = player.getUniqueId();
        if (time < toggleCooldowns.getOrDefault(owner, 0L)) return;
        toggleCooldowns.put(owner, time + ticks("melee-weapons.toggle-debounce-ticks", 5));
        if (blade && enabled("beam-saber")) {
            Phase state = phase(item);
            if (state == Phase.EXTENDING || state == Phase.RETRACTING) return;
            boolean extending = state != Phase.ACTIVE;
            setSaberState(item, extending ? Phase.EXTENDING : Phase.RETRACTING,
                    extending ? 0 : 4);
            player.getInventory().setItemInMainHand(item);
            transitions.put(owner, new Transition(id(item), extending, time));
            player.getWorld().playSound(player.getLocation(),
                    Sound.BLOCK_BEACON_ACTIVATE, .38f, extending ? 1.8f : .8f);
        } else if (axe && enabled("heat-hawk")) {
            if (player.isSneaking()) {
                spin(player, item, time);
                return;
            }
            boolean next = !heated(item);
            setHawkState(item, next);
            player.getInventory().setItemInMainHand(item);
            player.getWorld().playSound(player.getLocation(),
                    Sound.BLOCK_FIRE_AMBIENT, .5f, next ? .95f : .7f);
        }
    }

    private void spin(Player player, ItemStack item, long time) {
        UUID owner = player.getUniqueId();
        long remaining = spinCooldowns.getOrDefault(owner, 0L) - time;
        if (remaining > 0) {
            player.sendActionBar(Component.text("§c回転斬り冷却中: あと " + ((remaining + 19) / 20) + "秒"));
            return;
        }
        spinCooldowns.put(owner, time + Math.max(12, ticks("heat-hawk.spin-cooldown-ticks", 35)));
        String weaponId = id(item);
        if (weaponId == null) return;
        var world = player.getWorld();
        boolean hot = heated(item);
        var color = new Particle.DustOptions(hot ? Color.fromRGB(255, 119, 44) : Color.SILVER, 1.15f);
        double configuredRadius = plugin.getConfig().getDouble("heat-hawk.spin-range", 2.7);
        double radius = Double.isFinite(configuredRadius) ? Math.clamp(configuredRadius, .5, 5) : 2.7;
        double direction = Math.toRadians(player.getLocation().getYaw());
        player.swingMainHand();
        world.playSound(player.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, .8f, .62f);
        new org.bukkit.scheduler.BukkitRunnable() {
            private final Set<UUID> hit = new HashSet<>();
            private int frame;

            @Override public void run() {
                if (!player.isOnline() || player.isDead() || player.getWorld() != world
                        || !hawk(player.getInventory().getItemInMainHand())
                        || !weaponId.equals(id(player.getInventory().getItemInMainHand()))
                        || !enabled("heat-hawk") || frame >= 8) {
                    cancel();
                    return;
                }
                Location start = player.getLocation().add(0, .92, 0);
                for (int segment = 0; segment < 5; segment++) {
                    double angle = direction + (frame * 5 + segment) * Math.TAU / 40;
                    Vector ray = new Vector(-Math.sin(angle), 0, Math.cos(angle));
                    var wall = world.rayTraceBlocks(start, ray, radius, FluidCollisionMode.NEVER, true);
                    double length = wall == null ? radius : wall.getHitPosition().distance(start.toVector());
                    if (length < .02) continue;
                    world.spawnParticle(Particle.DUST, start.clone().add(ray.clone().multiply(length)),
                            1, 0, 0, 0, 0, color);
                    var contact = world.rayTraceEntities(start, ray, length, .38,
                            e -> e instanceof Mob mob && mob.isValid() && !mob.isDead() && !hit.contains(mob.getUniqueId()));
                    if (contact == null || !(contact.getHitEntity() instanceof Mob target)) continue;
                    hit.add(target.getUniqueId());
                    spinDamage.add(owner);
                    try {
                        target.damage(damage("heat-hawk.spin-damage", 4), player);
                        if (hot && !target.isDead())
                            target.setFireTicks(Math.max(target.getFireTicks(), ticks("heat-hawk.fire-ticks", 40)));
                    } finally {
                        spinDamage.remove(owner);
                    }
                }
                frame++;
            }
        }.runTaskTimer(plugin, 1, 1);
    }

    private void update() {
        long time = now();
        int step = ticks("beam-saber.stage-ticks", 3);
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID owner = player.getUniqueId();
            ItemStack held = migrateHeld(player);
            Transition transition = transitions.get(owner);
            if (transition != null) {
                if (!saber(held) || !transition.itemId().equals(id(held))
                        || !enabled("beam-saber") || player.isDead()) {
                    transitions.remove(owner);
                    resetSabers(player.getInventory());
                } else {
                    long elapsed = Math.max(0, time - transition.started());
                    int progress = Math.min(4, (int)(elapsed / step));
                    int target = MeleeStageTiming.stageAt(elapsed, step, transition.extending());
                    Phase state = progress == 4
                            ? transition.extending() ? Phase.ACTIVE : Phase.OFF
                            : transition.extending() ? Phase.EXTENDING : Phase.RETRACTING;
                    if (stage(held) != target || phase(held) != state) {
                        setSaberState(held, state, target);
                        player.getInventory().setItemInMainHand(held);
                    }
                    if (progress >= 4) {
                        transitions.remove(owner);
                    }
                }
            }
            if (time % 10 == 0 && enabled("heat-hawk") && heated(held)) {
                Location point = player.getEyeLocation().add(
                        player.getEyeLocation().getDirection().multiply(.9)).add(0, -.5, 0);
                player.getWorld().spawnParticle(Particle.DUST, point, 2,
                        .08, .08, .08, 0,
                        new Particle.DustOptions(Color.fromRGB(204, 91, 40), 1.1f));
            }
        }
        spinCooldowns.values().removeIf(until -> until <= time);
        toggleCooldowns.entrySet().removeIf(e -> e.getValue() <= time);
        saberHitCooldowns.entrySet().removeIf(e -> e.getValue() <= time);hawkHitCooldowns.entrySet().removeIf(e -> e.getValue() <= time);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player) || spinDamage.contains(player.getUniqueId())) return;
        ItemStack item = migrateHeld(player);
        // A real sword can produce additional vanilla sweep-hit events.
        // The former feather never did; preserve single-target damage.
        if ((saber(item) || hawk(item)) && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_SWEEP_ATTACK) {
            event.setCancelled(true);
            return;
        }
        if (saber(item)||hawk(item)) {
            String type=saber(item)?"beam-saber":"heat-hawk";
            double reach=plugin.getConfig().getDouble(type+".melee-range",3.0);
            if(event.getEntity().getBoundingBox().getCenter().distanceSquared(player.getEyeLocation().toVector())>reach*reach){event.setCancelled(true);return;}
        }
        if (saber(item)) {
            // A handle, partially growing blade, or retracting blade cannot hurt anything.
            if (!enabled("beam-saber")
                    || !MeleeStageTiming.canHit(phase(item) == Phase.ACTIVE, stage(item))
                    || !(event.getEntity() instanceof Mob mob)) {
                event.setCancelled(true);
                return;
            }
            long t = now();
            if (t < saberHitCooldowns.getOrDefault(player.getUniqueId(), 0L)) {
                event.setCancelled(true);
                return;
            }
            saberHitCooldowns.put(player.getUniqueId(), t + ticks("beam-saber.hit-cooldown-ticks", 8));
            event.setDamage(damage("beam-saber.damage", 6.0));
            mob.getWorld().spawnParticle(Particle.DUST, mob.getLocation().add(0, mob.getHeight()*.5, 0),
                    6, .22, .3, .22, 0,
                    new Particle.DustOptions(Color.fromRGB(210, 100, 187), 1.1f));
            mob.getWorld().playSound(mob.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, .75f, 1.3f);
        } else if (hawk(item)) {
            if (!enabled("heat-hawk") || !(event.getEntity() instanceof Mob mob)) {
                event.setCancelled(true);
                return;
            }
            long t=now();if(t<hawkHitCooldowns.getOrDefault(player.getUniqueId(),0L)){event.setCancelled(true);return;}
            hawkHitCooldowns.put(player.getUniqueId(),t+ticks("heat-hawk.hit-cooldown-ticks",1));
            boolean on = heated(item);
            event.setDamage(damage(on ? "heat-hawk.hot-damage" : "heat-hawk.damage",
                    on ? 8.0 : 5.0));
            if (on) {
                mob.setFireTicks(Math.max(mob.getFireTicks(),
                        ticks("heat-hawk.fire-ticks", 40)));
                mob.getWorld().spawnParticle(Particle.SMALL_FLAME,
                        mob.getLocation().add(0, mob.getHeight()*.55, 0), 4,
                        .22, .25, .22, .01);
            }
        }
    }

    private void resetSabers(PlayerInventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (saber(item) && (phase(item) != Phase.OFF || stage(item) != 0)) {
                setSaberState(item, Phase.OFF, 0);
                inventory.setItem(slot, item);
            }
        }
    }

    @EventHandler
    public void onHeld(PlayerItemHeldEvent event) {
        transitions.remove(event.getPlayer().getUniqueId());
        resetSabers(event.getPlayer().getInventory());
    }
    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (!saber(item)) return;
        transitions.remove(event.getPlayer().getUniqueId());
        setSaberState(item, Phase.OFF, 0);
        event.getItemDrop().setItemStack(item);
    }
    @EventHandler public void onWorld(PlayerChangedWorldEvent event) {
        transitions.remove(event.getPlayer().getUniqueId());
        resetSabers(event.getPlayer().getInventory());
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) {
        transitions.remove(event.getPlayer().getUniqueId());
        resetSabers(event.getPlayer().getInventory());
    }
    @EventHandler public void onDeath(PlayerDeathEvent event) {
        transitions.remove(event.getEntity().getUniqueId());
        resetSabers(event.getEntity().getInventory());
        for (ItemStack item : event.getDrops())
            if (saber(item)) setSaberState(item, Phase.OFF, 0);
    }
}
