package dev.emerald.funnel;

import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.SoundCategory;

/** One positional cue per trigger or salvo, regardless of the number of barrels. */
enum ShotSound {
    RIFLE(.84f), BIT(.45f), GN(.82f), SNIPER(1.16f), BURST(1.22f),
    MAGNUM(1.65f), CANNON(1.55f), SATELLITE(2f), GATLING(.53f), MISSILE(.76f), BAZOOKA(1.65f), CHARGE(.58f);

    private final String key = "funnel:weapons." + name().toLowerCase(Locale.ROOT);
    private final float volume;

    ShotSound(float volume) { this.volume = volume; }

    void play(Location at, float pitch) {
        at.getWorld().playSound(at, key, SoundCategory.PLAYERS, volume, pitch);
    }
}
