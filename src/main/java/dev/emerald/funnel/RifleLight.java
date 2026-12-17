package dev.emerald.funnel;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;
import org.joml.Matrix4f;

/** Models are centered on the item origin, with local Z along the shot. */
final class RifleLight {
    private static final Set<ItemDisplay> active = new HashSet<>();
    enum Hue { ROSE, GREEN, CYAN, MINT }

    static void draw(JavaPlugin plugin, Location origin, Vector direction, double length,
                     Hue hue, float width, boolean impact) {
        if (length < .04 || direction.lengthSquared() < 1e-8) return;
        Vector axis = direction.clone().normalize();
        Location center = origin.clone().add(axis.clone().multiply(length / 2));
        String key = "rifle_fx_" + hue.name().toLowerCase(Locale.ROOT) + "_";
        float size = Math.min(1.6f, width * 5);
        layer(plugin, center, key+"beam", false, transform(axis,length,width*3.6f),
                transform(axis,length,width*.04f), 4);
        layer(plugin, origin, key+"flare", true, new Matrix4f().scaling(size),
                new Matrix4f().scaling(.01f), 3);
        layer(plugin, origin, key+"ring", false, transform(axis,1,size*.23f),
                transform(axis,1,size*1.45f), 4);
        if (impact) burst(plugin, origin, axis, length, hue, width);
    }

    static void burst(JavaPlugin plugin, Location origin, Vector axis, double length, Hue hue, float width) {
        Location tip = origin.clone().add(axis.clone().multiply(Math.max(0,length-.06)));
        float size = Math.min(1.6f, width*5);
        String model = "rifle_fx_" + hue.name().toLowerCase(Locale.ROOT) + "_impact";
        layer(plugin, tip, model, true, new Matrix4f().scaling(size*.62f),
                new Matrix4f().scaling(size*2.25f), 5);
    }

    static Matrix4f transform(Vector axis, double length, float width) {
        boolean vertical = Math.abs(axis.getY()) > .99;
        return new Matrix4f().rotationTowards((float)axis.getX(), (float)axis.getY(),
                (float)axis.getZ(), vertical ? 1 : 0, vertical ? 0 : 1, 0)
                .scale(width, width, (float)length);
    }

    private static void layer(JavaPlugin plugin, Location location, String model, boolean billboard,
                              Matrix4f start, Matrix4f end, int ticks) {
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
            d.setTransformationMatrix(start);
        });
        active.add(display);
        var scheduler = plugin.getServer().getScheduler();
        scheduler.runTaskLater(plugin, () -> {
            if (!display.isValid()) return;
            display.setInterpolationDelay(0);
            display.setInterpolationDuration(ticks);
            display.setTransformationMatrix(end);
        }, 1);
        scheduler.runTaskLater(plugin, () -> {
            active.remove(display);
            display.remove();
        }, ticks+1);
    }

    static void clear() {
        active.forEach(ItemDisplay::remove);
        active.clear();
    }
}
