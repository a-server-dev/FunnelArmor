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
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A real single-seat mount. Only the rendered body hovers. */
final class WaveRider {
    private static final int DESCENT_TICKS = 20;
    private static final double WALK_SPEED = .20;
    private final NamespacedKey marker;
    private final Map<UUID, Ride> rides = new HashMap<>();

    private static final class Ride {
        final ArmorStand seat;
        final ItemDisplay hull;
        final long summoned;
        float yaw;
        boolean ridden;

        Ride(ArmorStand seat, ItemDisplay hull, long summoned, float yaw) {
            this.seat = seat;
            this.hull = hull;
            this.summoned = summoned;
            this.yaw = yaw;
        }
    }

    WaveRider(JavaPlugin plugin) {
        marker = new NamespacedKey(plugin, "wave_rider");
        for (var world : Bukkit.getWorlds()) {
            for (var entity : world.getEntitiesByClasses(ItemDisplay.class, ArmorStand.class)) {
                if (entity.getPersistentDataContainer().has(marker, PersistentDataType.BYTE))
                    entity.remove();
            }
        }
    }

    void toggle(Player player) {
        UUID owner = player.getUniqueId();
        if (rides.containsKey(owner)) {
            clear(owner);
            return;
        }
        if (player.isInsideVehicle() || !player.isOnGround()) return;
        Location origin = player.getLocation();
        Location ahead = origin.clone().add(forward(origin.getYaw()).multiply(2));
        Location ground = surface(ahead, 1.2, 2.3);
        if (ground == null || !clearance(ground)
                || origin.getWorld().rayTraceBlocks(origin.clone().add(0, .8, 0),
                        forward(origin.getYaw()), 2, FluidCollisionMode.ALWAYS, true) != null) return;

        ArmorStand seat = ground.getWorld().spawn(ground, ArmorStand.class, stand -> {
            stand.setVisible(false);
            stand.setSmall(true);
            stand.setGravity(false);
            stand.setInvulnerable(true);
            stand.setPersistent(false);
            stand.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
        });
        try {
            ItemStack item = new ItemStack(Material.PAPER);
            var meta = item.getItemMeta();
            meta.setItemModel(new NamespacedKey("funnel", "waverider_hull"));
            item.setItemMeta(meta);
            ItemDisplay hull = ground.getWorld().spawn(ground.clone().add(0, 4, 0), ItemDisplay.class, display -> {
                display.setItemStack(item);
                display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
                display.setTeleportDuration(1);
                display.setInterpolationDuration(1);
                display.setPersistent(false);
                display.getPersistentDataContainer().set(marker, PersistentDataType.BYTE, (byte) 1);
            });
            rides.put(owner, new Ride(seat, hull, Bukkit.getCurrentTick(), origin.getYaw()));
            ground.getWorld().playSound(ground, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, .55f, .7f);
        } catch (RuntimeException error) {
            seat.remove();
            throw error;
        }
    }

    void board(Player player) {
        Ride ride = rides.get(player.getUniqueId());
        if (ride == null || ride.ridden || player.isInsideVehicle() || !ride.seat.isValid()
                || Bukkit.getCurrentTick() - ride.summoned < DESCENT_TICKS
                || player.getWorld() != ride.seat.getWorld()
                || player.getLocation().distanceSquared(ride.seat.getLocation()) > 12.25
                || !player.hasLineOfSight(ride.seat) || !clearance(ride.seat.getLocation())) return;
        ride.ridden = ride.seat.addPassenger(player);
    }

    @SuppressWarnings("removal")
    void tick(Player player) {
        UUID owner = player.getUniqueId();
        Ride ride = rides.get(owner);
        if (ride == null) return;
        long age = Bukkit.getCurrentTick() - ride.summoned;
        if (!ride.seat.isValid() || !ride.hull.isValid() || player.getWorld() != ride.seat.getWorld()
                || (ride.ridden && !ride.seat.equals(player.getVehicle()))
                || (!ride.ridden && (age > 300 || player.getLocation().distanceSquared(ride.seat.getLocation()) > 64))) {
            clear(owner);
            return;
        }
        Location center = ride.seat.getLocation();
        double bank = 0;
        if (ride.ridden) {
            var input = player.getCurrentInput();
            if (input.isSneak()) {
                clear(owner);
                return;
            }
            float heading = player.getLocation().getYaw();
            Vector ahead = forward(heading);
            double thrust = (input.isForward() ? 1 : 0) - (input.isBackward() ? 1 : 0);
            double strafe = (input.isRight() ? 1 : 0) - (input.isLeft() ? 1 : 0);
            Vector velocity = ahead.clone().multiply(thrust)
                    .add(new Vector(ahead.getZ(), 0, -ahead.getX()).multiply(strafe));
            if (velocity.lengthSquared() > 0) {
                Location aim = center.clone().add(velocity.normalize().multiply(WALK_SPEED));
                Location next = surface(aim, .61, 1.17);
                if (next != null && clearance(next)
                        && ride.seat.teleport(next, TeleportFlag.EntityState.RETAIN_PASSENGERS)) {
                    center = next;
                    if (age % 4 == 0) center.getWorld().spawnParticle(Particle.CLOUD,
                            center.clone().subtract(ahead.multiply(.95)).add(0, .28, 0), 2, .16, .06, .16, .01);
                }
            }
            bank = Math.clamp(Math.IEEEremainder(heading - ride.yaw, 360), -15, 15) * -.012;
            ride.yaw = heading;
        }
        double descent = 1 - Math.clamp(age / (double) DESCENT_TICKS, 0, 1);
        Location visible = center.clone().add(0, .24 + descent * descent * 3.8 + Math.sin(age * .22) * .045, 0);
        visible.setYaw(ride.yaw);
        visible.setPitch(0);
        ride.hull.teleport(visible);
        ride.hull.setTransformation(new Transformation(new Vector3f(),
                new Quaternionf().rotateZ((float) bank), new Vector3f(1.25f), new Quaternionf()));
    }

    private static Vector forward(float yaw) {
        double radians = Math.toRadians(yaw);
        return new Vector(-Math.sin(radians), 0, Math.cos(radians));
    }

    private static Location surface(Location aim, double above, double reach) {
        var world = aim.getWorld();
        if (!world.isChunkLoaded(aim.getBlockX() >> 4, aim.getBlockZ() >> 4)) return null;
        var hit = world.rayTraceBlocks(aim.clone().add(0, above, 0), new Vector(0, -1, 0),
                reach, FluidCollisionMode.ALWAYS, true);
        if (hit == null || hit.getHitBlock() == null || hit.getHitBlock().isLiquid()) return null;
        return aim.clone().set(aim.getX(), hit.getHitPosition().getY() + .012, aim.getZ());
    }

    private static boolean clearance(Location base) {
        for (double x : new double[]{-.27, .27}) for (double z : new double[]{-.27, .27}) {
            for (double y : new double[]{.07, .8, 1.65, 2.22}) {
                Location corner = base.clone().add(x, y, z);
                if (!base.getWorld().isChunkLoaded(corner.getBlockX() >> 4, corner.getBlockZ() >> 4)
                        || !corner.getBlock().isPassable() || corner.getBlock().isLiquid()) return false;
            }
        }
        return true;
    }

    void clear(UUID owner) {
        Ride ride = rides.remove(owner);
        if (ride == null) return;
        ride.seat.eject();
        ride.seat.remove();
        ride.hull.remove();
    }

    void stop() {
        for (UUID owner : java.util.List.copyOf(rides.keySet())) clear(owner);
    }
}
