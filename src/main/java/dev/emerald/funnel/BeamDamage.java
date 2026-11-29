package dev.emerald.funnel;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** Distinguishes plugin energy beams from the vanilla melee damage API they use. */
final class BeamDamage {
    private record Contact(Player shooter, LivingEntity target) {}
    private static final ThreadLocal<Contact> ACTIVE = new ThreadLocal<>();

    private BeamDamage() {}

    static void hit(LivingEntity target, double amount, Player shooter) {
        apply(target, shooter, () -> target.damage(amount, shooter));
    }

    static void apply(LivingEntity target, Player shooter, Runnable damage) {
        Contact previous = ACTIVE.get();
        ACTIVE.set(new Contact(shooter, target));
        try {
            damage.run();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    static boolean matches(EntityDamageByEntityEvent event) {
        Contact contact = ACTIVE.get();
        return contact != null && contact.shooter().equals(event.getDamager())
                && contact.target().equals(event.getEntity());
    }
}
