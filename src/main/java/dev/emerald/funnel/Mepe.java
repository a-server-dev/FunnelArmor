package dev.emerald.funnel;

import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.util.ArrayDeque;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;

final class Mepe {
    private record Echo(Mannequin body, long until) {}
    private final ArrayDeque<Echo> echoes = new ArrayDeque<>();
    private final Player owner;
    private final AttributeModifier boost;
    private final int interval, lifetime;
    private Location last;
    final long end;
    final double reload;

    Mepe(Player player, FileConfiguration cfg, long now) {
        owner = player;
        last = player.getLocation();
        end = now + Math.clamp(cfg.getInt("vsbr.mepe.duration-ticks",200),1,2400);
        interval = Math.clamp(cfg.getInt("vsbr.mepe.interval-ticks",4),2,60);
        lifetime = Math.clamp(cfg.getInt("vsbr.mepe.echo-ticks",14),1,100);
        reload = Math.clamp(cfg.getDouble("vsbr.mepe.reload-factor",.5),.1,1);
        boost = new AttributeModifier(new NamespacedKey("funnel","mepe"),
                Math.clamp(cfg.getDouble("vsbr.mepe.speed-bonus",.65),0,3),
                AttributeModifier.Operation.ADD_SCALAR);
        player.getAttribute(Attribute.MOVEMENT_SPEED).addTransientModifier(boost);
        player.getWorld().playSound(last,Sound.BLOCK_BEACON_ACTIVATE,1,1.8f);
    }

    void tick(long now) {
        while (!echoes.isEmpty() && echoes.peek().until()<=now) echoes.remove().body().remove();
        if (now%2==0) owner.getWorld().spawnParticle(Particle.CLOUD,owner.getLocation().add(0,1,0),2,.25,.4,.25,.015);
        if (now%interval!=0) return;
        Location here = owner.getLocation();
        double delta = here.distanceSquared(last);
        Location at = last;
        last = here;
        if (delta<.36 || delta>100 || !at.isChunkLoaded()) return;
        if (echoes.size()>=5) echoes.remove().body().remove();
        Mannequin copy = at.getWorld().spawn(at,Mannequin.class,m -> {
            m.setProfile(ResolvableProfile.resolvableProfile(owner.getPlayerProfile()));
            m.setDescription(null);
            m.setImmovable(true);
            m.setGravity(false);
            m.setPersistent(false);
            m.setSilent(true);
            m.setCollidable(false);
            m.setHealth(1);
        });
        echoes.add(new Echo(copy,now+lifetime));
    }

    void close() {
        owner.getAttribute(Attribute.MOVEMENT_SPEED).removeModifier(boost);
        echoes.forEach(e -> e.body().remove());
        echoes.clear();
    }
}
