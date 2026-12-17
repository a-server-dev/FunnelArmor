package dev.emerald.funnel;

import java.util.HashSet;
import java.util.Set;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

/** Short-lived visual only. Callers supply the already clipped hitscan segment. */
final class RifleLight {
    private static final Set<BlockDisplay> active = new HashSet<>();

    enum Hue {
        ROSE(Material.PINK_STAINED_GLASS, 0xff369d),
        GREEN(Material.LIME_STAINED_GLASS, 0x49ff80),
        CYAN(Material.LIGHT_BLUE_STAINED_GLASS, 0x43ceff),
        MINT(Material.CYAN_STAINED_GLASS, 0x34ffbf);

        final Material glass;
        final Color color;
        Hue(Material glass, int rgb) {
            this.glass = glass;
            color = Color.fromRGB(rgb);
        }
    }

    static void draw(JavaPlugin plugin, Location origin, Vector direction, double length, Hue hue, float width) {
        if (length < .04 || direction.lengthSquared() < 1e-8) return;
        Vector axis = direction.clone().normalize();
        Location center = origin.clone().add(axis.clone().multiply(length / 2));
        center.setYaw(0);
        center.setPitch(0);
        layer(plugin, center, axis, length, width, hue.glass, 3);
        layer(plugin, center, axis, length, width * .42f, Material.WHITE_CONCRETE, 2);

        var trail = new Particle.DustTransition(Color.WHITE, hue.color, .78f);
        double spread = width * .36;
        for (double x = .2; x < length; x += .66) {
            Location point = origin.clone().add(axis.clone().multiply(x));
            origin.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION, point,
                    2, spread, spread, spread, 0, trail);
        }
    }

    static Matrix4f transform(Vector axis, double length, float width) {
        // Use another up vector for near-vertical shots.
        boolean vertical = Math.abs(axis.getY()) > .99;
        return new Matrix4f().rotationTowards((float)axis.getX(), (float)axis.getY(),
                (float)axis.getZ(), vertical ? 1 : 0, vertical ? 0 : 1, 0)
                .scale(width, width, (float)length).translate(-.5f, -.5f, -.5f);
    }

    private static void layer(JavaPlugin plugin, Location center, Vector axis, double length,
                              float width, Material material, int ticks) {
        BlockDisplay display = center.getWorld().spawn(center, BlockDisplay.class, d -> {
            d.setPersistent(false);
            d.setGravity(false);
            d.setBlock(material.createBlockData());
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTransformationMatrix(transform(axis, length, width));
        });
        active.add(display);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            active.remove(display);
            display.remove();
        }, ticks);
    }

    static void clear() {
        active.forEach(BlockDisplay::remove);
        active.clear();
    }
}
