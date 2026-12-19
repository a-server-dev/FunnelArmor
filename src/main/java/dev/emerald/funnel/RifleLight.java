package dev.emerald.funnel;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Visual timing is independent of the already resolved hitscan. */
final class RifleLight {
    private static final Set<ItemDisplay> active = new HashSet<>();
    private static final int START = 2; // Allow the client to receive the initial pose.
    private static final int FLIGHT = 1;
    private static final int ARRIVAL = START + FLIGHT;
    private static final int FADE = 2;

    enum Hue {
        ROSE(0xff398c), GREEN(0x35ff75), CYAN(0x36cdff), MINT(0x24ffbf), GOLD(0xffba24), BLUE(0x154aff), MAGNUM(0xff2514);
        final int rgb;
        Hue(int rgb) { this.rgb = rgb; }
        String model(String part) {
            return "rifle_fx_" + name().toLowerCase(Locale.ROOT) + "_" + part;
        }
    }

    // The entity stays at the muzzle. Moving the center by half the length
    // keeps the near end fixed even during client-side interpolation.
    static Transformation segment(Vector axis, double length, float width) {
        Vector3f dir = new Vector3f((float)axis.getX(), (float)axis.getY(), (float)axis.getZ());
        Quaternionf rotation = new Quaternionf().rotationTo(new Vector3f(0,0,1), dir);
        return new Transformation(dir.mul((float)length / 2), rotation,
                new Vector3f(width, width, length == 0 ? 1f : (float)length), new Quaternionf());
    }

    private static Transformation flare(float size) {
        // Billboard rotation also rotates local translations. Moving flares
        // use a world-space teleport instead.
        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size), new Quaternionf());
    }

    static void draw(JavaPlugin plugin, Location origin, Vector direction, double length,
                     Hue hue, float width, boolean impact) {
        draw(plugin, origin, direction, length, hue, width, impact, 0);
    }

    // A salvo shares one target flash. Each emitter only needs a tapered beam.
    static void draw(JavaPlugin plugin, Location origin, Vector direction, double length,
                     Hue hue, float width, boolean impact, double spacing) {
        if (length < .04 || direction.lengthSquared() < 1e-8) return;
        Vector axis = direction.clone().normalize();
        float size = Math.min(1.6f, width * 5);
        double initial = Math.min(length, 1.35);
        boolean satellite = hue == Hue.BLUE;
        int hold = satellite ? 10 : 1;
        float diameter = width * 4;
        ItemDisplay beam = spawn(origin, hue.model("beam"), false, segment(axis, initial, diameter));
        animate(plugin, beam, START, FLIGHT, segment(axis, length, diameter));
        animate(plugin, beam, ARRIVAL+hold, FADE, segment(axis, length, width*.42f));
        expire(plugin, beam, ARRIVAL+hold+FADE+1);

        if (spacing > 0) {
            origin.getWorld().spawnParticle(Particle.END_ROD, origin, 2, .03, .03, .03, .01);
            var trail = new Particle.DustTransition(Color.WHITE, Color.fromRGB(hue.rgb), .58f);
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!beam.isValid()) return;
                for (double t = 0; t < length; t += Math.max(spacing, length / 32))
                    origin.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION,
                            origin.clone().add(axis.clone().multiply(t)), 1, 0, 0, 0, 0, trail);
            }, ARRIVAL);
            if (impact) burst(plugin, origin, axis, length, hue, width);
            return;
        }

        // A camera-facing pulse remains visible looking straight down the beam.
        Location front = origin.clone().add(axis.clone().multiply(initial));
        Location tip = origin.clone().add(axis.clone().multiply(length));
        ItemDisplay head = spawn(front, hue.model("flare"), true, flare(size*.68f));
        head.setTeleportDuration(FLIGHT);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (head.isValid() && tip.isChunkLoaded()) head.teleport(tip);
        }, START);
        expire(plugin, head, ARRIVAL+1);

        ItemDisplay ring = spawn(origin, hue.model("ring"), false, segment(axis, 0, size*.12f));
        animate(plugin, ring, START, FLIGHT, segment(axis, 0, size*.435f));
        expire(plugin, ring, ARRIVAL);
        ItemDisplay flash = spawn(origin, hue.model("flare"), true, flare(size*.46f));
        animate(plugin, flash, START, FLIGHT, flare(.01f));
        expire(plugin, flash, ARRIVAL);

        var dust = new Particle.DustTransition(satellite ? Color.fromRGB(80,160,255) : Color.WHITE, Color.fromRGB(hue.rgb), .85f);
        for (int phase = 0; phase <= FLIGHT; phase++) {
            double from = phase == 0 ? 0 : initial + (length-initial)*(phase-1)/FLIGHT;
            double to = initial + (length-initial)*phase/FLIGHT;
            if (from >= to) continue;
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (!beam.isValid()) return;
                double step = Math.max(.36, length/64);
                for (double x=from; x<to; x+=step) {
                    Location point = origin.clone().add(axis.clone().multiply(x));
                    point.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION,point,1,0,0,0,0,dust);
                }
            }, phase+START);
        }
        if (impact) burst(plugin, origin, axis, length, hue, width);
    }

    static void streak(JavaPlugin plugin, Location start, Vector delta, Hue hue, float width) {
        double length = delta.length();
        if (length < .001) return;
        expire(plugin,spawn(start,hue.model("beam"),false,segment(delta.normalize(),length,width*4)),3);
    }

    static void burst(JavaPlugin plugin, Location origin, Vector axis, double length, Hue hue, float width) {
        Location tip = origin.clone().add(axis.clone().multiply(Math.max(0,length-.06)));
        float size = Math.min(1.6f, width*5);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!tip.isWorldLoaded() || !tip.isChunkLoaded()) return;
            ItemDisplay hit = spawn(tip, hue.model("impact"), true, flare(size*.75f));
            animate(plugin, hit, 2, 3, flare(size*2.25f));
            expire(plugin, hit, 6);
        }, ARRIVAL);
    }

    private static ItemDisplay spawn(Location location, String model, boolean billboard, Transformation start) {
        Location at = location.clone();
        at.setYaw(0);
        at.setPitch(0);
        ItemStack sprite = new ItemStack(Material.PAPER);
        sprite.editMeta(meta -> meta.setItemModel(new NamespacedKey("funnel", model)));
        ItemDisplay display = at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setGravity(false);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setItemStack(sprite);
            if (billboard) d.setBillboard(Display.Billboard.CENTER);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformation(start);
        });
        active.add(display);
        return display;
    }

    private static void animate(JavaPlugin plugin, ItemDisplay display, int delay, int ticks, Transformation end) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!display.isValid()) return;
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(ticks);
            display.setTransformation(end);
        }, delay);
    }

    private static void expire(JavaPlugin plugin, ItemDisplay display, int ticks) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            active.remove(display);
            display.remove();
        }, ticks);
    }

    static void clear() {
        active.forEach(ItemDisplay::remove);
        active.clear();
    }
}
