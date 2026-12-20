package dev.emerald.funnel;

import java.util.function.Predicate;
import org.bukkit.*;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A single activation. Each panel pivots at its inner corner. */
final class Moonlight {
    private final ItemDisplay[] panels = new ItemDisplay[4];
    private final long start;
    private final int duration, pulse, particles;
    private final double radius, damage, hover;
    private final float scale;
    private final boolean includeMobs;

    Moonlight(FileConfiguration cfg, long now) {
        start = now;
        duration = Math.clamp(cfg.getInt("moonlight.duration-ticks",200),20,12000);
        pulse = Math.clamp(cfg.getInt("moonlight.pulse-ticks",20),10,1200);
        particles = Math.clamp(cfg.getInt("moonlight.particles-per-tick",8),0,48);
        radius = Math.clamp(cfg.getDouble("moonlight.radius",6),0,20);
        includeMobs = cfg.getBoolean("moonlight.include-mobs", false);
        damage = DamageSettings.read(cfg,"moonlight.damage",2);
        hover = Math.clamp(cfg.getDouble("moonlight.hover-height",1.2),0,3);
        scale = (float)Math.clamp(cfg.getDouble("moonlight.span",18),2,32)/2;
    }

    private ItemDisplay spawn(Location at, int i) {
        ItemStack item = new ItemStack(Material.PAPER);
        String id = "moonlight_"+(i/2)+(i%2==0 ? "_l" : "_r");
        item.editMeta(meta -> meta.setItemModel(new NamespacedKey("funnel",id)));
        return at.getWorld().spawn(at,ItemDisplay.class,d -> {
            d.setPersistent(false);
            d.setGravity(false);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setItemStack(item);
            d.setBrightness(new Display.Brightness(15,15));
            d.setTeleportDuration(1);
            d.setInterpolationDuration(2);
        });
    }

    boolean tick(Player player, long now, Predicate<Entity> target) {
        long age = now-start;
        if (age>=duration) return false;
        Location feet = player.getLocation();
        Location root = feet.clone();
        root.setPitch(0);
        root.subtract(root.getDirection().multiply(.34)).add(0,player.getEyeHeight()-.26,0);
        float open = Math.min(1f,Math.min(age+1,duration-age)/10f);
        for (int i=0;i<4;i++) {
            ItemDisplay d = panels[i];
            if (d==null || !d.isValid()) panels[i]=d=spawn(root,i);
            else d.teleport(root);
            int sign = i%2==0 ? -1 : 1;
            float sweep = (float)(.32+.24*Math.sin(age*.16-i/2)+.88*(1-open));
            Quaternionf flap = new Quaternionf().rotateY(sign*sweep);
            if (age%2==0 || age<10 || duration-age<=10) {
                d.setTransformation(new Transformation(new Vector3f(),flap,new Vector3f(scale*open),new Quaternionf()));
                d.setInterpolationDelay(0);
            }
            // World-space motes linger as the pilot moves away.
            for(int j=i;j<particles;j+=4) {
                double f = .18+.82*((age*17+j*29)%101)/100;
                double y = i<2 ? .66*Math.sqrt(f) : -.30*Math.pow(Math.sin(f*2.35),.8);
                Vector3f offset = flap.transform(new Vector3f((float)(sign*f*(i<2?1:.75)),(float)y,0))
                        .mul(scale*open).rotateY((float)-Math.toRadians(root.getYaw()));
                Location point = root.clone().add(offset.x,offset.y,offset.z);
                int rgb = java.awt.Color.HSBtoRGB((age+j*11)%120/120f,.68f,1)&0xffffff;
                feet.getWorld().spawnParticle(Particle.DUST_COLOR_TRANSITION,point,1,.08,.14,.08,0,
                        new Particle.DustTransition(Color.fromRGB(rgb),Color.WHITE,.85f));
            }
        }
        if (hover>0 && !player.isFlying() && !player.isInsideVehicle() && !player.isSneaking()
                && !player.isGliding() && !player.isInWater()) {
            var floor = feet.getWorld().rayTraceBlocks(feet.clone().add(0,.1,0),new Vector(0,-1,0),hover+.6);
            Vector velocity = player.getVelocity();
            if (floor!=null && Math.abs(velocity.getY())<.4) {
                double gap = feet.getY()-floor.getHitPosition().getY();
                player.setVelocity(velocity.setY(Math.clamp((hover-gap)*.28,-.12,.16)));
            }
        }
        if (age%pulse==0 && damage>0 && radius>0) {
            var world = feet.getWorld();
            var area = new org.bukkit.util.BoundingBox(feet.getX()-radius,world.getMinHeight(),feet.getZ()-radius,
                    feet.getX()+radius,feet.getY()+radius,feet.getZ()+radius);
            for (Entity entity:world.getNearbyEntities(area,target)) {
                if (!(entity instanceof LivingEntity living)) continue;
                if (!(living instanceof Player) && !(includeMobs && living instanceof Mob)) continue;
                Location point = living.getLocation();
                double dx = point.getX()-feet.getX(), dz = point.getZ()-feet.getZ();
                if (dx*dx+dz*dz > radius*radius) continue;
                double drop = feet.getY()-living.getEyeLocation().getY();
                boolean reaches = drop>0
                        ? world.rayTraceBlocks(new Location(world,point.getX(),feet.getY(),point.getZ()),new Vector(0,-1,0),
                                drop,FluidCollisionMode.NEVER,false)==null
                        : feet.distanceSquared(point)<=radius*radius && player.hasLineOfSight(entity);
                if (reaches) living.damage(damage,player);
            }
        }
        return true;
    }

    void close() {
        for (ItemDisplay d:panels) if (d!=null) d.remove();
    }
}
