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
        current.options().copyDefaults(true);
        current.options().setHeader(template.options().getHeader());
        for(String key:template.getKeys(true)){
            if(!template.getComments(key).isEmpty())current.setComments(key,template.getComments(key));
            if(!template.getInlineComments(key).isEmpty())current.setInlineComments(key,template.getInlineComments(key));
        }
        String output=current.saveToString();
        assertTrue(output.contains("ダメージ"));
        assertTrue(output.contains("ハイパーハンマー"));
        assertEquals(2.75,current.getDouble("beam.damage"));
        assertEquals(20,current.getInt("motion-weapons.hammer.cooldown-ticks"));
    }
}
