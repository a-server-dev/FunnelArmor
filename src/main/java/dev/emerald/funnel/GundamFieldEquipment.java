package dev.emerald.funnel;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerAnimationType;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.MainHand;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

final class GundamFieldEquipment implements Listener {
    enum Kind {
        AKATSUKI("akatsuki", "§6アカツキ ヤタノカガミ", "§eF: 正面のビームを照準方向へ反射"),
        WAVERIDER("waverider", "§bZガンダム ウェイブライダー", "§eF: 呼び出し / 格納",
                "§b右クリック: 搭乗 / 搭乗中はビーム・ライフル", "§d搭乗中の左クリック: バルカン砲", "§c搭乗中のしゃがみ右クリック: 突撃・自爆",
                "§7自爆後はHP1 / 吐き気10秒 / 再搭乗不可60秒", "§7展開60秒 / 収納後10秒で再展開", "§7W/Sで前後進・A/Dで旋回 / Fで降車・格納"),
        NEO_ZEONG("neozeong", "§cネオ・ジオング", "§eF: 呼び出し / 格納",
                "§b降下後に右クリック: 搭乗 / W・Sで前後進 / A・Dで旋回",
                "§d搭乗中 F: 武装変更 / 右: 選択武装 / 左: 指先連射 / 空手でも操作可 / Shift: 降車"),
        DENDROBIUM("dendrobium", "§fガンダム試作3号機 デンドロビウム", "§eF: オーキス呼び出し / 格納",
                "§b降下完了後に右クリック: 搭乗", "§d搭乗中の右クリック: メガ・ビーム砲 / 左クリック: ミサイル斉射",
                "§7W/Sで前後進・A/Dで旋回 / しゃがみで降車", "§7展開60秒 / 収納後10秒で再展開"),
        BASE_JABBER("basejabber", "§aベースジャバー", "§eF: 呼び出し / 格納",
                "§b右クリック: 操縦席へ搭乗 / 後部を右クリック: 同乗",
                "§7操縦者はW/Sで前後進・A/Dで旋回 / 後席は手持ち装備を使用"),
        CROSSBONE("crossbone", "§fクロスボーンX1 ブランド・マーカー", "§eF: 正面ガード",
                "§b左クリック: 左腕で殴る / 右クリック: 右腕で殴る",
                "§dガード中に右クリック: 右腕で踏み込み突き"),
        MOONLIGHT("moonlight", "§d∀ガンダム 月光蝶", "§eF: 月光蝶を展開 / 持ち替えで解除", "§b周囲に継続ダメージ / しゃがみで浮遊停止"),
        VSBR("vsbr", "§bF91 ヴェスバー", "§e左クリック: 左砲 / 右クリック: 右砲 / F: 同時射撃",
                "§7Shift＋右: 弾速切替 / Shift＋F: 最大稼働"),
        MAGNUM("magnum", "§dユニコーン ビーム・マグナム", "§e右クリック: 高出力ビームを単発射撃"),
        SNIPER("sniper", "§aデュナメス GNスナイパーライフル", "§eしゃがんで照準を維持: 狙撃姿勢",
                "§b右クリック: 射撃 / 照準安定時は威力強化"),
        GODFINGER("godfinger", "§6ゴッドガンダム ゴッドフィンガー", "§e右クリック: 短く踏み込みモブをつかむ",
                "§bもう一度右クリック: 照準方向へ押し出す");

        final String id, name;
        final String[] controls;

        Kind(String id, String name, String... controls) {
            this.id = id;
            this.name = name;
            this.controls = controls;
        }

        GroundHoverMounts.Kind mount() {
            return switch (this) {
                case WAVERIDER -> GroundHoverMounts.Kind.WAVERIDER;
                case NEO_ZEONG -> GroundHoverMounts.Kind.NEO_ZEONG;
                case DENDROBIUM -> GroundHoverMounts.Kind.DENDROBIUM;
                case BASE_JABBER -> GroundHoverMounts.Kind.BASE_JABBER;
                default -> null;
            };
        }

        static Kind find(String id) {
            for (Kind kind : values()) if (kind.id.equals(id)) return kind;
            return null;
        }
    }

    private static final class State {
        final Kind kind;
        final UUID world;
        long guardUntil, lastInput = -10, grabbedUntil, dashUntil;
        long nextLeftPunch, nextRightPunch;
        Vector aim;
        Location aimOrigin;
        int steadyTicks;
        Mob grabbed;
        final ItemDisplay[] guns = new ItemDisplay[2];
        double extension;
        long holdUntil;
        int pending;

        Mepe mepe;
        boolean heavy, queuedHeavy;
        long lastSwitch = -30;
        Moonlight wings;
        void dispose() {
            if (mepe != null) mepe.close();
            if (wings != null) wings.close();
            for (ItemDisplay gun : guns) if (gun != null) gun.remove();
        }

        State(Kind kind, Player player) {
            this.kind = kind;
            world = player.getWorld().getUID();
        }
    }

    private final JavaPlugin plugin;
    private final NamespacedKey itemKey;
    private final GroundHoverMounts mounts;
    private final EquipmentOffhand brandOffhand;
    private final Set<UUID> brandPunchDamage = new HashSet<>();
    private final Map<UUID, State> states = new HashMap<>();
    private final Map<UUID, EnumMap<Kind, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, EnumMap<Kind, Long>> secondaryCooldowns = new HashMap<>();
    private BukkitTask task;

    GundamFieldEquipment(JavaPlugin plugin) {
        this.plugin = plugin;
        itemKey = new NamespacedKey(plugin, "field_equipment");
        mounts = new GroundHoverMounts(plugin);
        ItemStack marker = new ItemStack(Material.FEATHER);
        var meta = marker.getItemMeta();
        meta.setItemModel(new NamespacedKey("funnel", "crossbone_controller"));
        meta.displayName(Component.text("§fブランド・マーカー（副腕）"));
        marker.setItemMeta(meta);
        brandOffhand = new EquipmentOffhand(plugin, "crossbone_offhand_backup", "crossbone_temporary_marker", marker);
    }

    void start() {
        Bukkit.getPluginManager().registerEvents(this, plugin);
        Bukkit.getPluginManager().registerEvents(brandOffhand, plugin);
        for (Player player : Bukkit.getOnlinePlayers()) brandOffhand.recoverIfNeeded(player);
        for (Player player : Bukkit.getOnlinePlayers()) prepareControllers(player);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    void stop() {
        task.cancel();
        mounts.stop();
        for (Player player : Bukkit.getOnlinePlayers()) brandOffhand.recoverIfNeeded(player);
        states.values().forEach(State::dispose);
        states.clear();
        cooldowns.clear();
        secondaryCooldowns.clear();
    }

    ItemStack giftItem(String type) {
        Kind kind = Kind.find(type);
        if (kind == null) throw new IllegalArgumentException(type);
        ItemStack item = new ItemStack(Material.FEATHER);
        var meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey("funnel", kind.id + "_controller"));
        meta.displayName(Component.text(kind.name));
        setControllerMeta(meta, kind);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, kind.id);
        item.setItemMeta(meta);
        return item;
    }

    private static NamespacedKey controllerCooldownGroup(Kind kind) {
        var mount = kind.mount();
        return mount == null ? WeaponCooldowns.key(kind.id) : GroundHoverMounts.cooldownGroup(mount);
    }

    private static void setControllerMeta(org.bukkit.inventory.meta.ItemMeta meta, Kind kind) {
        var cooldown = meta.getUseCooldown();
        cooldown.setCooldownGroup(controllerCooldownGroup(kind));
        cooldown.setCooldownSeconds(.05f);
        meta.setUseCooldown(cooldown);
        var lore = new java.util.ArrayList<Component>();
        for (String line : kind.controls) lore.add(Component.text(line));
        if (kind.mount() != null) lore.add(Component.text("§7機体から10ブロック離れると自動収納"));
        meta.lore(lore);
    }

    private Kind controllerKind(Player player, int slot) {
        var inventory = player.getInventory();
        ItemStack item = inventory.getItem(slot);
        if (item == null || item.getType() != Material.FEATHER || !item.hasItemMeta()) return null;
        var meta = item.getItemMeta();
        Kind kind = Kind.find(meta.getPersistentDataContainer().get(itemKey, PersistentDataType.STRING));
        if (kind == null) return null;
        var cooldown = meta.getUseCooldown();
        boolean oldMountControls = (kind.mount() != null || kind == Kind.VSBR) && (meta.lore() == null
                || !meta.lore().contains(Component.text(kind.controls[kind.controls.length - 1])));
        if (oldMountControls || !controllerCooldownGroup(kind).equals(cooldown.getCooldownGroup())
                || cooldown.getCooldownSeconds() != .05f) {
            setControllerMeta(meta, kind);
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
        }
        return kind;
    }

    private Kind held(Player player) {
        return controllerKind(player, player.getInventory().getHeldItemSlot());
    }

    private static void showCooldown(Player player, Kind kind, int ticks) {
        var group = controllerCooldownGroup(kind);
        if (player.getCooldown(group) < ticks) player.setCooldown(group, ticks);
    }

    private boolean usable(Player player) {
        return player.isOnline() && !player.isDead() && player.getGameMode() != GameMode.SPECTATOR;
    }

    private State state(Player player, Kind kind) {
        State state = states.get(player.getUniqueId());
        if (state != null && state.kind == kind && state.world.equals(player.getWorld().getUID())) return state;
        if (state != null) state.dispose();
        state = new State(kind, player);
        states.put(player.getUniqueId(), state);
        return state;
    }

    private boolean cooldown(Player player, Kind kind, long now, int ticks) {
        var times = cooldowns.computeIfAbsent(player.getUniqueId(), id -> new EnumMap<>(Kind.class));
        long remaining = times.getOrDefault(kind, 0L) - now;
        if (remaining > 0) {
            player.sendActionBar(Component.text("§c冷却中: あと " + ((remaining + 19) / 20) + "秒"));
            return false;
        }
        times.put(kind, now + ticks);
        showCooldown(player, kind, ticks);
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        Kind kind = drivingControl(player);
        if (kind == Kind.MOONLIGHT && usable(player)) {
            event.setCancelled(true);
            State s = state(player,kind);
            long now = Bukkit.getCurrentTick();
            int delay = Math.clamp(plugin.getConfig().getInt("moonlight.cooldown-ticks",600),1,120000);
            if (s.wings == null && cooldown(player,kind,now,delay)) {
                s.wings = new Moonlight(plugin.getConfig(),now);
                player.getWorld().playSound(player.getLocation(),Sound.BLOCK_BEACON_ACTIVATE,1f,1.35f);
            }
            return;
        }
        if (kind == Kind.VSBR && usable(player)) {
            event.setCancelled(true);
            if (player.isSneaking()) {
                State s = state(player,kind);
                var times = secondaryCooldowns.computeIfAbsent(player.getUniqueId(),id -> new EnumMap<>(Kind.class));
                long now = Bukkit.getCurrentTick();
                long left = times.getOrDefault(kind,0L)-now;
                if (s.mepe == null && left<=0) {
                    s.mepe = new Mepe(player,plugin.getConfig(),now);
                    times.put(kind,now+Math.clamp(plugin.getConfig().getInt("vsbr.mepe.cooldown-ticks",1200),1,120000));
                    player.sendMessage(Component.text("§eF91 最大稼働 / MEPE"));
                } else if (left>0) player.sendActionBar(Component.text("§7MEPE 冷却中 あと "+((left+19)/20)+"秒"));
            } else requestVsbr(player,3);
            return;
        }
        if (!usable(player) || (kind != Kind.AKATSUKI && kind != Kind.CROSSBONE && (kind == null || kind.mount() == null))) return;
        event.setCancelled(true);
        State state = state(player, kind);
        long now = Bukkit.getCurrentTick();
        if (now - state.lastInput < (kind.mount()!=null?mountTicks("common.input-debounce-ticks",5,0,1200):5)) return;
        state.lastInput = now;
        if (kind.mount() != null) {
            if (kind==Kind.NEO_ZEONG && mounts.driving(player,kind.mount())) {
                String weapon = switch (mounts.neoWeapon(player,true)) {
                    case 1 -> "肩部大型メガ粒子砲（拡散）";
                    case 2 -> "ビームサーベル";
                    default -> "腹部ハイメガ粒子砲";
                };
                player.sendMessage("§bネオ・ジオング §f"+weapon);
            } else mounts.toggle(player, kind.mount());
        } else if (cooldown(player, kind, now, kind == Kind.AKATSUKI ? 100 : 75)) {
            state.guardUntil = now + (kind == Kind.AKATSUKI ? 32 : 46);
            player.getWorld().playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, .65f, 1.55f);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onRightClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || (event.getAction() != Action.RIGHT_CLICK_AIR
                && event.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        Player player = event.getPlayer();
        Kind kind = drivingControl(player);
        if (!usable(player) || kind == null || kind == Kind.AKATSUKI) return;
        event.setCancelled(true);
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        State state = state(player, kind);
        long now = Bukkit.getCurrentTick();
        if (now - state.lastInput < (kind.mount()!=null?mountTicks("common.input-debounce-ticks",5,0,1200):5)) return;
        state.lastInput = now;
        switch (kind) {
            case BASE_JABBER -> mounts.board(player, kind.mount());
            case WAVERIDER -> {
                if (!mounts.driving(player, kind.mount())) mounts.board(player, kind.mount());
                else if (player.getCurrentInput().isSneak() || player.isSneaking()) mounts.startRam(player);
                else fireMountedPrimary(player, kind, now);
            }
            case DENDROBIUM, NEO_ZEONG -> {
                if (!mounts.driving(player, kind.mount())) mounts.board(player, kind.mount());
                else fireMountedPrimary(player, kind, now);
            }
            case VSBR -> requestVsbr(player,2);
            case MAGNUM -> {
                var config = plugin.getConfig();
                if (!config.getBoolean("beam-magnum.enabled", true)) return;
                int delay = Math.clamp(config.getInt("beam-magnum.cooldown-ticks", 40), 5, 120000);
                if (!cooldown(player, kind, now, delay)) return;
                Location eye = player.getEyeLocation();
                ShotSound.MAGNUM.play(eye, 1f);
                shoot(player, eye, eye.getDirection(), magnumNumber("range", 64, 1, 256),
                        DamageSettings.read(config, "beam-magnum.damage", 10), Color.fromRGB(255,57,140),
                        true, magnumNumber("hit-radius", .34, .01, 2), RifleLight.Hue.MAGNUM,
                        (float)magnumNumber("beam-width", .56, .05, 2));
            }
            case SNIPER -> {
                if (!cooldown(player, kind, now, 30)) return;
                boolean scoped = state.steadyTicks >= 15 && player.isSneaking();
                ShotSound.SNIPER.play(player.getEyeLocation(), scoped ? .9f : 1.08f);
                shoot(player, scoped ? 58 : 30, scoped ? 7 : 2.5, Color.fromRGB(106, 242, 141), true);
                state.steadyTicks = 0;
            }
            case CROSSBONE -> brandPunch(player, false, now);
            case GODFINGER -> {
                if (state.grabbed != null) {
                    if (validGrab(player, state.grabbed)) {
                        Mob target = state.grabbed;
                        target.damage(3.5, player);
                        if (target.isValid() && !target.isDead())
                            target.setVelocity(player.getEyeLocation().getDirection().multiply(.95).setY(.28));
                        flame(target.getLocation().add(0, .65, 0), 24);
                    }
                    state.grabbed = null;
                } else if (cooldown(player, kind, now, 80)) {
                    step(player, .62);
                    state.dashUntil = now + 7;
                    flame(player.getEyeLocation().add(player.getEyeLocation().getDirection()), 13);
                }
            }
            default -> { }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBrandSwing(PlayerAnimationEvent event) {
        Player player = event.getPlayer();
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING || !usable(player)
                || held(player) != Kind.CROSSBONE) return;
        event.setCancelled(true);
        brandPunch(player, true, Bukkit.getCurrentTick());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBrandVanillaHit(EntityDamageByEntityEvent event) {
        if (event.getCause() == DamageCause.ENTITY_ATTACK && event.getDamager() instanceof Player player
                && held(player) == Kind.CROSSBONE && !brandPunchDamage.contains(player.getUniqueId()))
            event.setCancelled(true);
    }

    private void brandPunch(Player player, boolean left, long now) {
        State state = state(player, Kind.CROSSBONE);
        if (now < (left ? state.nextLeftPunch : state.nextRightPunch)) return;
        if (!brandOffhand.equipped(player) && !brandOffhand.equip(player)) return;
        if (left) state.nextLeftPunch = now + 9;
        else state.nextRightPunch = now + 9;

        boolean lunge = !left && state.guardUntil > now;
        if (lunge) {
            state.guardUntil = 0;
            step(player, .58);
        }
        if (left == (player.getMainHand() == MainHand.LEFT)) player.swingMainHand();
        else player.swingOffHand();

        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        double yaw = Math.toRadians(eye.getYaw());
        Vector arm = new Vector(Math.cos(yaw), 0, Math.sin(yaw)).multiply(left ? -.38 : .38);
        Location origin = eye.clone().add(arm).subtract(0, .47, 0);
        double range = lunge ? 3.8 : 2.65;
        var hit = player.getWorld().rayTrace(origin, direction, range, FluidCollisionMode.NEVER,
                true, .34, entity -> shotTarget(player, entity));
        double distance = hit == null ? range : hit.getHitPosition().distance(origin.toVector());
        var dust = new Particle.DustOptions(Color.fromRGB(255, 120, 191), 1.1f);
        for (double x = .24; x < distance; x += .23)
            player.getWorld().spawnParticle(Particle.DUST, origin.clone().add(direction.clone().multiply(x)),
                    1, .04, .04, .04, 0, dust);
        if (hit != null && hit.getHitEntity() instanceof LivingEntity target) {
            UUID id = player.getUniqueId();
            brandPunchDamage.add(id);
            try {
                target.damage(lunge ? 4 : 2.5, player);
            } finally {
                brandPunchDamage.remove(id);
            }
        }
        player.getWorld().playSound(origin, Sound.ENTITY_PLAYER_ATTACK_SWEEP, .7f, left ? 1.25f : 1.1f);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMountedAttack(PlayerAnimationEvent event) {
        Player player = event.getPlayer();
        Kind kind = drivingControl(player);
        if (event.getAnimationType() != PlayerAnimationType.ARM_SWING || !usable(player)
                || (kind != Kind.WAVERIDER && kind != Kind.DENDROBIUM && kind != Kind.NEO_ZEONG) || !mounts.driving(player, kind.mount())
                || mounts.ramming(player)) return;
        if (kind==Kind.NEO_ZEONG) {
            if (mounts.fingerReady(player,Bukkit.getCurrentTick(),true)) fireFinger(player);
        } else fireMountedSecondary(player, kind, Bukkit.getCurrentTick());
    }

    private double magnumNumber(String key, double fallback, double min, double max) {
        double value = plugin.getConfig().getDouble("beam-magnum." + key, fallback);
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    private double mountNumber(String key,double fallback,double min,double max){
        double value=plugin.getConfig().getDouble("hover-mounts."+key,fallback);
        return Double.isFinite(value)?Math.clamp(value,min,max):fallback;
    }
    private int mountTicks(String key,int fallback,int min,int max){
        return Math.clamp(plugin.getConfig().getInt("hover-mounts."+key,fallback),min,max);
    }
    private double mountDamage(String key,double fallback){
        return DamageSettings.read(plugin.getConfig(),"hover-mounts."+key,fallback);
    }
    private Kind drivingControl(Player player) {
        if (player.getInventory().getItemInMainHand().getType().isAir()
                && mounts.driving(player,Kind.NEO_ZEONG.mount())) return Kind.NEO_ZEONG;
        return held(player);
    }

    private void fireFinger(Player player) {
        // Match the five gauntlet barrel centers in tools/arsenal.py.
        var rng = java.util.concurrent.ThreadLocalRandom.current();
        int index = rng.nextInt(5);
        double dx = index<3 ? (index-1)*.95 : (index==3 ? -.52 : .52);
        double x = 8+(rng.nextBoolean() ? 1 : -1)*(9.7+dx);
        Location tip = mounts.weaponPort(player,x,5.45+(index<3 ? .53 : -.5),12.9);
        ShotSound.RIFLE.play(tip,1.23f);
        fireMountedShot(player,tip,mountNumber("neozeong.arm-range",42,1,256),
                mountDamage("neozeong.arm-damage",3),Color.fromRGB(255,105,160),true,
                mountNumber("neozeong.arm-hit-radius",.2,.01,8),RifleLight.Hue.ROSE,.22f);
    }

    private void shoulderSalvo(Player player) {
        double range = mountNumber("neozeong.shoulder-range",54,1,256);
        Vector aim = mountedAim(player,range);
        Vector side = new Vector(1,0,0).rotateAroundY(-Math.toRadians(player.getLocation().getYaw()));
        ShotSound.CANNON.play(player.getLocation(),1.12f);
        for (int sign : new int[]{-1,1}) for (int i=0;i<2;i++) {
            Location port = mounts.weaponPort(player,8+sign*(i==0?6:8.8),i==0?15.7:17.5,6.55);
            Vector line = aim.clone().add(side.clone().multiply(sign*(i==0?.3:2.4)
                    *mountNumber("neozeong.shoulder-spread",1,0,4))).subtract(port.toVector());
            if (line.lengthSquared()>.01)
                shoot(player,port,line.normalize(),range,mountDamage("neozeong.shoulder-damage",5),
                        Color.YELLOW,true,.32,RifleLight.Hue.GOLD,.44f);
        }
    }

    private void saberSweep(Player player) {
        double reach = mountNumber("neozeong.saber-range",7,1,16);
        Location origin = mounts.weaponPort(player,8,14,6);
        Vector forward = player.getEyeLocation().getDirection();
        Vector side = new Vector(1,0,0).rotateAroundY(-Math.toRadians(player.getLocation().getYaw()));
        Set<UUID> struck = new HashSet<>();
        ShotSound.CHARGE.play(origin,1.6f);
        for (int sign : new int[]{-1,1}) {
            Location hand = origin.clone().add(side.clone().multiply(sign*.65));
            for (int i=0;i<=12;i++) {
                double a = (i-2)*.13;
                Vector dir = forward.clone().multiply(Math.cos(a)).add(side.clone().multiply(sign*Math.sin(a)));
                var hit = hand.getWorld().rayTrace(hand,dir,reach,FluidCollisionMode.NEVER,true,.55,
                        e -> shotTarget(player,e) && !struck.contains(e.getUniqueId()));
                double length = hit==null ? reach : hand.toVector().distance(hit.getHitPosition());
                if (i%2==0) RifleLight.streak(plugin,hand,dir.multiply(length),RifleLight.Hue.ROSE,.31f);
                if (hit!=null && hit.getHitEntity() instanceof LivingEntity target && struck.add(target.getUniqueId()))
                    target.damage(mountDamage("neozeong.saber-damage",8),player);
            }
        }
    }

    private void fireMountedPrimary(Player player, Kind kind, long now) {
        if (kind == Kind.NEO_ZEONG) {
            int mode = mounts.neoWeapon(player,false);
            if (mode == 1) {
                if (cooldown(player,kind,now,mountTicks("neozeong.shoulder-cooldown-ticks",36,1,120000))) shoulderSalvo(player);
                return;
            }
            if (mode == 2) {
                if (cooldown(player,kind,now,mountTicks("neozeong.saber-cooldown-ticks",24,1,120000))) saberSweep(player);
                return;
            }
            if (!cooldown(player, kind, now, mountTicks("neozeong.cannon-cooldown-ticks",60,1,120000))) return;
            Location muzzle = mounts.weaponPort(player,8,3.6,7.4);
            ShotSound.CANNON.play(muzzle,.68f);
            fireMountedShot(player,muzzle,mountNumber("neozeong.cannon-range",60,1,256),
                    mountDamage("neozeong.cannon-damage",9),Color.fromRGB(255,92,145),true,
                    mountNumber("neozeong.cannon-hit-radius",.38,.01,8),RifleLight.Hue.ROSE,.76f);
            return;
        }
        if (mounts.ramming(player) || !cooldown(player, kind, now, kind == Kind.DENDROBIUM ? mountTicks("dendrobium.cannon-cooldown-ticks",58,1,120000) : mountTicks("waverider.rifle-cooldown-ticks",19,1,120000))) return;
        if (kind == Kind.DENDROBIUM) {
            ShotSound.CANNON.play(mounts.cannonMuzzle(player), .81f);
            fireDendrobium(player);
        } else {
            Location muzzle = mounts.weaponPort(player, 4.19, 17.49, 28.69);
            ShotSound.RIFLE.play(muzzle, 1f);
            fireMountedShot(player, muzzle,
                    mountNumber("waverider.rifle-range",36,0.1,256), mountDamage("waverider.rifle-damage",4), Color.fromRGB(255, 117, 191), true, mountNumber("waverider.rifle-hit-radius",0.22,0.01,8), RifleLight.Hue.ROSE, .20f);
        }
    }

    private void fireMountedSecondary(Player player, Kind kind, long now) {
        if (mounts.ramming(player)) return;
        var secondary=secondaryCooldowns.computeIfAbsent(player.getUniqueId(),id->new EnumMap<>(Kind.class));
        if (secondary.getOrDefault(kind,0L)>now)return;
        boolean salvo = kind == Kind.DENDROBIUM;
        int ticks = salvo ? mountTicks("dendrobium.missile-cooldown-ticks",65,1,120000) : mountTicks("waverider.vulcan-cooldown-ticks",10,1,120000);
        secondary.put(kind,now+ticks);
        showCooldown(player, kind, ticks);
        if (salvo) {
            fireSalvo(player);
        } else {
            double[] ports={4.2,11.8};
            ShotSound.GATLING.play(player.getLocation(), 1.24f);
            for (int i=0;i<mountTicks("waverider.vulcan-shots",2,1,32);i++)
                fireMountedShot(player, mounts.weaponPort(player, ports[i%ports.length], 11.63, 15.44),
                        mountNumber("waverider.vulcan-range",18,0.1,256), mountDamage("waverider.vulcan-damage",1.6), Color.fromRGB(255, 210, 90), false, mountNumber("waverider.vulcan-hit-radius",0.22,0.01,8), RifleLight.Hue.GOLD, .075f);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRearSeat(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() != EquipmentSlot.HAND || !usable(player)) return;
        Kind controller = drivingControl(player);
        if (controller == Kind.VSBR) {
            event.setCancelled(true);
            requestVsbr(player,2);
            return;
        }
        if (mounts.boardRear(player, event.getRightClicked())) {
            event.setCancelled(true);
        } else if ((controller == Kind.WAVERIDER || controller == Kind.DENDROBIUM || controller == Kind.NEO_ZEONG)
                && mounts.driving(player, controller.mount())) {
            event.setCancelled(true);
            if (controller == Kind.WAVERIDER && (player.getCurrentInput().isSneak() || player.isSneaking()))
                mounts.startRam(player);
            else fireMountedPrimary(player, controller, Bukkit.getCurrentTick());
        } else if (mounts.clickSeat(player, event.getRightClicked(), controller == null ? null : controller.mount())) {
            event.setCancelled(true);
        } else if (controller == Kind.CROSSBONE) {
            event.setCancelled(true);
            brandPunch(player, false, Bukkit.getCurrentTick());
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onRearSeatAt(PlayerInteractAtEntityEvent event) {
        onRearSeat(event);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGuard(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        State state = states.get(player.getUniqueId());
        if (state == null || state.kind != held(player) || state.guardUntil <= Bukkit.getCurrentTick()) return;
        Entity source = event.getDamager();
        Location sourceLocation = source.getLocation();
        if (source instanceof Projectile shot && shot.getVelocity().lengthSquared() > .001)
            sourceLocation = sourceLocation.subtract(shot.getVelocity());
        Vector incoming = sourceLocation.toVector().subtract(player.getEyeLocation().toVector());
        if (incoming.lengthSquared() < .01 || player.getEyeLocation().getDirection().dot(incoming.normalize()) < .40) return;
        if (state.kind == Kind.AKATSUKI && BeamDamage.matches(event)) {
            event.setCancelled(true);
            state.guardUntil = 0;
            double reflected = Math.min(20, event.getDamage());
            player.getWorld().playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, .9f, 1.8f);
            // Resolve after the incoming beam event; reflected beams cannot bounce again.
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (usable(player) && held(player) == Kind.AKATSUKI
                        && player.getWorld().getUID().equals(state.world)) {
                    ShotSound.RIFLE.play(player.getEyeLocation(), 1.28f);
                    shoot(player, 32, reflected, Color.fromRGB(255, 205, 55), false);
                }
            });
        } else if (state.kind == Kind.CROSSBONE) {
            event.setDamage(event.getDamage() * .35);
            player.getWorld().playSound(player.getLocation(), Sound.ITEM_SHIELD_BLOCK, .55f, 1.2f);
        }
    }

    private void tick() {
        long now = Bukkit.getCurrentTick();
        secondaryCooldowns.values().forEach(times->times.values().removeIf(until->until<=now));
        secondaryCooldowns.values().removeIf(Map::isEmpty);
        cooldowns.values().forEach(times -> times.values().removeIf(until -> until <= now));
        cooldowns.values().removeIf(Map::isEmpty);
        for (var it = states.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            Player player = Bukkit.getPlayer(entry.getKey());
            State state = entry.getValue();
            if (player == null || !usable(player) || held(player) != state.kind
                    || !player.getWorld().getUID().equals(state.world)) {
                state.dispose();
                it.remove();
            }
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!usable(player)) {
                if (!player.isDead()) brandOffhand.recoverIfNeeded(player);
                mounts.clear(player.getUniqueId());
                continue;
            }
            mounts.tick(player);
            if (mounts.fingerReady(player,now,false) && drivingControl(player)==Kind.NEO_ZEONG) fireFinger(player);
            Kind kind = held(player);
            if (kind == Kind.CROSSBONE) {
                if (!brandOffhand.equipped(player)) brandOffhand.equip(player);
            } else {
                brandOffhand.recoverIfNeeded(player);
            }
            if (kind == null) continue;
            State state = state(player, kind);
            if (state.wings != null && !state.wings.tick(player,now,e -> shotTarget(player,e))) {
                state.wings.close();
                state.wings = null;
            }
            if (kind == Kind.VSBR) updateVsbr(player,state,now);
            if (kind == Kind.SNIPER) updateAim(player, state);
            if (kind == Kind.GODFINGER) updateGrab(player, state, now);
            if (state.guardUntil > now && now % 4 == 0) {
                Location eye = player.getEyeLocation();
                Location front = eye.clone().add(eye.getDirection().multiply(.9)).subtract(0, .28, 0);
                if (kind == Kind.CROSSBONE) {
                    Vector direction = eye.getDirection();
                    Vector side = new Vector(direction.getZ(), 0, -direction.getX()).normalize().multiply(.42);
                    renderBrandMarker(front.clone().add(side), direction);
                    renderBrandMarker(front.clone().subtract(side), direction);
                } else {
                    player.getWorld().spawnParticle(Particle.DUST, front, 9, .28, .28, .15, 0,
                            new Particle.DustOptions(Color.YELLOW, 1f));
                }
            }
        }
    }

    private static void renderBrandMarker(Location center, Vector direction) {
        Vector side = new Vector(direction.getZ(), 0, -direction.getX());
        if (side.lengthSquared() < .0001) side.setX(1);
        side.normalize();
        Vector up = direction.clone().crossProduct(side).normalize();
        var pink = new Particle.DustOptions(Color.fromRGB(255, 102, 171), 1.2f);
        var core = new Particle.DustOptions(Color.fromRGB(255, 211, 229), .9f);
        var world = center.getWorld();
        for (int ray = 0; ray < 8; ray++) {
            double angle = ray * Math.PI / 4;
            Vector axis = side.clone().multiply(Math.cos(angle)).add(up.clone().multiply(Math.sin(angle)));
            double reach = ray % 2 == 0 ? .73 : .38;
            for (int point = 1; point <= 5; point++) {
                double fraction = point / 5.0;
                Location spark = center.clone().add(axis.clone().multiply(reach * fraction))
                        .add(direction.clone().multiply(.17 * (1 - fraction)));
                world.spawnParticle(Particle.DUST, spark, 1, 0, 0, 0, 0, point < 3 ? core : pink);
            }
        }
    }

    private void forget(Player player) {
        State old = states.remove(player.getUniqueId());
        if (old != null) old.dispose();
    }

    private void requestVsbr(Player player, int mask) {
        State s = state(player, Kind.VSBR);
        if (mask==2 && player.isSneaking()) {
            long now = Bukkit.getCurrentTick();
            if (now-s.lastSwitch>=10) {
                s.lastSwitch = now;
                s.heavy = !s.heavy;
                player.sendMessage(Component.text(s.heavy ? "§6VSBR 低速・高威力" : "§bVSBR 高速・低威力"));
            }
            return;
        }
        if (s.pending != 0) return;
        int delay = mask == 3 ? plugin.getConfig().getInt("vsbr.twin-cooldown-ticks",36)
                : plugin.getConfig().getInt("vsbr.cooldown-ticks",16);
        if (s.mepe!=null) delay = (int)Math.round(delay*s.mepe.reload);
        s.queuedHeavy = s.heavy;
        if (cooldown(player,Kind.VSBR,Bukkit.getCurrentTick(),Math.clamp(delay,1,12000)))
            s.pending = mask;
    }

    @EventHandler
    public void onVsbrSwing(PlayerAnimationEvent event) {
        Player player = event.getPlayer();
        if (event.getAnimationType() == PlayerAnimationType.ARM_SWING && usable(player)
                && held(player) == Kind.VSBR) requestVsbr(player,1);
    }

    private void updateVsbr(Player player, State s, long now) {
        var cfg = plugin.getConfig();
        double step = 1.0 / Math.clamp(cfg.getInt("vsbr.deploy-ticks",9),1,80);
        if (s.mepe!=null) {
            if (now>=s.mepe.end) {
                s.mepe.close();
                s.mepe = null;
            } else s.mepe.tick(now);
        }
        s.extension = Math.clamp(s.extension + (s.mepe!=null || s.pending != 0 || now < s.holdUntil ? step : -step),0,1);
        double t = s.extension*s.extension*(3-2*s.extension);
        boolean fire = s.pending != 0 && t >= .999999;
        Location eye = player.getEyeLocation();
        double yaw = Math.toRadians(eye.getYaw());
        Vector front = new Vector(-Math.sin(yaw),0,Math.cos(yaw));
        Vector right = new Vector(-front.getZ(),0,front.getX());
        double range = Math.clamp(cfg.getDouble("vsbr.range",52),1,256);
        Location[] ports = fire ? new Location[2] : null;
        for (int i=0; i<2; i++) {
            // Pivot outboard first, then sweep the barrels down and forward under the arms.
            double arc = Math.sin(Math.PI*t);
            Location pivot = eye.clone().subtract(0,.23+.31*t+.13*arc,0)
                    .add(front.clone().multiply(-.41+.44*t))
                    .add(right.clone().multiply((2*i-1)*(.21+.23*t+.26*arc)));
            pivot.setPitch((float)(92*(1-t)+eye.getPitch()*t));
            if (s.guns[i] == null || !s.guns[i].isValid()) {
                s.guns[i] = player.getWorld().spawn(pivot,ItemDisplay.class,d -> {
                    ItemStack gun = new ItemStack(Material.PAPER);
                    var meta = gun.getItemMeta();
                    meta.setItemModel(new NamespacedKey("funnel","vsbr_cannon"));
                    gun.setItemMeta(meta);
                    d.setItemStack(gun);
                    d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                    d.setPersistent(false);
                    d.setTeleportDuration(1);
                });
            } else s.guns[i].teleport(pivot);
            if (fire && (s.pending & (1<<i)) != 0) {
                Location muzzle = pivot.clone().add(pivot.getDirection().multiply(1.4));
                ports[i] = eye.getWorld().rayTraceBlocks(eye,muzzle.toVector().subtract(eye.toVector()).normalize(),
                        eye.distance(muzzle),FluidCollisionMode.NEVER,true) == null ? muzzle : eye;
            }
        }
        if (!fire) return;
        boolean twin = s.pending == 3;
        s.pending = 0;
        s.holdUntil = now + Math.clamp(cfg.getInt("vsbr.hold-ticks",45),0,12000);
        ShotSound.CANNON.play(eye,s.queuedHeavy ? .8f : 1.24f);
        launchVsbr(player,eye,ports,range,s.queuedHeavy,twin);
    }

    // Each tick tests only the newly travelled part of the sight line.
    // Both emitters share a hit so vanilla immunity cannot cancel half a salvo.
    private void launchVsbr(Player player, Location eye, Location[] ports, double range,
                            boolean heavy, boolean twin) {
        var cfg = plugin.getConfig();
        double speed = Math.clamp(cfg.getDouble(heavy ? "vsbr.heavy-speed" : "vsbr.fast-speed",
                heavy ? 1.6 : 5),.5,32);
        String key = "vsbr." + (heavy ? "heavy-" : "") + (twin ? "twin-" : "") + "damage";
        double damage = DamageSettings.read(cfg,key,(heavy ? 9 : 5)*(twin ? 2 : 1));
        double radius = Math.clamp(cfg.getDouble("vsbr.hit-radius",.2),.01,2);
        Vector axis = eye.getDirection();
        var hue = heavy ? RifleLight.Hue.GOLD : RifleLight.Hue.MINT;
        new org.bukkit.scheduler.BukkitRunnable() {
            double travelled;
            public void run() {
                if (!usable(player) || player.getWorld()!=eye.getWorld()) { cancel(); return; }
                Location start = eye.clone().add(axis.clone().multiply(travelled));
                double step = Math.min(speed,range-travelled);
                if (!start.isChunkLoaded()) { cancel(); return; }
                var hit = start.getWorld().rayTrace(start,axis,step,FluidCollisionMode.NEVER,true,radius,
                        entity -> shotTarget(player,entity));
                double next = travelled + (hit==null ? step : start.toVector().distance(hit.getHitPosition()));
                for (Location port : ports) {
                    if (port == null) continue;
                    Vector offset = port.toVector().subtract(eye.toVector());
                    Vector from = start.toVector().add(offset.clone().multiply(Math.max(0,1-travelled/12)));
                    Vector to = eye.toVector().add(axis.clone().multiply(next))
                            .add(offset.multiply(hit==null ? Math.max(0,1-next/12) : 0));
                    RifleLight.streak(plugin,from.toLocation(eye.getWorld()),to.subtract(from),hue,heavy ? .44f : .22f);
                }
                travelled = next;
                if (hit!=null || travelled>=range) cancel();
                if (hit!=null) {
                    RifleLight.burst(plugin,eye,axis,next,hue,.3f);
                    if (hit.getHitEntity() instanceof LivingEntity target) target.damage(damage,player);
                }
            }
        }.runTaskTimer(plugin,1,1);
    }

    private void updateAim(Player player, State state) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        if (!player.isSneaking() || state.aim == null || state.aim.dot(direction) < .9985
                || state.aimOrigin.distanceSquared(eye) > .09) {
            state.aim = direction;
            state.aimOrigin = eye;
            state.steadyTicks = 0;
            return;
        }
        if (state.steadyTicks == 15) return;
        if (++state.steadyTicks == 15) {
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, .32f, 1.8f);
            player.sendActionBar(Component.text("§a狙撃チャージ完了"));
        }
    }

    private void updateGrab(Player player, State state, long now) {
        if (state.grabbed != null) {
            if (now >= state.grabbedUntil || !validGrab(player, state.grabbed)) {
                state.grabbed = null;
                return;
            }
            Mob target = state.grabbed;
            target.setVelocity(new Vector(0, Math.min(0, target.getVelocity().getY()), 0));
            if (now % 3 == 0) flame(target.getLocation().add(0, target.getHeight() * .55, 0), 6);
            return;
        }
        if (now >= state.dashUntil) return;
        var trace = trace(player, 2.6, .48, entity -> entity instanceof Mob mob
                && mob.isValid() && !mob.isDead()
                && states.values().stream().noneMatch(other -> mob.equals(other.grabbed)));
        if (trace != null && trace.getHitEntity() instanceof Mob mob) {
            state.grabbed = mob;
            state.grabbedUntil = now + 27;
            state.dashUntil = 0;
            flame(mob.getLocation().add(0, .65, 0), 16);
        }
    }

    private boolean validGrab(Player player, Mob target) {
        return target.isValid() && !target.isDead() && target.getWorld().equals(player.getWorld())
                && target.getLocation().distanceSquared(player.getLocation()) <= 16 && player.hasLineOfSight(target);
    }

    private RayTraceResult trace(Player player, double range, double width,
                                 java.util.function.Predicate<Entity> target) {
        Location eye = player.getEyeLocation();
        return player.getWorld().rayTrace(eye, eye.getDirection(), range,
                FluidCollisionMode.NEVER, true, width, target);
    }

    private boolean shotTarget(Player player, Entity entity) {
        return entity instanceof LivingEntity target && entity != player
                && !(entity instanceof org.bukkit.entity.ArmorStand) && !target.isDead()
                && (!(target instanceof Player p) || p.getGameMode() != GameMode.SPECTATOR);
    }

    private void fireDendrobium(Player player) {
        fireMountedShot(player, mounts.cannonMuzzle(player), mountNumber("dendrobium.cannon-range",42,0.1,256), mountDamage("dendrobium.cannon-damage",6), Color.fromRGB(244, 156, 255), true, mountNumber("dendrobium.cannon-hit-radius",0.22,0.01,8), RifleLight.Hue.ROSE, .48f);
    }

    private Vector mountedAim(Player player, double range) {
        Location eye = player.getEyeLocation();
        var sight = trace(player, range, mountNumber("common.aim-hit-radius",0.22,0.01,8), entity -> shotTarget(player, entity));
        return sight == null ? eye.toVector().add(eye.getDirection().multiply(range)) : sight.getHitPosition();
    }

    private void fireMountedShot(Player player, Location muzzle, double range, double damage, Color color, boolean energy, double hitRadius, RifleLight.Hue hue, float width) {
        Vector direction = mountedAim(player, range).subtract(muzzle.toVector());
        if (direction.lengthSquared() < .01) direction = player.getEyeLocation().getDirection();
        shoot(player, muzzle, direction.normalize(), range, damage, color, energy,hitRadius,hue,width);
    }

    private void fireSalvo(Player player) {
        final double range = mountNumber("dendrobium.missile-range",28,0.1,256);
        Vector aim = mountedAim(player, range);
        Vector spread = player.getEyeLocation().getDirection().crossProduct(new Vector(0, 1, 0));
        double[] ports={-6.35,-1.68,17.68,22.35};
        for(int i=0;i<mountTicks("dendrobium.missile-shots",4,1,64);i++){
            double x=ports[i%ports.length];
            Location port = mounts.weaponPort(player, x, 20.5, 14.25);
            Vector line = aim.clone().add(spread.clone().multiply((x - 8) * mountNumber("dendrobium.missile-spread",0.085,0,2))).subtract(port.toVector());
            if (line.lengthSquared() < .01) continue;
            Vector direction = line.clone().normalize();
            double reach = Math.min(line.length() + mountNumber("dendrobium.missile-aim-margin",0.25,0,8), range);
            var hit = player.getWorld().rayTrace(port, direction, reach, FluidCollisionMode.NEVER,
                    true, mountNumber("dendrobium.missile-hit-radius",0.32,0.01,8), entity -> shotTarget(player, entity));
            Vector impact = hit == null ? port.toVector().add(direction.clone().multiply(reach)) : hit.getHitPosition();
            double length = impact.distance(port.toVector());
            var exhaust = new Particle.DustTransition(Color.fromRGB(255, 223, 123), Color.fromRGB(201, 77, 33), .95f);
            for (double step = .4; step < length; step += Math.max(.65, length / 48)) {
                Location point = port.clone().add(direction.clone().multiply(step));
                point.getWorld().spawnParticle(Particle.SMOKE, point, 2, .065, .065, .065, .005);
                point.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, point, 1, 0, 0, 0, 0, exhaust);
            }
            port.getWorld().spawnParticle(Particle.EXPLOSION, impact.toLocation(port.getWorld()), 1);
            port.getWorld().spawnParticle(Particle.FLAME, impact.toLocation(port.getWorld()), 9, .16, .16, .16, .08);
            if (hit != null && hit.getHitEntity() instanceof LivingEntity target) target.damage(mountDamage("dendrobium.missile-damage",4), player);
        }
        ShotSound.MISSILE.play(player.getLocation(), .85f);
    }

    private void shoot(Player player, double range, double damage, Color color, boolean energyBeam) {
        Location eye = player.getEyeLocation();
        shoot(player, eye, eye.getDirection(), range, damage, color, energyBeam,.22,energyBeam ? RifleLight.Hue.GREEN : null, .20f);
    }

    private void shoot(Player player, Location origin, Vector direction, double range,
                       double damage, Color color, boolean energyBeam, double hitRadius, RifleLight.Hue hue, float width) {
        var hit = player.getWorld().rayTrace(origin, direction, range, FluidCollisionMode.NEVER,
                true, hitRadius, entity -> shotTarget(player, entity));
        double length = hit == null ? range : hit.getHitPosition().distance(origin.toVector());
        if (hue != null) {
            Location muzzle = origin.clone();
            if (origin.distanceSquared(player.getEyeLocation()) < .001) {
                // Offset the sniper visual below the sight, keeping its exact hit point.
                double yaw = Math.toRadians(origin.getYaw());
                Vector right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
                Vector down = direction.clone().crossProduct(right);
                muzzle.add(direction.clone().multiply(Math.min(.65, length * .5)))
                        .add(down.multiply(Math.min(.22, length * .2)));
            }
            Vector shot = origin.toVector().add(direction.clone().multiply(length)).subtract(muzzle.toVector());
            RifleLight.draw(plugin, muzzle, shot, shot.length(), hue, width, hit != null);
        } else {
            var dust = new Particle.DustOptions(color, range > 10 ? 1.2f : 1.7f);
            for (double x = .35; x <= length; x += .55)
                player.getWorld().spawnParticle(Particle.DUST, origin.clone().add(direction.clone().multiply(x)),
                        1, 0, 0, 0, 0, dust);
        }
        if (damage > 0 && hit != null && hit.getHitEntity() instanceof LivingEntity target) {
            if (energyBeam) BeamDamage.hit(target, damage, player);
            else target.damage(damage, player);
        }
    }

    private void step(Player player, double speed) {
        Vector horizontal = player.getEyeLocation().getDirection().setY(0);
        if (horizontal.lengthSquared() < .01 || !player.isOnGround()) return;
        player.setVelocity(horizontal.normalize().multiply(speed).setY(player.getVelocity().getY()));
    }

    private void flame(Location location, int count) {
        location.getWorld().spawnParticle(Particle.FLAME, location, count, .23, .23, .23, .035);
    }

    boolean command(CommandSender sender, String type) {
        Kind kind = Kind.find(type);
        for (String control : kind.controls) sender.sendMessage(control);
        return true;
    }

    private void clear(Player player) {
        forget(player);
        mounts.clear(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWaveRiderDismount(EntityDismountEvent event) {
        if (event.isCancellable() && event.getEntity() instanceof Player player
                && mounts.reservesSneak(player, event.getDismounted())) event.setCancelled(true);
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        prepareControllers(player);
        mounts.concealFromNewObserver(player);
    }

    private void prepareControllers(Player player) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) controllerKind(player, slot);
        mounts.restoreCooldowns(player);
    }
    @EventHandler public void onRespawn(PlayerRespawnEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.getPlayer().isOnline()) prepareControllers(event.getPlayer());
        });
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) {
        brandOffhand.recoverIfNeeded(event.getPlayer());
        clear(event.getPlayer());
    }
    @EventHandler public void onDeath(PlayerDeathEvent event) {
        brandOffhand.onDeath(event);
        clear(event.getEntity());
    }
    @EventHandler public void onWorldChange(PlayerChangedWorldEvent event) {
        brandOffhand.recoverIfNeeded(event.getPlayer());
        clear(event.getPlayer());
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHeld(PlayerItemHeldEvent event) {
        Player player = event.getPlayer();
        if (controllerKind(player, event.getNewSlot()) != Kind.CROSSBONE)
            brandOffhand.recoverIfNeeded(player);
        forget(player);
    }
}
