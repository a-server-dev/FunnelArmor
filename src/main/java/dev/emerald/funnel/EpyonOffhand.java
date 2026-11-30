package dev.emerald.funnel;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

final class EpyonOffhand extends EquipmentOffhand {
    EpyonOffhand(JavaPlugin plugin) {
        super(plugin, "epyon_offhand_backup", "epyon_temporary_shield", shield());
    }

    private static ItemStack shield() {
        ItemStack shield=new ItemStack(Material.SHIELD);
        var meta=shield.getItemMeta();
        meta.setItemModel(new NamespacedKey("funnel","epyon_shield"));
        meta.displayName(Component.text("§cエピオンシールド"));
        meta.setUnbreakable(true);
        meta.lore(shieldLore());
        shield.setItemMeta(meta);
        return shield;
    }

    static List<Component> shieldLore() {
        return List.of(Component.text("§b右クリック長押し: ガード"),
            Component.text("§dしゃがみ＋右クリック: ヒートロッド攻撃"),
            Component.text("§e持ち替えキー: 盾を収納"),
            Component.text("§7耐久と冷却はバリア共通設定に準拠"));
    }
}
