package dev.emerald.funnel;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class ConfigCommentsTest {
    @Test void bundledCommentsCanBeCopiedWithoutChangingValues() throws Exception {
        var template=new YamlConfiguration();
        template.options().parseComments(true);
        try(var stream=getClass().getClassLoader().getResourceAsStream("config.yml")){
            assertNotNull(stream);
            template.load(new InputStreamReader(stream,StandardCharsets.UTF_8));
        }
        var current=new YamlConfiguration();
        current.options().parseComments(true);
        current.loadFromString("beam:\n  damage: 2.75\n");
        current.setDefaults(template);
        FunnelArmorPlugin.mergeConfigEntries(current, template);
        String output=current.saveToString();
        assertTrue(output.contains("ダメージ"));
        assertTrue(output.contains("ハイパーハンマー"));
        var reloaded = new YamlConfiguration();
        reloaded.loadFromString(output);
        assertEquals(2.75, reloaded.getDouble("beam.damage"));
        assertEquals(20, reloaded.getInt("motion-weapons.hammer.cooldown-ticks"));
    }
}
