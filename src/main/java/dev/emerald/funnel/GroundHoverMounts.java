package dev.emerald.funnel;

import io.papermc.paper.entity.TeleportFlag;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boat;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Ground-limited mounts with separate seat and hover rendering. */
final class GroundHoverMounts {
    enum Kind {
        WAVERIDER("waverider_hull", .30, 1.95f, 1.90f, 3.35, false, 0, .34),
        DENDROBIUM("dendrobium_hull", .30, 2.70f, 2.35f, 4.8, false, .62, .87),
        NEO_ZEONG("neozeong_hull", .225, 5.5f, 5.5f, 4, false, 2.45, 7.98),
        BASE_JABBER("basejabber_hull", .30, 2.12f, 1.78f, 3.9, true, 0, .24);

        final String model;
        final double speed, approach, seatHeight, hoverHeight;
        final float scale, heightScale;
        final boolean rearSeat;

        Kind(String model, double speed, float scale, float heightScale, double approach,
                boolean rearSeat, double seatHeight, double hoverHeight) {
            this.model = model;
            this.speed = speed;
            this.scale = scale;
            this.heightScale = heightScale;
            this.approach = approach;
            this.rearSeat = rearSeat;
            this.seatHeight = seatHeight;
            this.hoverHeight = hoverHeight;
        }
    }

    private final JavaPlugin plugin;
    private final NamespacedKey marker;
    private final NamespacedKey ramLockout;
    boolean occupied() { return !rides.isEmpty(); }

    private final Map<UUID, Ride> rides = new HashMap<>();

    private static final class Ride {
        final ArmorStand seat;
        final ArmorStand rear;
        final ItemDisplay hull;
        final Kind kind;
        final Interaction rearBoarding;
        final long summoned;
        float yaw;
        boolean ridden;
        Player pilot;
        int ramTicks;
        int weapon;
        long fieldUntil, nextFlash;
        final NeoArmMotion motion = new NeoArmMotion();
        ItemDisplay[] arms;
        final long[] recoil = {-100,-100};
        Location safeGround;
        Vector drift = new Vector();
        double turnRate;

        Ride(ArmorStand seat, ItemDisplay hull, Kind kind, ArmorStand rear, Interaction rearBoarding,
                long summoned, Location ground, float yaw) {
            this.seat = seat;
            this.rear = rear;
            this.hull = hull;
            this.kind = kind;
            this.rearBoarding = rearBoarding;
            this.summoned = summoned;
            this.safeGround = ground;
            this.yaw = yaw;
        }
    }

    GroundHoverMounts(JavaPlugin plugin) {
        this.plugin = plugin;
        marker = new NamespacedKey(plugin, "wave_rider");
        ramLockout = new NamespacedKey(plugin, "wave_rider_ram_lockout");
        for (var world : (FunnelArmorPlugin.hotStart ? java.util.List.<org.bukkit.World>of() : Bukkit.getWorlds())) {
            for (var entity : world.getEntitiesByClasses(ItemDisplay.class, ArmorStand.class, Boat.class, Interaction.class)) {
                if (entity.getPersistentDataContainer().has(marker, PersistentDataType.BYTE))
                    entity.remove();
            }
        }
    }

    private double number(String key,double fallback,double min,double max) {
        double v=plugin.getConfig().getDouble("hover-mounts."+key,fallback);
        return Double.isFinite(v)?Math.clamp(v,min,max):fallback;
    }
    private int integer(String key,int fallback,int min,int max) {
        return Math.clamp(plugin.getConfig().getInt("hover-mounts."+key,fallback),min,max);
    }

    private int deploymentTicks(Kind kind){
        int shared=integer("common.deployment-ticks",1200,0,120000);
        return integer(kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".deployment-ticks",kind==Kind.BASE_JABBER?0:shared,0,120000);
    }
    private double storageSeconds(Kind kind){
        double shared=number("common.storage-cooldown-seconds",10,0,86400);
        return number(kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".storage-cooldown-seconds",kind==Kind.BASE_JABBER?0:shared,0,86400);
    }

    void toggle(Player player, Kind kind) {
        UUID owner = player.getUniqueId();
        Ride active = rides.get(owner);
        if (active != null) {
            if (active.kind == kind) clear(owner);
            return;
        }
        if (boardingLocked(player, kind)) return;
        if (player.isInsideVehicle() || !player.isOnGround()) return;
        Location origin = player.getLocation();
        Location ahead = origin.clone().add(forward(origin.getYaw()).multiply(number(kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".summon-distance",kind.approach,0.1,32)));
        Location ground = surface(ahead, number("common.summon-search-above",1.2,0,256), number("common.summon-search-depth",2.3,0,256));
        if (ground == null || !clearance(ground) || !pilotSpace(kind, ground)
                || origin.getWorld().rayTraceBlocks(origin.clone().add(0, number("common.summon-ray-height",0.8,0,256), 0),
                        forward(origin.getYaw()), number(kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".summon-distance",kind.approach,0.1,32), FluidCollisionMode.ALWAYS, true) != null) return;

        ground.setYaw(origin.getYaw());
        ground.setPitch(0);
        ArmorStand seat = spawnSeat(ground.clone().add(0, seatHeight(kind), 0));
        ArmorStand rear = null;
        Interaction rearBoarding = null;
        ItemDisplay hull = null;
        ItemDisplay[] arms = kind == Kind.NEO_ZEONG ? new ItemDisplay[2] : null;
        try {
            if (seat.collidesAt(seat.getLocation())) {
                seat.remove();
                return;
            }
            if (kind.rearSeat) {
                Location rearGround = rearPosition(ground, origin.getYaw());
                if (!clearance(rearGround)) {
                    seat.remove();
                    return;
                }
                rear = spawnSeat(rearGround);
                rearBoarding = ground.getWorld().spawn(rearGround, Interaction.class, d -> {
                    d.setInteractionWidth((float)number("common.rear-interaction-width",0.9,0.1,8));
                    d.setInteractionHeight((float)number("common.rear-interaction-height",0.72,0.1,8));
                    d.setPersistent(false);
                    d.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
                });
            }
            Location spawn = ground.clone().add(0, number(kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".hover-height",kind.hoverHeight,0,8) + number("common.descent-height",3.8,0,256), 0);
            hull = spawnDisplay(spawn,kind,arms == null ? kind.model : "neozeong_torso");
            if (arms != null) {
                arms[0] = spawnDisplay(spawn,kind,"neozeong_arm_l");
                arms[1] = spawnDisplay(spawn,kind,"neozeong_arm_r");
            }
            Ride ride = new Ride(seat, hull, kind, rear, rearBoarding, Bukkit.getCurrentTick(), ground, origin.getYaw());
            ride.arms = arms;
            rides.put(owner,ride);
            ground.getWorld().playSound(ground, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, .55f, .7f);
        } catch (RuntimeException error) {
            seat.remove();
            if (rear != null) rear.remove();
            if (rearBoarding != null) rearBoarding.remove();
            if (hull != null) hull.remove();
            if (arms != null) for (ItemDisplay arm : arms) if (arm != null) arm.remove();
            throw error;
        }
    }

    private ArmorStand spawnSeat(Location location) {
        return location.getWorld().spawn(location, ArmorStand.class, stand -> {
            stand.setVisible(false);
            stand.setSmall(true);
            stand.setInvulnerable(true);
            stand.setPersistent(false);
            stand.setCanTick(true);
            // Native velocity needs travel enabled even though there is no vertical gravity.
            stand.getAttribute(Attribute.GRAVITY).setBaseValue(0);
            stand.getAttribute(Attribute.SCALE).setBaseValue(number("common.seat-scale",0.62,0.1,4));
            stand.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
        });
    }

    boolean boardRear(Player player, Entity clicked) {
        for (Ride ride : rides.values()) {
            if (!clicked.equals(ride.rearBoarding) && !clicked.equals(ride.rear)) continue;
            if (ride.ridden && !player.isInsideVehicle() && ride.rear.getPassengers().isEmpty()
                    && ride.rear.getWorld() == player.getWorld()
                    && player.getLocation().distanceSquared(ride.rear.getLocation()) <= Math.pow(number("common.rear-boarding-reach",3.5,0.1,256),2))
                ride.rear.addPassenger(player);
            return true;
        }
        return false;
    }

    boolean clickSeat(Player player, Entity clicked, Kind controller) {
        for (Ride ride : rides.values()) {
            if (!clicked.equals(ride.seat)) continue;
            if (controller != null && ride == rides.get(player.getUniqueId())) board(player, controller);
            return true;
        }
        return false;
    }

    Location cannonMuzzle(Player player) {
        return hullPoint(rides.get(player.getUniqueId()), -9.65, 12.30, 31.96);
    }

    Location weaponPort(Player player, double x, double y, double z) {
        return hullPoint(rides.get(player.getUniqueId()), x, y, z);
    }

    private Location hullPoint(Ride ride, double x, double y, double z) {
        Vector ahead = forward(ride.yaw);
        Vector side = new Vector(ahead.getZ(), 0, -ahead.getX());
        return ride.hull.getLocation()
                .add(ahead.multiply((z - 8) / 16 * (float)number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".model-scale",ride.kind.scale,0.1,8)))
                .add(side.multiply((x - 8) / 16 * (float)number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".model-scale",ride.kind.scale,0.1,8)))
                .add(0, (y - 8) / 16 * (float)number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".model-height-scale",ride.kind.heightScale,0.1,8), 0);
    }

    boolean driving(Player player, Kind kind) {
        Ride ride = rides.get(player.getUniqueId());
        return ride != null && ride.kind == kind && ride.ridden && ride.seat.equals(player.getVehicle());
    }

    private double seatHeight(Kind kind) {
        if (kind == Kind.NEO_ZEONG) {
            // Eye at local y=15.5. Account for the passenger attachment and seated eye.
            return number("neozeong.hover-height",kind.hoverHeight,0,8)
                    + 7.5/16*number("neozeong.model-height-scale",kind.heightScale,.1,8)
                    - 1.65 + number("neozeong.head-offset",0,-2,2);
        }
        return number(kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".seat-height",kind.seatHeight,0,4);
    }

    private Location boardingPoint(Ride ride) {
        return ride.kind==Kind.NEO_ZEONG ? ride.safeGround : ride.seat.getLocation();
    }

    int neoWeapon(Player player, boolean cycle) {
        Ride ride = rides.get(player.getUniqueId());
        if (cycle) ride.weapon = (ride.weapon+1)%3;
        return ride.weapon;
    }

    void startField(Player player, long until) {
        Ride ride = rides.get(player.getUniqueId());
        ride.fieldUntil = until;
        player.getWorld().playSound(player.getLocation(),Sound.BLOCK_BEACON_ACTIVATE,1f,1.6f);
        fieldPulse(ride, true);
    }

    boolean absorbBeam(Player player) {
        if (!driving(player,Kind.NEO_ZEONG)) return false;
        Ride ride = rides.get(player.getUniqueId());
        long now = Bukkit.getCurrentTick();
        if (now>=ride.fieldUntil) return false;
        if (now>=ride.nextFlash) {
            ride.nextFlash = now+4;
            fieldPulse(ride,true);
            player.getWorld().playSound(player.getLocation(),Sound.ITEM_SHIELD_BLOCK,.7f,1.9f);
        }
        return true;
    }

    private void fieldPulse(Ride ride, boolean flash) {
        var tint = new Particle.DustTransition(org.bukkit.Color.fromRGB(72,221,255),
                org.bukkit.Color.WHITE,flash ? 1.6f : .95f);
        for (int side : new int[]{-1,1}) {
            Location lens = hullPoint(ride,8+side*4.46,9.05,6.86);
            lens.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION,lens,flash?12:2,.13,.13,.13,0,tint);
        }
        int count = flash ? 40 : 12;
        double phase = Bukkit.getCurrentTick()*.13;
        for (int i=0;i<count;i++) {
            double a = 2*Math.PI*i/count+phase;
            Location edge = hullPoint(ride,8+14*Math.cos(a),10+4*Math.sin(phase+2*a),1+14*Math.sin(a));
            edge.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION,edge,1,0,0,0,0,tint);
        }
    }

    private ItemDisplay spawnDisplay(Location at, Kind kind, String model) {
        ItemStack item = new ItemStack(Material.PAPER);
        var meta = item.getItemMeta();
        meta.setItemModel(new NamespacedKey("funnel", model));
        item.setItemMeta(meta);
        return at.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.setItemStack(item);
            if (kind == Kind.NEO_ZEONG) display.setViewRange(2f);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setTeleportDuration(2);
            display.setInterpolationDuration(1);
            display.setPersistent(false);
            display.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
        });
    }

    void triggerFingers(Player player) {
        if (!driving(player,Kind.NEO_ZEONG)) return;
        Ride ride = rides.get(player.getUniqueId());
        if (ride.motion.trigger(Bukkit.getCurrentTick(), integer("neozeong.arm-windup-ticks",3,0,40),
                integer("neozeong.arm-extend-ticks",8,1,60), integer("neozeong.arm-return-ticks",14,1,80),
                integer("neozeong.burst-ticks",9,1,40))) {
            player.getWorld().playSound(player.getLocation(),Sound.BLOCK_PISTON_EXTEND,.68f,.57f);
        }
    }

    boolean fingerReady(Player player,long now) {
        return driving(player,Kind.NEO_ZEONG) && rides.get(player.getUniqueId()).motion.fire(
                now,integer("neozeong.finger-interval-ticks",3,1,40));
    }

    // Model-space shoulder pivot. Rotate before applying the independent height scale.
    private record ArmPose(Quaternionf rotation, Vector3f offset) {
        Vector3f point(float x,float y,float z) {
            return rotation.transform(new Vector3f(x-8,y-8,z-8)).add(offset).add(8,8,8);
        }
    }

    private static ArmPose pose(Ride ride,int index,long now,float pitch) {
        double reach = ride.motion.amount(now);
        double kick = Math.max(0,1-(now-ride.recoil[index])/3.0);
        double idle = Math.sin((now-ride.summoned)*.085+index*1.6)*(1-Math.abs(reach));
        float angle = (float)Math.toRadians((-18+Math.clamp(pitch*.25,-10,10))*reach + idle*.85 - kick*2);
        Quaternionf rotation = new Quaternionf().rotateX(angle);
        Vector3f pivot = new Vector3f(0,5.5f,-5);
        Vector3f offset = new Vector3f(pivot).sub(rotation.transform(new Vector3f(pivot)));
        offset.z += (float)(reach*.55-kick*.64);
        return new ArmPose(rotation,offset);
    }

    Location fingerTip(Player player,int index,double dx,double dy) {
        Ride ride = rides.get(player.getUniqueId());
        long now = Bukkit.getCurrentTick();
        ArmPose pose = pose(ride,index,now,player.getLocation().getPitch());
        Vector3f tip = pose.point((float)(8+(index==0 ? -1 : 1)*(9.7+dx)),(float)(5.45+dy),12.65f);
        ride.recoil[index] = now;
        Location at = hullPoint(ride,tip.x,tip.y,tip.z);
        at.getWorld().spawnParticle(Particle.FLASH,at,1,0,0,0,0,org.bukkit.Color.fromRGB(255,105,160));
        return at;
    }

    void board(Player player, Kind kind) {
        Ride ride = rides.get(player.getUniqueId());
        if (ride == null || ride.kind != kind || ride.ridden || player.isInsideVehicle() || !ride.seat.isValid()
                || Bukkit.getCurrentTick() - ride.summoned < integer("common.descent-ticks",20,1,120000)
                || player.getWorld() != ride.seat.getWorld()
                || player.getLocation().distanceSquared(boardingPoint(ride)) > Math.pow(number("common.boarding-reach",5.5,0.1,256),2)
                || !player.hasLineOfSight(ride.seat) || !clearance(ride.seat.getLocation())) return;
        if (boardingLocked(player, kind)) return;
        ride.ridden = ride.seat.addPassenger(player);
        if (ride.ridden && (ride.kind == Kind.WAVERIDER || ride.kind == Kind.NEO_ZEONG)) {
            ride.pilot = player;
            conceal(player);
        }
    }

    static NamespacedKey cooldownGroup(Kind kind) {
        return new NamespacedKey("funnel", kind.model + "_deployment");
    }

    private NamespacedKey cooldownExpiry(Kind kind) {
        return kind == Kind.WAVERIDER ? ramLockout : cooldownGroup(kind);
    }

    private int remainingCooldown(Player player, Kind kind) {
        long until = player.getPersistentDataContainer().getOrDefault(
                cooldownExpiry(kind), PersistentDataType.LONG, 0L);
        return (int) Math.clamp((until - System.currentTimeMillis() + 49) / 50, 0, Integer.MAX_VALUE);
    }

    void restoreCooldowns(Player player) {
        for (Kind kind : Kind.values()) {
            int remaining = remainingCooldown(player, kind);
            if (remaining > 0) player.setCooldown(cooldownGroup(kind), remaining);
        }
    }

    private void startCooldown(Player player, Kind kind, long milliseconds) {
        NamespacedKey key = cooldownExpiry(kind);
        var data = player.getPersistentDataContainer();
        long until = System.currentTimeMillis() + milliseconds;
        long previous = data.getOrDefault(key, PersistentDataType.LONG, 0L);
        if (previous > until) return;
        data.set(key, PersistentDataType.LONG, until);
        player.setCooldown(cooldownGroup(kind), remainingCooldown(player, kind));
    }

    private boolean boardingLocked(Player player, Kind kind) {
        return remainingCooldown(player, kind) > 0;
    }

    boolean reservesSneak(Player player, Entity vehicle) {
        Ride ride = rides.get(player.getUniqueId());
        return ride != null && (ride.kind == Kind.WAVERIDER || ride.kind == Kind.NEO_ZEONG) && ride.ridden && ride.seat.equals(vehicle);
    }

    boolean ramming(Player player) {
        Ride ride = rides.get(player.getUniqueId());
        return ride != null && ride.ramTicks > 0;
    }

    void startRam(Player player) {
        Ride ride = rides.get(player.getUniqueId());
        if (ride == null || ride.kind != Kind.WAVERIDER || !driving(player, Kind.WAVERIDER) || ride.ramTicks > 0) return;
        ride.yaw = player.getLocation().getYaw();
        ride.ramTicks = integer("waverider.ram-ticks",100,1,120000);
        startCooldown(player, Kind.WAVERIDER, (long)(number("waverider.ram-lockout-seconds",60,0,86400)*1000));
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1f, 1.4f);
    }

    @SuppressWarnings("removal")
    private boolean advanceRam(Player player, Ride ride, Location center) {
        Vector step = forward(ride.yaw).multiply(number("waverider.ram-step",0.24,0.01,4));
        Location next = center;
        boolean impact = false;
        for (int i = 0; i < integer("waverider.ram-substeps",4,1,32); i++) {
            Location candidate = surface(next.clone().add(step), number("waverider.ram-search-above",0.61,0.01,8), number("waverider.ram-search-depth",1.17,0.01,16));
            if (candidate == null || !clearance(candidate)) {
                impact = true;
                break;
            }
            next = candidate;
            Location nose = next.clone().add(forward(ride.yaw).multiply(number("waverider.ram-nose-distance",2.65,0,256))).add(0, number("waverider.ram-nose-height",0.58,0,256), 0);
            if (!nose.isChunkLoaded() || !nose.getBlock().isPassable()
                    || !nose.getWorld().getNearbyEntities(nose, number("waverider.ram-hit-radius",0.56,0.01,8), number("waverider.ram-hit-height",0.57,0.01,8), number("waverider.ram-hit-radius",.56,.01,8),
                            entity -> ramTarget(player, entity)).isEmpty()) {
                impact = true;
                break;
            }
        }
        next.setYaw(ride.yaw);
        if (next != center && !moveSeat(ride, next)) return true;
        ride.seat.setVelocity(new Vector());
        Location hull = next.clone().add(0, number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".hover-height",ride.kind.hoverHeight,0,8), 0);
        hull.setYaw(ride.yaw);
        hull.setPitch(0);
        ride.hull.teleport(hull);
        exhaustCloud(next, forward(ride.yaw));
        if (impact || ride.ramTicks == 1) return true;
        ride.ramTicks--;
        return false;
    }

    private static boolean ramTarget(Player player, Entity entity) {
        return entity instanceof LivingEntity living && !entity.equals(player)
                && !(entity instanceof ArmorStand) && !living.isDead()
                && (!(entity instanceof Player target) || target.getGameMode() != org.bukkit.GameMode.SPECTATOR);
    }

    private void detonateRam(Ride ride) {
        Player player = ride.pilot;
        if (player == null || player.isDead()) return;
        startCooldown(player, Kind.WAVERIDER, (long)(number("waverider.ram-lockout-seconds",60,0,86400)*1000));
        player.setHealth(Math.min(player.getHealth(), number("waverider.ram-remaining-hp",1,0,2048)));
        player.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, integer("waverider.ram-nausea-ticks",200,0,120000), integer("waverider.ram-nausea-amplifier",0,0,255)));

        Location blast = hullPoint(ride, 8, 10, 30);
        var world = blast.getWorld();
        if (player.getWorld() != world || !blast.isChunkLoaded()) return;
        world.spawnParticle(Particle.EXPLOSION_EMITTER, blast, 1);
        world.spawnParticle(Particle.CLOUD, blast, 32, .9, .5, .9, .06);
        world.playSound(blast, Sound.ENTITY_GENERIC_EXPLODE, 1.2f, .85f);
        double radius=number("waverider.ram-blast-radius",3,0.1,64);
        for (Entity entity : world.getNearbyEntities(blast, radius, radius, radius, target -> ramTarget(player, target))) {
            LivingEntity target = (LivingEntity) entity;
            Vector delta = target.getEyeLocation().toVector().subtract(blast.toVector());
            double distance = delta.length();
            if (distance > radius || (distance > .01 && world.rayTraceBlocks(blast, delta, distance,
                    FluidCollisionMode.NEVER, true) != null)) continue;
            target.damage(DamageSettings.read(plugin.getConfig(),"hover-mounts.waverider.ram-damage",12) * Math.max(0,1-distance/number("waverider.ram-falloff-distance",4,0.1,128)), player);
        }
    }

    @SuppressWarnings("removal")
    void tick(Player player) {
        UUID owner = player.getUniqueId();
        Ride ride = rides.get(owner);
        if (ride == null) return;
        long age = Bukkit.getCurrentTick() - ride.summoned;
        if (!ride.seat.isValid() || !ride.hull.isValid()
                || (ride.arms != null && (!ride.arms[0].isValid() || !ride.arms[1].isValid()))
                || (ride.rear != null && (!ride.rear.isValid() || !ride.rearBoarding.isValid()))
                || player.getWorld() != ride.seat.getWorld()
                || (ride.ridden && !ride.seat.equals(player.getVehicle()))
                || player.getLocation().distanceSquared(ride.ridden ? ride.seat.getLocation() : boardingPoint(ride)) >= Math.pow(number("common.storage-distance",10,0.1,256),2)
                || (deploymentTicks(ride.kind)>0 && age>=deploymentTicks(ride.kind))) {
            clear(owner);
            return;
        }
        Location center = ride.seat.getLocation().subtract(0, seatHeight(ride.kind), 0);
        if (ride.ridden) {
            if (ride.pilot != null) refreshLocalConcealment(player);
            if (ride.fieldUntil>0) {
                if (Bukkit.getCurrentTick()>=ride.fieldUntil) {
                    ride.fieldUntil = 0;
                    player.getWorld().playSound(player.getLocation(),Sound.BLOCK_BEACON_DEACTIVATE,.7f,1.5f);
                } else if (age%4==0) fieldPulse(ride,false);
            }
            if (ride.ramTicks > 0) {
                if (advanceRam(player, ride, center)) clear(owner);
                return;
            }
            var input = player.getCurrentInput();
            if (input.isSneak() && ride.kind != Kind.WAVERIDER) {
                clear(owner);
                return;
            }
            double throttle = (input.isForward() ? 1 : 0) - (input.isBackward() ? 1 : 0);
            double steering = (input.isRight() ? 1 : 0) - (input.isLeft() ? 1 : 0);
            ride.turnRate = ride.turnRate * number("common.turn-inertia",0.72,0,0.99) + steering * number("common.turn-input",1.2,0,30);
            float priorYaw = ride.yaw;
            ride.yaw += (float) ride.turnRate;
            center.setYaw(ride.yaw);
            Vector desired = forward(ride.yaw).multiply(throttle * number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".speed",ride.kind.speed,0,4));
            ride.drift.multiply(throttle == 0 ? number("common.coast-inertia",0.84,0,0.99) : number("common.drive-inertia",0.75,0,0.99)).add(desired.multiply(number("common.acceleration",0.25,0,1)));
            if (ride.drift.lengthSquared() < Math.pow(number("common.stop-speed",0.01,0,1),2)) ride.drift.zero();
            if (!pilotSpace(ride.kind, center.clone().add(ride.drift))) ride.drift.zero();
            center = followGround(ride, center, throttle);

            if (ride.rear != null) {
                Location rear = rearPosition(center.clone().add(ride.drift), ride.yaw);
                if (!ride.rear.collidesAt(rear) && clearance(rear)) {
                    ride.rear.setVelocity(rear.toVector().subtract(ride.rear.getLocation().toVector()));
                } else {
                    ride.yaw = priorYaw;
                    ride.drift.zero();
                    ride.rear.setVelocity(new Vector());
                }
                Location rearNow = ride.rear.getLocation();
                if (rearNow.distanceSquared(ride.rearBoarding.getLocation()) > .0001)
                    ride.rearBoarding.teleport(rearNow);
            }
            ride.seat.setVelocity(ride.drift.clone());
            if (ride.drift.lengthSquared() > .003 && age % 4 == 0) exhaustCloud(center, forward(ride.yaw));
        }
        double descent = 1 - Math.clamp(age / (double) integer("common.descent-ticks",20,1,120000), 0, 1);
        Location visible = center.clone().add(0, number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".hover-height",ride.kind.hoverHeight,0,8) + descent * descent * number("common.descent-height",3.8,0,256)
                + Math.sin(age * number("common.hover-bob-speed",0.22,0,4)) * number("common.hover-bob-amplitude",0.045,0,2), 0);
        visible.setYaw(ride.yaw);
        visible.setPitch(0);
        ride.hull.teleport(visible);
        if (ride.kind == Kind.DENDROBIUM && descent == 0 && age % 3 == 0) {
            for (double x : new double[]{-4.7, 20.7}) {
                Location exhaust = hullPoint(ride, x, 4.85, -7.1);
                Vector trail = forward(ride.yaw).multiply(-.37).setY(-.43);
                exhaust.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, exhaust, 0,
                        trail.getX(), trail.getY(), trail.getZ(), .35);
            }
        }
        ride.hull.setTransformation(new Transformation(new Vector3f(),
                new Quaternionf(), new Vector3f((float)number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".model-scale",ride.kind.scale,0.1,8), (float)number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".model-height-scale",ride.kind.heightScale,0.1,8),
                        (float)number(ride.kind.name().toLowerCase(java.util.Locale.ROOT).replace("_","")+".model-scale",ride.kind.scale,0.1,8)), new Quaternionf()));
        if (ride.arms != null) {
            Vector3f scale = ride.hull.getTransformation().getScale();
            for (int i=0;i<ride.arms.length;i++) {
                ItemDisplay arm = ride.arms[i];
                ArmPose pose = pose(ride,i,Bukkit.getCurrentTick(),player.getLocation().getPitch());
                arm.teleport(visible);
                arm.setTransformation(new Transformation(new Vector3f(pose.offset).mul(scale).div(16f),
                        new Quaternionf(),scale,pose.rotation));
                arm.setInterpolationDelay(0);
            }
        }
    }

    private static void exhaustCloud(Location location, Vector ahead) {
        location.getWorld().spawnParticle(Particle.CLOUD,
                location.clone().subtract(ahead.clone().multiply(.95)).add(0, .28, 0), 2, .16, .06, .16, .01);
    }

    @SuppressWarnings("removal")
    private boolean moveSeat(Ride ride, Location ground) {
        Location destination = ground.clone().add(0, seatHeight(ride.kind), 0);
        if (!pilotSpace(ride.kind, ground) || !destination.isChunkLoaded() || ride.seat.collidesAt(destination)) return false;
        Location rear = ride.rear == null ? null : rearPosition(ground, ground.getYaw());
        if (rear != null && (!clearance(rear) || ride.rear.collidesAt(rear))) return false;
        if (!ride.seat.teleport(destination, TeleportFlag.EntityState.RETAIN_PASSENGERS,
                TeleportFlag.Relative.VELOCITY_X, TeleportFlag.Relative.VELOCITY_Z)) return false;
        if (rear != null) ride.rear.teleport(rear, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        return true;
    }

    private Location followGround(Ride ride, Location center, double throttle) {
        if (throttle != 0 || ride.drift.lengthSquared() > Math.pow(number("common.stop-speed",.01,0,1),2)) {
            Vector heading = throttle == 0 ? ride.drift.clone().normalize() : forward(ride.yaw).multiply(throttle);
            for (int sample = 1; sample <= integer("common.step-samples",9,1,128); sample++) {
                Location ahead = center.clone().add(heading.clone().multiply(number("common.step-probe",1.05,0.01,16) * sample / integer("common.step-samples",9,1,128)));
                Location step = surface(ahead, number("common.step-limit",2,0.1,16) - number("common.ground-gap",0.012,0.001,0.1), number("common.step-limit",2,0.1,16), number("common.step-probe-radius",0.2,0,2));
                if (step != null && step.getY() > center.getY() + number("common.floor-epsilon",0.035,0.001,0.2)
                        && clearance(step) && moveSeat(ride, step)) {
                    ride.safeGround = step;
                    return step;
                }
            }
        }
        Location support = surface(center, number("common.support-search-above",0.06,0,2), number("common.step-limit",2,0.1,16) + number("common.support-search-margin",0.1,0,2));
        if (support != null) {
            double drop = center.getY() - support.getY();
            if (Math.abs(drop) <= number("common.floor-epsilon",0.035,0.001,0.2) && clearance(support)) {
                ride.safeGround = center;
                return center;
            }
            if (drop > number("common.floor-epsilon",0.035,0.001,0.2) && drop <= number("common.step-limit",2,0.1,16) + number("common.floor-epsilon",0.035,0.001,0.2)) {
                if (clearance(support) && moveSeat(ride, support)) {
                    ride.safeGround = support;
                    return support;
                }
                // Wait until the rear seat has cleared the ledge.
                return center;
            }
        }
        ride.drift.zero();
        Location safe = ride.safeGround.clone();
        safe.setYaw(ride.yaw);
        ride.seat.setVelocity(new Vector());
        return moveSeat(ride, safe) ? safe : center;
    }

    private Location rearPosition(Location center, float heading) {
        return center.clone().subtract(forward(heading).multiply(number("common.rear-offset",1.15,0,256)));
    }

    private static Vector forward(float yaw) {
        double radians = Math.toRadians(yaw);
        return new Vector(-Math.sin(radians), 0, Math.cos(radians));
    }

    private Location surface(Location aim, double above, double reach) {
        return surface(aim, above, reach, 0);
    }

    private Location surface(Location aim, double above, double reach, double radius) {
        var world = aim.getWorld();
        double top = aim.getY() + above;
        double bottom = top - reach;
        double highest = Double.NEGATIVE_INFINITY;
        double liquidTop = Double.NEGATIVE_INFINITY;
        // Fences and walls extend into the cell above the block that owns the shape.
        int minY = Math.max(Location.locToBlock(bottom) - 1, world.getMinHeight());
        int maxY = Math.min(Location.locToBlock(top), world.getMaxHeight() - 1);
        for (int x = Location.locToBlock(aim.getX() - radius); x <= Location.locToBlock(aim.getX() + radius); x++) {
            for (int z = Location.locToBlock(aim.getZ() - radius); z <= Location.locToBlock(aim.getZ() + radius); z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) return null;
                for (int y = maxY; y >= minY; y--) {
                    var block = world.getBlockAt(x, y, z);
                    if (block.isLiquid() && y + 1 >= bottom && y <= top) liquidTop = Math.max(liquidTop, y + 1);
                    double hit = supportTop(block.getCollisionShape().getBoundingBoxes(),
                            aim.getX() - x, aim.getZ() - z, bottom - y, top - y, radius);
                    highest = Math.max(highest, hit + y);
                }
            }
        }
        if (!Double.isFinite(highest) || liquidTop >= highest) return null;
        return aim.clone().set(aim.getX(), highest + number("common.ground-gap",0.012,0.001,0.1), aim.getZ());
    }

    static double supportTop(Iterable<BoundingBox> shapes, double x, double z, double minY, double maxY, double radius) {
        double highest = Double.NEGATIVE_INFINITY;
        for (BoundingBox box : shapes) {
            double y = box.getMaxY();
            if (x + radius >= box.getMinX() && x - radius <= box.getMaxX()
                    && z + radius >= box.getMinZ() && z - radius <= box.getMaxZ()
                    && y >= minY && y <= maxY) highest = Math.max(highest, y);
        }
        return highest;
    }

    private boolean pilotSpace(Kind kind, Location ground) {
        if (kind != Kind.NEO_ZEONG) return true;
        double seat = seatHeight(kind);
        return ground.getY()+number("neozeong.hover-height",kind.hoverHeight,0,8)
                +1.5*number("neozeong.model-height-scale",kind.heightScale,.1,8) < ground.getWorld().getMaxHeight()
                && clearance(ground.clone().add(0,seat,0));
    }

    private boolean clearance(Location base) {
        var world = base.getWorld();
        var space = new BoundingBox(base.getX() - number("common.clearance-half-width",0.27,0.05,4), base.getY(), base.getZ() - number("common.clearance-half-width",.27,.05,4),
                base.getX() + number("common.clearance-half-width",.27,.05,4), base.getY() + number("common.clearance-height",2.55,0.1,8), base.getZ() + number("common.clearance-half-width",.27,.05,4));
        if (space.getMinY() < world.getMinHeight() || space.getMaxY() >= world.getMaxHeight()) return false;
        for (int x = Location.locToBlock(space.getMinX()); x <= Location.locToBlock(space.getMaxX()); x++) {
            for (int z = Location.locToBlock(space.getMinZ()); z <= Location.locToBlock(space.getMaxZ()); z++) {
                if (!world.isChunkLoaded(x >> 4, z >> 4)) return false;
                for (int y = Math.max(world.getMinHeight(), Location.locToBlock(space.getMinY()) - 1);
                        y <= Location.locToBlock(space.getMaxY()); y++) {
                    var block = world.getBlockAt(x, y, z);
                    if (block.isLiquid() && y + 1 > space.getMinY()) return false;
                    for (BoundingBox shape : block.getCollisionShape().getBoundingBoxes()) {
                        if (space.overlaps(shape.shift(x, y, z))) return false;
                    }
                }
            }
        }
        return true;
    }

    private void conceal(Player rider) {
        for (Player observer : Bukkit.getOnlinePlayers()) hideFrom(observer, rider);
        refreshLocalConcealment(rider);
    }

    private void hideFrom(Player observer, Player rider) {
        if (rider != null && !rider.equals(observer) && rider.isVisibleByDefault()) {
            observer.hideEntity(plugin, rider);
        }
    }

    void concealFromNewObserver(Player observer) {
        for (Ride ride : rides.values()) {
            hideFrom(observer, ride.pilot);
        }
    }

    private void refreshLocalConcealment(Player rider) {
        // Paper's viewer visibility cannot hide the local player's own skin.
        // A short effect fades on dismount and leaves existing invisibility alone.
        var effect = rider.getPotionEffect(PotionEffectType.INVISIBILITY);
        if (effect == null && rider.isInvisible()) return;
        if (effect != null && (effect.isInfinite() || effect.getDuration() > 2
                || effect.getAmplifier() != 0 || effect.isAmbient() || effect.hasParticles() || effect.hasIcon())) return;
        rider.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY,
                integer("waverider.rider-concealment-ticks",5,3,20), 0, false, false, false));
    }

    private void reveal(Player rider) {
        if (rider == null || !rider.isVisibleByDefault()) return;
        for (Player observer : Bukkit.getOnlinePlayers()) {
            if (!observer.equals(rider)) observer.showEntity(plugin, rider);
        }
    }

    void clear(UUID owner) {
        Ride ride = rides.remove(owner);
        if (ride == null) return;
        Player ownerPlayer = Bukkit.getPlayer(owner);
        if (ownerPlayer != null && storageSeconds(ride.kind)>0)
            startCooldown(ownerPlayer, ride.kind, (long)(storageSeconds(ride.kind)*1000));
        reveal(ride.pilot);
        ride.seat.eject();
        if (ride.kind==Kind.NEO_ZEONG && ride.ridden && ownerPlayer!=null && !ownerPlayer.isDead()
                && ownerPlayer.getWorld()==ride.safeGround.getWorld()
                && ownerPlayer.getLocation().distanceSquared(ride.seat.getLocation())<9
                && clearance(ride.safeGround)) {
            Location exit = ride.safeGround.clone();
            exit.setDirection(ownerPlayer.getLocation().getDirection());
            ownerPlayer.teleport(exit);
            ownerPlayer.setFallDistance(0);
        }
        try {
            if (ride.ramTicks > 0) detonateRam(ride);
        } finally {
            ride.seat.remove();
            ride.hull.remove();
            if (ride.arms != null) for (ItemDisplay arm : ride.arms) arm.remove();
            if (ride.rear != null) {
                ride.rear.eject();
                ride.rear.remove();
                ride.rearBoarding.remove();
            }
        }
    }

    void stop() {
        for (UUID owner : java.util.List.copyOf(rides.keySet())) clear(owner);
    }
}
