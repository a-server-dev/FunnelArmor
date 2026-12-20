package dev.emerald.funnel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure resource-pack validation: runs without starting Paper or mocking a server.
 */
class ResourcePackTest {
    @Test void magnumAndSatelliteDefaults() throws Exception {
        var cfg = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(new java.io.File("src/main/resources/config.yml"));
        assertEquals(1.25, cfg.getDouble("heavy-weapons.satellite.beam-width"));
        assertEquals(40, cfg.getInt("beam-magnum.cooldown-ticks"));
        assertEquals(10, cfg.getDouble("beam-magnum.damage"));
        assertEquals(GundamFieldEquipment.Kind.MAGNUM, GundamFieldEquipment.Kind.find("magnum"));
    }
    @Test void everyShotHasAnOggInThePack() throws Exception {
        var sounds = new HashSet<String>();
        JsonObject events = null;
        try (var zip = new ZipInputStream(getClass().getResourceAsStream("/funnel-pack.zip"))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String path = entry.getName();
                if (path.equals("assets/funnel/sounds.json")) events = parse(zip.readAllBytes());
                if (path.startsWith("assets/funnel/sounds/weapons/") && path.endsWith(".ogg")) {
                    assertEquals("OggS", new String(zip.readNBytes(4), StandardCharsets.US_ASCII));
                    assertTrue(sounds.add(path));
                }
            }
        }
        assertNotNull(events);
        for (ShotSound cue : ShotSound.values()) {
            String name = cue.name().toLowerCase(java.util.Locale.ROOT);
            var definition = events.getAsJsonObject("weapons." + name);
            assertNotNull(definition, name);
            assertEquals("funnel:weapons/" + name, definition.getAsJsonArray("sounds").get(0).getAsString());
            assertTrue(sounds.remove("assets/funnel/sounds/weapons/" + name + ".ogg"), name);
        }
        assertTrue(sounds.isEmpty());
    }


    @Test
    void reportedAtlasAndParticleWarningsArePrevented() throws Exception {
        var wanted = new HashSet<>(java.util.List.of(
            "basejabber_controller",
            "basejabber_hull",
            "heavyarms_missile_pod",
            "heavyarms_missile_hatch",
            "dendrobium_controller",
            "dendrobium_hull",
            "neozeong_controller", "neozeong_hull", "neozeong_torso", "neozeong_arm_l", "neozeong_arm_r",
            "fin_barrier_face",
            "waverider_hull",
            "waverider_controller",
            "magnum_controller",
            "vsbr_controller", "vsbr_cannon",
            "sniper_controller",
            "godfinger_controller",
            "akatsuki_controller",
            "crossbone_controller"));
        var sprites = new HashSet<String>();
        var texturePaths = new HashSet<String>();
        var particlePaths = new HashSet<String>();
        int atlasCount = 0;
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String path = entry.getName();
                    if (path.equals("assets/minecraft/atlases/blocks.json")
                            || path.equals("assets/minecraft/atlases/items.json")) {
                        atlasCount++;
                        for (var raw : parse(zip.readAllBytes()).getAsJsonArray("sources")) {
                            var source = raw.getAsJsonObject();
                            if (!"single".equals(source.get("type").getAsString())) continue;
                            String id = source.has("sprite") ? source.get("sprite").getAsString()
                                    : source.get("resource").getAsString();
                            assertTrue(sprites.add(id), "Duplicate atlas sprite: " + id);
                        }
                    } else if (path.startsWith("assets/funnel/textures/") && path.endsWith(".png")) {
                        texturePaths.add(path);
                    } else if (path.startsWith("assets/funnel/models/item/") && path.endsWith(".json")) {
                        String name = path.substring("assets/funnel/models/item/".length(), path.length()-5);
                        if (!wanted.remove(name)) continue;
                        var textures = parse(zip.readAllBytes()).getAsJsonObject("textures");
                        assertTrue(textures.has("particle"), "Missing particle: " + name);
                        String ref = textures.get("particle").getAsString();
                        assertEquals("#0", ref, name);
                        String texture = textures.get("0").getAsString();
                        assertTrue(texture.startsWith("funnel:"), name);
                        particlePaths.add("assets/funnel/textures/" + texture.substring(7) + ".png");
                    }
                }
            }
        }
        assertEquals(2, atlasCount);
        for (String id : java.util.List.of("funnel:item/funnel",
                "funnel:item/funnel_drone_1", "funnel:item/funnel_drone_3", "funnel:item/funnel_drone_4"))
            assertTrue(sprites.contains(id), "Missing atlas sprite: " + id);
        assertFalse(sprites.contains("funnel:block/funnel"), "Block sprite is automatically registered by the vanilla blocks atlas");
        assertTrue(texturePaths.contains("assets/funnel/textures/block/funnel.png"), "Block texture must remain bundled");
        assertTrue(wanted.isEmpty(), "Missing models: " + wanted);
        assertTrue(texturePaths.containsAll(particlePaths), "Missing particle PNG");
    }

    private JsonObject parse(byte[] bytes) {
        return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void bundledPackIsReadableAndHasAllModelsAndTexture() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream, "The JAR must contain funnel-pack.zip");
            Set<String> entries = new HashSet<>();
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    assertTrue(entries.add(entry.getName()), "Duplicate ZIP path: " + entry.getName());
                    zip.readAllBytes(); // reads the entry, checks CRC where supported
                    zip.closeEntry();
                }
            }
            assertTrue(entries.contains("pack.mcmeta"));
            assertTrue(entries.contains("assets/minecraft/atlases/blocks.json"), "Explicit funnel atlas registration must be bundled");
            assertTrue(entries.contains("assets/funnel/textures/block/funnel.png"));
            assertTrue(entries.contains("assets/minecraft/atlases/items.json"));
            assertTrue(entries.contains("assets/funnel/textures/item/funnel.png"));
            assertTrue(entries.contains("assets/funnel/models/item/funnel_drone_1_folded.json"));
            assertTrue(entries.contains("assets/funnel/items/funnel_drone_1_folded.json"));
            assertTrue(entries.contains("assets/funnel/textures/item/funnel_drone_1.png"));
            assertTrue(entries.contains("assets/funnel/textures/item/funnel_drone_3.png"),
                    "Qubeley bit requires the dedicated 64x64 purple texture");
            for (String name : java.util.List.of("funnel_icon_fin", "funnel_icon_shield",
                    "funnel_icon_qubeley", "funnel_icon_gund")) {
                assertTrue(entries.contains("assets/funnel/items/" + name + ".json"));
                assertTrue(entries.contains("assets/funnel/models/item/" + name + ".json"));
                assertTrue(entries.contains("assets/funnel/textures/item/" + name + ".png"));
            }
            assertTrue(entries.contains("assets/funnel/textures/item/funnel_drone_4.png"),
                    "Unicorn-style shield needs its own 256px paint texture");
            for (int i = 1; i <= 4; i++) {
                assertTrue(entries.contains("assets/funnel/items/funnel_drone_" + i + ".json"));
                assertTrue(entries.contains("assets/funnel/models/item/funnel_drone_" + i + ".json"));
            }
            assertTrue(entries.contains("assets/funnel/items/funnel_controller.json"));
            assertTrue(entries.contains("assets/funnel/models/item/funnel_controller.json"));
            for (String name : java.util.List.of("aerial_controller", "aerial_bit", "aerial_escutcheon", "aerial_gunbit_rifle")) {
                assertTrue(entries.contains("assets/funnel/items/" + name + ".json"));
                assertTrue(entries.contains("assets/funnel/models/item/" + name + ".json"));
            }
            for (int i=1;i<=11;i++) {
                String name = String.format(java.util.Locale.ROOT, "aerial_bit_%02d", i);
                assertTrue(entries.contains("assets/funnel/items/" + name + ".json"));
                assertTrue(entries.contains("assets/funnel/models/item/" + name + ".json"));
            }
            assertTrue(entries.contains("assets/funnel/models/item/aerial_escutcheon_blocking.json"));
            for (int i=1;i<=11;i++) {
                String part = String.format(java.util.Locale.ROOT, "aerial_v2_bit_%02d",i);
                assertTrue(entries.contains("assets/funnel/items/" + part + ".json"));
                assertTrue(entries.contains("assets/funnel/models/item/" + part + ".json"));
            }
            assertTrue(entries.contains("assets/funnel/items/aerial_v2_escutcheon.json"));
            assertTrue(entries.contains("assets/funnel/models/item/aerial_v2_escutcheon.json"));
            assertTrue(entries.contains("assets/funnel/models/item/aerial_v2_escutcheon_blocking.json"));
            assertFalse(entries.contains("assets/funnel/items/aerial_bettermodel_hidden.json"),
                    "Deprecated BetterModel overlay must not be in the vanilla resource pack");
            assertFalse(entries.contains("assets/funnel/models/item/aerial_bettermodel_hidden.json"),
                    "Deprecated BetterModel overlay must not be in the vanilla resource pack");
            assertTrue(entries.contains("assets/funnel/textures/item/aerial_escutcheon.png"));
            assertTrue(entries.contains("assets/funnel/textures/item/aerial_gunbit_rifle.png"));
            for (String id : java.util.List.of("gp02_atomic_bazooka",
                    "gp02_atomic_shield", "barbatos_ultra_mace",
                    "gx_twin_satellite_controller", "gx_satellite_reflector",
                    "gx_satellite_barrel")) {
                assertTrue(entries.contains("assets/funnel/items/" + id + ".json"), id);
                assertTrue(entries.contains("assets/funnel/models/item/" + id + ".json"), id);
            }
            assertTrue(entries.contains("assets/funnel/items/barbatos_ultra_mace_pile.json"));
            assertTrue(entries.contains("assets/funnel/models/item/barbatos_ultra_mace_pile.json"));
            assertTrue(entries.contains("assets/funnel/textures/item/heavy_weapon_palette.png"));
            assertTrue(entries.contains("assets/funnel/textures/item/freedom_wing_palette.png"));
            assertTrue(entries.contains("assets/funnel/textures/item/gn_sword_v.png"));
            for (int i = 0; i <= 4; i++) {
                String id = "beam_saber_" + i;
                assertTrue(entries.contains("assets/funnel/items/" + id + ".json"));
                assertTrue(entries.contains("assets/funnel/models/item/" + id + ".json"));
            }
            for (String id : java.util.List.of("heat_hawk_off", "heat_hawk_on")) {
                assertTrue(entries.contains("assets/funnel/items/" + id + ".json"));
                assertTrue(entries.contains("assets/funnel/models/item/" + id + ".json"));
                assertTrue(entries.contains("assets/funnel/textures/item/" + id + ".png"));
            }
            assertTrue(entries.contains("assets/funnel/textures/item/beam_saber.png"));
            for (String id : java.util.List.of("gn_sword_v_sword","gn_sword_v_rifle",
                    "gn_sword_v_buster_sword","gn_sword_v_buster_rifle","gn_sword_bit")) {
                assertTrue(entries.contains("assets/funnel/items/" + id + ".json"));
                assertTrue(entries.contains("assets/funnel/models/item/" + id + ".json"));
                assertTrue(entries.contains("assets/funnel/textures/item/" + id + ".png"),
                        id + " must have a separate texture");
            }
        }
    }

    @Test
    void gnSwordDedicatedTexturesAreRealReadablePngImages() throws Exception {
        java.util.Set<String> names = java.util.Set.of(
                "gn_sword_v_sword", "gn_sword_v_rifle",
                "gn_sword_v_buster_sword", "gn_sword_v_buster_rifle", "gn_sword_bit");
        java.util.Set<String> found = new java.util.HashSet<>();
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String prefix = "assets/funnel/textures/item/";
                    if (entry.getName().startsWith(prefix) && entry.getName().endsWith(".png")) {
                        String name = entry.getName().substring(prefix.length(),
                                entry.getName().length() - 4);
                        if (names.contains(name)) {
                            java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(
                                    new java.io.ByteArrayInputStream(zip.readAllBytes()));
                            assertNotNull(image, name + " failed PNG decoding");
                            assertEquals(64, image.getWidth(), name + " width");
                            assertEquals(64, image.getHeight(), name + " height");
                            found.add(name);
                        }
                    }
                    zip.closeEntry();
                }
            }
        }
        assertEquals(names, found, "GN Sword V must package five independent image atlases");
    }

    @Test
    void allModelsUseStringTextureReferences() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            int checked = 0;
            int aerialAliases = 0;
            int rifleEffects = 0;
            int aerialExports = 0;
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    if (entry.getName().startsWith("assets/funnel/models/item/")
                            && entry.getName().endsWith(".json")) {
                        JsonObject model = parse(zip.readAllBytes());
                        // Aerial previews temporarily inherit existing verified models.
                        // Final approved free-mesh BBModels are separately tracked under models/.
                        if (entry.getName().matches("assets/funnel/models/item/funnel_icon_(fin|shield|qubeley|gund)\\.json")) {
                            assertEquals("minecraft:item/generated", model.get("parent").getAsString());
                            assertEquals("funnel:item/" + entry.getName().substring(
                                    entry.getName().lastIndexOf('/')+1, entry.getName().length()-5),
                                    model.getAsJsonObject("textures").get("layer0").getAsString());
                            var gui = model.getAsJsonObject("display").getAsJsonObject("gui");
                            assertEquals(1, gui.getAsJsonArray("scale").get(0).getAsDouble());
                            zip.closeEntry();
                            continue;
                        }
                        if (entry.getName().matches("assets/funnel/models/item/aerial_[a-z0-9_]+\\.json")) {
                            if (model.has("elements")) {
                                assertTrue(model.getAsJsonArray("elements").size() > 0, entry.getName());
                                assertTrue(model.getAsJsonObject("textures").get("0").getAsString()
                                                .startsWith("funnel:item/aerial_"),
                                        "Aerial source-based preview needs its own texture");
                                for (var element : model.getAsJsonArray("elements")) {
                                    for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet())
                                        assertEquals("#0", face.getValue().getAsJsonObject().get("texture").getAsString());
                                }
                                aerialExports++;
                            } else {
                                assertTrue(model.has("parent"), entry.getName() + " must declare a parent");
                                aerialAliases++;
                            }
                            zip.closeEntry();
                            continue;
                        }
                        if (entry.getName().matches("assets/funnel/models/item/twin_buster_rifle_(dual|combined|dual_left|dual_right)\\.json")) {
                            String texture = model.getAsJsonObject("textures").get("0").getAsString();
                            assertEquals("funnel:item/twin_buster_rifle", texture);
                            boolean combined = entry.getName().contains("_combined");
                            boolean oneHand = entry.getName().contains("dual_left")
                                    || entry.getName().contains("dual_right");
                            assertEquals(oneHand ? 99 : combined ? 205 : 198,
                                    model.getAsJsonArray("elements").size());
                            for (var element : model.getAsJsonArray("elements"))
                                for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet())
                                    assertEquals("#0", face.getValue().getAsJsonObject().get("texture").getAsString());
                            checked++;
                            zip.closeEntry();
                            continue;
                        }
                        if (entry.getName().matches("assets/funnel/models/item/gn_(sword_ii_(sword|rifle)|sword_v_(sword|rifle|buster_sword|buster_rifle)|sword_bit)\\.json")) {
                            String texture = model.getAsJsonObject("textures").get("0").getAsString();
                            String modelName = entry.getName().substring(
                                    entry.getName().lastIndexOf('/') + 1,
                                    entry.getName().length() - 5);
                            String expectedTexture = modelName.startsWith("gn_sword_ii_")
                                    ? "gn_sword_v_sword"
                                    : modelName.equals("gn_sword_v_sword")
                                        ? "gn_sword_v_buster_rifle" : modelName;
                            assertEquals("funnel:item/" + expectedTexture, texture);
                            int minDetail = modelName.contains("buster_") ? 160
                                    : modelName.equals("gn_sword_bit") ? 50
                                    : modelName.equals("gn_sword_v_sword") ? 40 : 100;
                            assertTrue(model.getAsJsonArray("elements").size() >= minDetail,
                                    "GN weapon model geometry must retain mechanical detail: " + modelName);
                            for (var element : model.getAsJsonArray("elements")) {
                                var cube = element.getAsJsonObject();
                                var from = cube.getAsJsonArray("from");
                                var to = cube.getAsJsonArray("to");
                                for (int axis = 0; axis < 3; axis++) {
                                    double minimum = from.get(axis).getAsDouble();
                                    double maximum = to.get(axis).getAsDouble();
                                    assertTrue(minimum >= -16 && minimum < maximum && maximum <= 32,
                                            modelName + " invalid cube bound on axis " + axis + ": "
                                                    + minimum + ".." + maximum);
                                }
                                for (var face : cube.getAsJsonObject("faces").entrySet())
                                    assertEquals("#0", face.getValue().getAsJsonObject()
                                            .get("texture").getAsString());
                            }
                            checked++;
                            zip.closeEntry();
                            continue;
                        }
                        if (entry.getName().matches("assets/funnel/models/item/(beam_saber_[0-4]|heat_hawk_(off|on))\\.json")) {
                            String id = entry.getName().substring(entry.getName().lastIndexOf('/') + 1,
                                    entry.getName().length() - 5);
                            String expected = id.startsWith("beam_saber_") ? "beam_saber" : id;
                            assertEquals("funnel:item/" + expected, model.getAsJsonObject("textures").get("0").getAsString());
                            assertTrue(model.getAsJsonArray("elements").size() >= 25);
                            for (var element : model.getAsJsonArray("elements")) {
                                var cube = element.getAsJsonObject();
                                for (int i = 0; i < 3; i++) {
                                    double lo = cube.getAsJsonArray("from").get(i).getAsDouble();
                                    double hi = cube.getAsJsonArray("to").get(i).getAsDouble();
                                    assertTrue(lo >= -16 && lo < hi && hi <= 32, id + " out of bounds");
                                }
                                for (var face : cube.getAsJsonObject("faces").entrySet())
                                    assertEquals("#0", face.getValue().getAsJsonObject()
                                            .get("texture").getAsString());
                            }
                            checked++;
                            zip.closeEntry();
                            continue;
                        }
                        if (entry.getName().matches(
                                "assets/funnel/models/item/brau_bro_(controller|single_cannon|twin_cannon)\\.json")) {
                            String tex = model.getAsJsonObject("textures").get("0").getAsString();
                            assertEquals("funnel:item/brau_bro_cannon", tex);
                            int min = entry.getName().contains("controller") ? 7
                                    : entry.getName().contains("twin") ? 45 : 37;
                            assertTrue(model.getAsJsonArray("elements").size() >= min);
                            for (var part : model.getAsJsonArray("elements")) {
                                var e = part.getAsJsonObject();
                                for (int axis = 0; axis < 3; axis++) {
                                    double lo = e.getAsJsonArray("from").get(axis).getAsDouble();
                                    double hi = e.getAsJsonArray("to").get(axis).getAsDouble();
                                    assertTrue(lo >= -16 && lo < hi && hi <= 32);
                                }
                                for (var face : e.getAsJsonObject("faces").entrySet())
                                    assertEquals("#0", face.getValue().getAsJsonObject()
                                            .get("texture").getAsString());
                            }
                            checked++;
                            zip.closeEntry();
                            continue;
                        }
                        if (entry.getName().matches(
                                "assets/funnel/models/item/(gp02_atomic_(bazooka|shield)|barbatos_ultra_mace(_pile)?|gx_(twin_satellite_controller|satellite_(reflector|barrel)))\\.json")) {
                            var tex = model.getAsJsonObject("textures").get("0").getAsString();
                            assertEquals("funnel:item/heavy_weapon_palette", tex);
                            assertTrue(model.getAsJsonArray("elements").size() >= 20);
                            for (var element : model.getAsJsonArray("elements")) {
                                var cube = element.getAsJsonObject();
                                for (int axis=0; axis<3; axis++) {
                                    double lo = cube.getAsJsonArray("from").get(axis).getAsDouble();
                                    double hi = cube.getAsJsonArray("to").get(axis).getAsDouble();
                                    assertTrue(lo>=-16 && lo<hi && hi<=32,
                                        entry.getName() + " invalid cube at axis " + axis);
                                }
                                for (var face : cube.getAsJsonObject("faces").entrySet())
                                    assertEquals("#0", face.getValue().getAsJsonObject()
                                        .get("texture").getAsString());
                            }
                            checked++;
                            zip.closeEntry();
                            continue;
                        }
                        if (entry.getName().matches(
                                "assets/funnel/models/item/(magnum_controller|epyon_(shield|beam_sword|rod_link|rod_tip)|heavyarms_gatling_(body|rotor)|freedom_(backpack|wing_blue|wing_navy|wing_middle|wing_lower|wing_auxiliary|balaena|railgun|lupus_rifle))\\.json")) {
                            assertEquals(entry.getName().endsWith("/epyon_beam_sword.json")?"funnel:item/epyon_beam_sword":entry.getName().contains("/freedom_wing_")?"funnel:item/freedom_wing_palette":"funnel:item/heavy_weapon_palette",
                                model.getAsJsonObject("textures").get("0").getAsString());
                            assertTrue(model.getAsJsonArray("elements").size() >= 12, entry.getName());
                            for (var element : model.getAsJsonArray("elements")) {
                                var cube = element.getAsJsonObject();
                                for (int axis=0; axis<3; axis++) {
                                    double lo=cube.getAsJsonArray("from").get(axis).getAsDouble();
                                    double hi=cube.getAsJsonArray("to").get(axis).getAsDouble();
                                    assertTrue(lo>=-16 && lo<hi && hi<=32, entry.getName());
                                }
                                for (var face : cube.getAsJsonObject("faces").entrySet())
                                    assertEquals("#0",face.getValue().getAsJsonObject().get("texture").getAsString());
                            }
                            checked++;
                            zip.closeEntry();
                            continue;
                        }
                        if (entry.getName().matches("assets/funnel/models/item/(hyper_hammer_(handle|ball|link|shield(_blocking)?)|destiny_(controller|wing_root|wing_outer|wing_inner))\\.json")) {
                            boolean destinyWing=entry.getName().contains("/destiny_wing_");
                            if(destinyWing)assertTrue(model.getAsJsonObject("textures").get("0").getAsString().startsWith("minecraft:block/"));
                            else assertEquals("funnel:item/heavy_weapon_palette",model.getAsJsonObject("textures").get("0").getAsString());
                            assertTrue(model.getAsJsonArray("elements").size()>=3);
                            for(var part:model.getAsJsonArray("elements")){
                                var cube=part.getAsJsonObject();
                                for(int axis=0;axis<3;axis++){
                                    double lo=cube.getAsJsonArray("from").get(axis).getAsDouble(),hi=cube.getAsJsonArray("to").get(axis).getAsDouble();
                                    assertTrue(lo>=-16&&lo<hi&&hi<=32,entry.getName());
                                }
                                for(var face:cube.getAsJsonObject("faces").entrySet()){String ref=face.getValue().getAsJsonObject().get("texture").getAsString();assertTrue(ref.startsWith("#")&&model.getAsJsonObject("textures").has(ref.substring(1)));}
                            }
                            checked++;zip.closeEntry();continue;
                        }
                        if (entry.getName().endsWith("/neozeong_controller.json")) {
                            assertEquals("funnel:item/neozeong_hull", model.get("parent").getAsString());
                            checked++;
                            zip.closeEntry();
                            continue;
                        }
                        String textureId = model.getAsJsonObject("textures").get("0").getAsString();
                        boolean rifleFx = entry.getName().matches(
                                "assets/funnel/models/item/rifle_fx_(rose|mint|green|cyan|gold|blue|magnum)_(beam|flare|ring|impact)[.]json");
                        if (rifleFx) {
                            rifleEffects++;
                            String name = entry.getName().substring(entry.getName().lastIndexOf('/')+1,
                                    entry.getName().length()-5);
                            assertEquals("funnel:item/" + name, textureId);
                            assertEquals(textureId, model.getAsJsonObject("textures").get("particle").getAsString());
                            assertEquals(name.endsWith("_beam") ? 2 : 1, model.getAsJsonArray("elements").size());
                        }
                        assertTrue(rifleFx || textureId.equals("funnel:item/funnel") ||
                                textureId.equals("funnel:block/funnel") ||
                                textureId.equals("funnel:item/funnel_drone_4") ||
                                textureId.equals("funnel:item/funnel_drone_1") ||
                                textureId.equals("funnel:item/funnel_drone_3") ||
                                textureId.equals("funnel:item/fin_barrier_face") ||
                                textureId.equals("funnel:item/heavy_weapon_palette") ||
                                textureId.equals("funnel:item/neozeong_palette") ||
                                textureId.equals("funnel:item/moonlight_0") ||
                                textureId.equals("funnel:item/hover_vehicle_palette"),
                                "Unexpected texture " + textureId);
                        if (entry.getName().endsWith("/funnel_drone_4.json")) {
                            assertEquals("funnel:item/funnel_drone_4", textureId);
                            assertEquals(137, model.getAsJsonArray("elements").size());
                        }
                        for (var element : model.getAsJsonArray("elements")) {
                            for (var face : element.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                                String reference = face.getValue().getAsJsonObject().get("texture").getAsString();
                                assertTrue(reference.startsWith("#") && model.getAsJsonObject("textures")
                                        .has(reference.substring(1)), entry.getName() + ": " + face.getKey());
                            }
                        }
                        checked++;
                    }
                    zip.closeEntry();
                }
            }
            assertEquals(28, rifleEffects, "Four rifle sprites for each of seven hues");
            assertEquals(88, checked - rifleEffects, "Includes the fin barrier and the Heavyarms missile models");
            assertEquals(2, aerialAliases, "Generic Aerial controller and legacy bit aliases");
            assertEquals(27, aerialExports, "14 legacy models + 11 live bit-first pieces + idle and blocking v2 shields");
        }
    }


    @Test void hoverHullsLeaveTheDendrobiumPilotExposedAndGiveTheWaveRiderARaisedFuselage() throws Exception {
        for (String id : java.util.List.of("waverider", "dendrobium", "basejabber", "neozeong")) {
            var path = java.nio.file.Path.of("resourcepack/assets/funnel/models/item", id + "_hull.json");
            var model = parse(java.nio.file.Files.readAllBytes(path));
            boolean coversPilot = false;
            double tallest = 0;
            for (var value : model.getAsJsonArray("elements")) {
                var element = value.getAsJsonObject();
                assertFalse(element.getAsJsonObject("faces").entrySet().stream().anyMatch(face ->
                        "#glass".equals(face.getValue().getAsJsonObject().get("texture").getAsString())), id);
                var from = element.getAsJsonArray("from");
                var to = element.getAsJsonArray("to");
                double top = to.get(1).getAsDouble();
                tallest = Math.max(tallest, top);
                if (from.get(0).getAsDouble() <= 6 && to.get(0).getAsDouble() >= 10
                        && from.get(2).getAsDouble() <= 8 && to.get(2).getAsDouble() >= 8 && top >= 12)
                    coversPilot = true;
            }
            assertEquals(id.equals("waverider"), coversPilot, id);
            if (id.equals("dendrobium")) assertTrue(tallest >= 26, "The containers sit above the rider");
            if (id.equals("waverider")) assertTrue(tallest >= 19, "The folded legs rise above the wings");
        }
    }

    @Test
    void twinBusterUsesSeparateThirdPersonRiflesAndCombinedFirstPerson() throws Exception {
        java.util.Map<String, JsonObject> models = new java.util.HashMap<>();
        try (InputStream in = getClass().getResourceAsStream("/funnel-pack.zip");
             ZipInputStream zip = new ZipInputStream(in)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().startsWith("assets/funnel/items/twin_buster_rifle")
                        && entry.getName().endsWith(".json"))
                    models.put(entry.getName(), parse(zip.readAllBytes()));
                zip.closeEntry();
            }
        }
        JsonObject dual = models.get("assets/funnel/items/twin_buster_rifle_dual.json");
        assertNotNull(dual);
        var select = dual.getAsJsonObject("model");
        assertEquals("minecraft:select", select.get("type").getAsString());
        assertEquals("minecraft:display_context", select.get("property").getAsString());
        assertEquals(2, select.getAsJsonArray("cases").size());
        assertEquals("funnel:item/twin_buster_rifle_dual_right",
                select.getAsJsonArray("cases").get(0).getAsJsonObject()
                        .getAsJsonObject("model").get("model").getAsString());
        assertEquals("funnel:item/twin_buster_rifle_dual_right",
                select.getAsJsonArray("cases").get(1).getAsJsonObject()
                        .getAsJsonObject("model").get("model").getAsString());
        assertTrue(select.getAsJsonArray("cases").get(0).getAsJsonObject()
                .getAsJsonArray("when").toString().contains("firstperson_righthand"));
        assertTrue(select.getAsJsonArray("cases").get(1).getAsJsonObject()
                .getAsJsonArray("when").toString().contains("thirdperson_righthand"));
        assertNotNull(models.get("assets/funnel/items/twin_buster_rifle_dual_left.json"));
        assertNotNull(models.get("assets/funnel/items/twin_buster_rifle_dual_right.json"));
    }

    @Test
    void bitFirstEscutcheonIsExactlyTheUnionOfElevenIndependentBits() throws Exception {
        java.util.Map<String, JsonObject> models = new java.util.HashMap<>();
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip");
             ZipInputStream zip = new ZipInputStream(stream)) {
            ZipEntry entry;
            while ((entry=zip.getNextEntry()) != null) {
                String path = entry.getName();
                if (path.matches("assets/funnel/models/item/aerial_v2_bit_[0-9]{2}\\.json")
                        || path.equals("assets/funnel/models/item/aerial_v2_escutcheon.json")) {
                    models.put(path, parse(zip.readAllBytes()));
                }
                zip.closeEntry();
            }
        }
        assertEquals(12, models.size(), "11 detached bits + joined Escutcheon");
        int count = 0;
        for (int i=1;i<=11;i++) {
            String name = String.format(java.util.Locale.ROOT,
                    "assets/funnel/models/item/aerial_v2_bit_%02d.json",i);
            JsonObject model = models.get(name);
            assertNotNull(model,name);
            int size = model.getAsJsonArray("elements").size();
            assertTrue(size >= 8, "Each bit must have individually authored surfaces: "+name);
            count += size;
        }
        JsonObject joined = models.get("assets/funnel/models/item/aerial_v2_escutcheon.json");
        assertNotNull(joined);
        assertEquals(count + 5,joined.getAsJsonArray("elements").size(),
                "The assembled shield must retain eleven individual bits plus five rear grip blocks");
        var cubes=joined.getAsJsonArray("elements");
        for (int index=count;index<count+5;index++)
            assertTrue(cubes.get(index).getAsJsonObject().getAsJsonArray("to").get(2).getAsDouble()<=8.10,
                    "The rear grip must not penetrate the shield's front");
        assertTrue(cubes.get(count).getAsJsonObject().getAsJsonArray("from").get(2).getAsDouble()<6.5,
                "The crossbar must extend to the back of the assembled shield");
        assertEquals("funnel:item/aerial_escutcheon",
                joined.getAsJsonObject("textures").get("0").getAsString());
        // The earlier preview accidentally reproduced the EX-PLODED pieces rather than
        // the joined reference: enforce a tight, tall shield silhouette.
        double minX=Double.POSITIVE_INFINITY, minY=Double.POSITIVE_INFINITY;
        double maxX=Double.NEGATIVE_INFINITY, maxY=Double.NEGATIVE_INFINITY;
        int brightWhiteFaces=0;
        for(var element : joined.getAsJsonArray("elements")) {
            var cube=element.getAsJsonObject();
            minX=Math.min(minX,cube.getAsJsonArray("from").get(0).getAsDouble());
            minY=Math.min(minY,cube.getAsJsonArray("from").get(1).getAsDouble());
            maxX=Math.max(maxX,cube.getAsJsonArray("to").get(0).getAsDouble());
            maxY=Math.max(maxY,cube.getAsJsonArray("to").get(1).getAsDouble());
            var uv=cube.getAsJsonObject("faces").getAsJsonObject("north").getAsJsonArray("uv");
            if(uv.get(0).getAsDouble()>4.0 && uv.get(0).getAsDouble()<5.0
                    && uv.get(1).getAsDouble()<2.0) brightWhiteFaces++;
        }
        assertTrue((maxY-minY)/(maxX-minX)>2.50 && (maxY-minY)/(maxX-minX)<2.70,
                "Preserve the imported V3 angular shield silhouette");
        assertTrue(maxX-minX<9.2,"White outer armor must not swell outward");
        assertTrue(brightWhiteFaces>45,
                "White front armor must use the brighter white texture patch rather than dark grey");
        assertTrue(count>=180,"Surface bevels and colored details must survive bit-first joining");
        // Shoulder preview v0.8.28: both independent shoulders have a narrower
        // taper than the old broad box-like part. The finished shield still
        // contains the eleven standalone bits and the unchanged rear grip.
        for (int id : new int[]{5,6}) {
            String partPath = String.format(java.util.Locale.ROOT,
                    "assets/funnel/models/item/aerial_v2_bit_%02d.json",id);
            var part=models.get(partPath);
            double shoulderMin=Double.POSITIVE_INFINITY, shoulderMax=Double.NEGATIVE_INFINITY;
            for(var element:part.getAsJsonArray("elements")) {
                var cube=element.getAsJsonObject();
                shoulderMin=Math.min(shoulderMin,cube.getAsJsonArray("from").get(0).getAsDouble());
                shoulderMax=Math.max(shoulderMax,cube.getAsJsonArray("to").get(0).getAsDouble());
            }
            assertEquals(2.14971, shoulderMax-shoulderMin, .00002,
                    "Blue shoulder bit " + id + " must retain the imported V3 width");
        }
        // Regression: the approved 0.8.24 outline is left untouched.
        for (int id : new int[]{4,5,6}) {
            String partPath = String.format(java.util.Locale.ROOT,
                    "assets/funnel/models/item/aerial_v2_bit_%02d.json",id);
            JsonObject part = models.get(partPath);
            assertNotNull(part);
            assertTrue(part.getAsJsonArray("elements").size() >= (id==4 ? 20 : 22),
                    "Nose/shoulder angular facets must survive generation: " + partPath);
        }

        for (int i : new int[]{7,8}) {
            String bit = String.format(java.util.Locale.ROOT,
                    "assets/funnel/models/item/aerial_v2_bit_%02d.json",i);
            var part = models.get(bit);
            assertNotNull(part);
            long longPanels = 0;
            for (var element : part.getAsJsonArray("elements")) {
                var cube = element.getAsJsonObject();
                double h = cube.getAsJsonArray("to").get(1).getAsDouble()
                         - cube.getAsJsonArray("from").get(1).getAsDouble();
                if (h > 3.0) longPanels++;
            }
            assertTrue(longPanels >= 2, "External white armor must have continuous surfaces");
            double bitMinY = Double.POSITIVE_INFINITY, bitMaxY = Double.NEGATIVE_INFINITY;
            for(var element : part.getAsJsonArray("elements")) {
                var cube = element.getAsJsonObject();
                bitMinY = Math.min(bitMinY,cube.getAsJsonArray("from").get(1).getAsDouble());
                bitMaxY = Math.max(bitMaxY,cube.getAsJsonArray("to").get(1).getAsDouble());
            }
            // The short diagonal collar in v0.8.28 ends at local Y=14.88;
            // the shoulder begins at joined Y=7.34, i.e. shell-local Y=14.46.
            // Test the intended overlap without requiring the old square tip.
            assertTrue(bitMaxY-bitMinY > 14.85,
                    "Diagonal white outer bit "+i+" must overlap its blue shoulder");
            assertTrue(part.getAsJsonArray("elements").size() >= 48,
                    "White outer bit "+i+" must include the inboard fairing");
        }

    }

    @Test
    void legacyInventoryIconsAreFramedWithoutChangingWorldDisplays() throws Exception {
        java.util.Map<String, Double> expected = java.util.Map.of(
                "funnel_drone_1", .70,
                "funnel_drone_2", .95,
                "funnel_drone_3", .42,
                "funnel_drone_4", .48);
        java.util.Set<String> checked = new java.util.HashSet<>();
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip");
             ZipInputStream zip = new ZipInputStream(stream)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                for (var check : expected.entrySet()) {
                    if (!entry.getName().equals("assets/funnel/models/item/" +
                            check.getKey() + ".json")) continue;
                    JsonObject model = parse(zip.readAllBytes());
                    JsonObject display = model.getAsJsonObject("display");
                    assertNotNull(display, entry.getName());
                    assertEquals(check.getValue(),
                            display.getAsJsonObject("gui").getAsJsonArray("scale")
                                    .get(0).getAsDouble(), .000001);
                    var fixed = display.getAsJsonObject("fixed").getAsJsonArray("scale");
                    for (int i = 0; i < 3; i++)
                        assertEquals(1.0, fixed.get(i).getAsDouble(), .000001,
                                "Never change in-world ItemDisplay dimensions");
                    assertTrue(model.getAsJsonArray("elements").size() > 0);
                    checked.add(check.getKey());
                    break;
                }
                zip.closeEntry();
            }
        }
        assertEquals(expected.keySet(), checked, "All four original variants must be present");
    }

    @Test
    void aerialFlightModelsStaySlimAndUseOnlyTheFixedContext() throws Exception {
        var assets = new java.util.HashMap<String, JsonObject>();
        try (var zip = new ZipInputStream(getClass().getResourceAsStream("/funnel-pack.zip"))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().contains("/aerial_v2_bit_") && entry.getName().endsWith(".json"))
                    assets.put(entry.getName(), parse(zip.readAllBytes()));
            }
        }
        for (int i = 1; i <= 11; i++) {
            String id = String.format(java.util.Locale.ROOT, "aerial_v2_bit_%02d", i);
            var select = assets.get("assets/funnel/items/" + id + ".json").getAsJsonObject("model");
            assertEquals("minecraft:display_context", select.get("property").getAsString());
            var flight = select.getAsJsonArray("cases").get(0).getAsJsonObject();
            assertEquals("fixed", flight.get("when").getAsString());
            assertEquals("funnel:flight/" + id, flight.getAsJsonObject("model").get("model").getAsString());
            assertEquals("funnel:item/" + id, select.getAsJsonObject("fallback").get("model").getAsString());
            double original = 0;
            for (String folder : new String[]{"item", "flight"}) {
                var model = assets.get("assets/funnel/models/" + folder + "/" + id + ".json");
                double lo = 32, hi = -16;
                for (var part : model.getAsJsonArray("elements")) {
                    var cube = part.getAsJsonObject();
                    lo = Math.min(lo, cube.getAsJsonArray("from").get(2).getAsDouble());
                    hi = Math.max(hi, cube.getAsJsonArray("to").get(2).getAsDouble());
                }
                assertTrue(hi > lo);
                if (folder.equals("item")) original = hi - lo;
                else assertTrue(hi - lo < original * .85, id);
            }
        }
    }

    @Test
    void approved3DControllerAndHandModelsHaveExpectedTransforms() throws Exception {
        java.util.Map<String, JsonObject> found = new java.util.HashMap<>();
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (name.equals("assets/funnel/models/item/aerial_bit_01.json")
                            || name.equals("assets/funnel/models/item/aerial_escutcheon.json")
                            || name.equals("assets/funnel/models/item/aerial_gunbit_rifle.json")) {
                        found.put(name.substring(name.lastIndexOf('/') + 1), parse(zip.readAllBytes()));
                    }
                    zip.closeEntry();
                }
            }
        }
        assertEquals(3, found.size());
        JsonObject bit = found.get("aerial_bit_01.json");
        assertTrue(bit.getAsJsonArray("elements").size() > 0);
        assertTrue(bit.getAsJsonObject("display").getAsJsonObject("gui")
                .getAsJsonArray("scale").get(0).getAsDouble() > 1.0);
        JsonObject shield = found.get("aerial_escutcheon.json");
        JsonObject rifle = found.get("aerial_gunbit_rifle.json");
        assertEquals(681, shield.getAsJsonArray("elements").size(),
                "Escutcheon must preserve the approved outline using fine cross-section elements");
        assertEquals(127, rifle.getAsJsonArray("elements").size(), "Rifle has mirrored geometry on both sides");
        assertNotNull(shield.getAsJsonObject("display").getAsJsonObject("firstperson_lefthand"));
        assertNotNull(shield.getAsJsonObject("display").getAsJsonObject("thirdperson_lefthand"));
        assertNotNull(rifle.getAsJsonObject("display").getAsJsonObject("firstperson_righthand"));
        assertNotNull(rifle.getAsJsonObject("display").getAsJsonObject("thirdperson_righthand"));
        assertEquals(1.44, rifle.getAsJsonObject("display").getAsJsonObject("firstperson_righthand")
                .getAsJsonArray("scale").get(0).getAsDouble(),.00001);
        assertEquals(1.47, rifle.getAsJsonObject("display").getAsJsonObject("thirdperson_righthand")
                .getAsJsonArray("scale").get(0).getAsDouble(),.00001);
    }

    @Test
    void aerialShieldUsesVanillaBlockingStateButKeepsEscutcheonGeometry() throws Exception {
        java.util.Map<String, JsonObject> found = new java.util.HashMap<>();
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (name.equals("assets/funnel/items/aerial_escutcheon.json")
                            || name.equals("assets/funnel/models/item/aerial_v2_escutcheon.json")
                            || name.equals("assets/funnel/models/item/aerial_v2_escutcheon_blocking.json"))
                        found.put(name, parse(zip.readAllBytes()));
                    assertNotEquals("assets/minecraft/items/shield.json", name,
                            "Do not replace the appearance of normal vanilla shields globally");
                    zip.closeEntry();
                }
            }
        }
        assertEquals(3, found.size());
        var custom = found.get("assets/funnel/items/aerial_escutcheon.json")
                .getAsJsonObject("model");
        assertEquals("minecraft:condition", custom.get("type").getAsString());
        assertEquals("minecraft:using_item", custom.get("property").getAsString());
        assertEquals("funnel:item/aerial_v2_escutcheon",
                custom.getAsJsonObject("on_false").get("model").getAsString());
        assertEquals("funnel:item/aerial_v2_escutcheon_blocking",
                custom.getAsJsonObject("on_true").get("model").getAsString());
        JsonObject idle = found.get("assets/funnel/models/item/aerial_v2_escutcheon.json");
        JsonObject raised = found.get("assets/funnel/models/item/aerial_v2_escutcheon_blocking.json");
        assertEquals(491, idle.getAsJsonArray("elements").size());
        assertEquals(idle.get("elements"), raised.get("elements"),
                "Blocking must only change pose, never remove GUND bits");
        assertEquals(idle.get("textures"), raised.get("textures"));
        var idleView = idle.getAsJsonObject("display");
        var raisedView = raised.getAsJsonObject("display");
        assertTrue(idleView.getAsJsonObject("thirdperson_lefthand")
                .getAsJsonArray("scale").get(0).getAsDouble() >= 1.0);
        assertTrue(raisedView.getAsJsonObject("thirdperson_lefthand")
                .getAsJsonArray("scale").get(0).getAsDouble() >= 1.1);
        assertNotEquals(idleView.getAsJsonObject("thirdperson_lefthand"),
                raisedView.getAsJsonObject("thirdperson_lefthand"),
                "A real Minecraft shield has separate holding and blocking positions");
        assertNotEquals(idleView.getAsJsonObject("firstperson_lefthand"),
                raisedView.getAsJsonObject("firstperson_lefthand"));
        for (String hand : java.util.List.of("lefthand", "righthand")) {
            for (boolean thirdPerson : new boolean[]{false, true}) {
                String slot = (thirdPerson ? "thirdperson_" : "firstperson_") + hand;
                JsonObject idlePose = idleView.getAsJsonObject(slot);
                JsonObject guardPose = raisedView.getAsJsonObject(slot);
                assertEquals(idlePose.get("rotation"), guardPose.get("rotation"), slot);
                var idleTranslation = idlePose.getAsJsonArray("translation");
                var guardTranslation = guardPose.getAsJsonArray("translation");
                // Minecraft mirrors the left hand automatically. Both model slots
                // shift outward at rest and draw inward when the player guards.
                assertEquals(thirdPerson ? 1.4 : 4, idleTranslation.get(0).getAsDouble(), .0001);
                assertEquals(1, guardTranslation.get(0).getAsDouble(), .0001);
                assertEquals(thirdPerson ? 2 : -2, idleTranslation.get(1).getAsDouble(), .0001);
                assertEquals(thirdPerson ? 2.2 : -.5, guardTranslation.get(1).getAsDouble(), .0001);
                assertEquals(thirdPerson ? -6.2 : 1, idleTranslation.get(2).getAsDouble(), .0001);
                assertEquals(thirdPerson ? -6.8 : 1.5, guardTranslation.get(2).getAsDouble(), .0001);
                assertEquals(thirdPerson ? 1.38 : 1.62, idlePose.getAsJsonArray("scale").get(0).getAsDouble(), .0001);
                assertEquals(thirdPerson ? 1.5 : 1.695, guardPose.getAsJsonArray("scale").get(0).getAsDouble(), .0001);
            }
        }
        // Inventory/fixed previews must not be affected by native hand pose tuning.
        assertEquals(idleView.get("gui"), raisedView.get("gui"));
        assertEquals(idleView.get("fixed"), raisedView.get("fixed"));
        assertEquals(180, idleView.getAsJsonObject("fixed")
                .getAsJsonArray("rotation").get(1).getAsInt());
    }

    @Test
    void aerialNormalBitProfilesRetainApprovedTapers() throws Exception {
        int[] minimumCubes = {25, 25, 25, 20, 18, 18, 25, 90, 90, 45, 45};
        int tested = 0;
        try (InputStream input = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(input);
            try (ZipInputStream zip = new ZipInputStream(input)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (name.matches("assets/funnel/models/item/aerial_bit_\\d\\d\\.json")) {
                        int n = Integer.parseInt(name.substring(name.length()-7,name.length()-5));
                        JsonObject m = parse(zip.readAllBytes());
                        var elements = m.getAsJsonArray("elements");
                        assertTrue(elements.size() >= minimumCubes[n-1],
                            "Loss of original GUND-bit tapered profile: "+name);
                        var minSizes = new java.util.HashSet<String>();
                        for (var item : elements) {
                            JsonObject e = item.getAsJsonObject();
                            var lo = e.getAsJsonArray("from");
                            var hi = e.getAsJsonArray("to");
                            double x = hi.get(0).getAsDouble() - lo.get(0).getAsDouble();
                            double y = hi.get(1).getAsDouble() - lo.get(1).getAsDouble();
                            assertTrue(x > 0 && y > 0);
                            minSizes.add(String.format(java.util.Locale.ROOT, "%.3f", x));
                        }
                        assertTrue(minSizes.size() >= 3,"Untapered, bounding-box only bit "+name);
                        tested++;
                    }
                    zip.closeEntry();
                }
            }
        }
        assertEquals(11, tested);
    }

    @Test
    void barrierSegmentsPreserveAll145FinModelCubes() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            java.util.Map<String, Integer> counts = new java.util.HashMap<>();
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String path = entry.getName();
                    if (path.matches("assets/funnel/models/item/funnel_drone_1_barrier_(upper|lower|core)\\.json")) {
                        JsonObject model = parse(zip.readAllBytes());
                        counts.put(path, model.getAsJsonArray("elements").size());
                        if (path.endsWith("_core.json")) {
                            var contact = FinBarrierGeometry.CONTACT_IN_MODEL;
                            double[] xyz = {contact.right(), contact.up(), contact.forward()};
                            boolean withinSolid = false;
                            for (var raw : model.getAsJsonArray("elements")) {
                                var cube = raw.getAsJsonObject();
                                if (cube.has("rotation")) continue;
                                boolean inside = true;
                                for (int axis = 0; axis < 3; axis++) {
                                    inside &= cube.getAsJsonArray("from").get(axis).getAsDouble() < xyz[axis]
                                            && xyz[axis] < cube.getAsJsonArray("to").get(axis).getAsDouble();
                                }
                                withinSolid |= inside;
                            }
                            assertTrue(withinSolid, "The barrier vertex must touch the solid hinge");
                        }
                        assertEquals(180, model.getAsJsonObject("display").getAsJsonObject("fixed")
                                .getAsJsonArray("rotation").get(1).getAsInt());
                        assertEquals("funnel:item/funnel_drone_1",
                                model.getAsJsonObject("textures").get("0").getAsString());
                    }
                    zip.closeEntry();
                }
            }
            assertEquals(3, counts.size(), "The barrier requires all three models");
            assertEquals(62, counts.get("assets/funnel/models/item/funnel_drone_1_barrier_upper.json"));
            assertEquals(55, counts.get("assets/funnel/models/item/funnel_drone_1_barrier_lower.json"));
            assertEquals(28, counts.get("assets/funnel/models/item/funnel_drone_1_barrier_core.json"));
            assertEquals(145, counts.values().stream().mapToInt(Integer::intValue).sum(),
                    "Split models must not lose or duplicate fin geometry");
        }
    }

    @Test
    void droneVariantsHaveDifferentGeometryAndEnoughDetail() throws Exception {
        java.util.Map<String, String> signatures = new java.util.HashMap<>();
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String path = entry.getName();
                    if (path.matches("assets/funnel/models/item/funnel_drone_[1-4]\\.json")) {
                        JsonObject model = parse(zip.readAllBytes());
                        assertTrue(model.getAsJsonArray("elements").size() >= 20, path);
                        var geometry = new StringBuilder();
                        for (var cube : model.getAsJsonArray("elements")) {
                            JsonObject obj = cube.getAsJsonObject();
                            geometry.append(obj.get("from")).append(obj.get("to"));
                            if (obj.has("rotation")) geometry.append(obj.get("rotation"));
                        }
                        signatures.put(path, geometry.toString());
                    }
                    zip.closeEntry();
                }
            }
        }
        assertEquals(4, signatures.size(), "All 4 drones must be present");
        assertEquals(4, new HashSet<>(signatures.values()).size(), "All 4 drones need unique shapes");
    }

    @Test
    void qubeleyBitHasLongConicalSilhouetteAndDedicatedTexture() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            boolean modelFound = false, textureFound = false, atlasFound = false;
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    String path = entry.getName();
                    if (path.equals("assets/funnel/models/item/funnel_drone_3.json")) {
                        JsonObject model = parse(zip.readAllBytes());
                        assertEquals("funnel:item/funnel_drone_3",
                                model.getAsJsonObject("textures").get("0").getAsString());
                        var elements = model.getAsJsonArray("elements");
                        assertTrue(elements.size() >= 550 && elements.size() <= 650,
                                "The smooth bell-shaped bit should be detailed but bounded");
                        double minX=100, minY=100, minZ=100, maxX=-100, maxY=-100, maxZ=-100;
                        int sideFacets=0;
                        for (var element : elements) {
                            var cuboid = element.getAsJsonObject();
                            var from = cuboid.getAsJsonArray("from");
                            var to = cuboid.getAsJsonArray("to");
                            for (int axis=0; axis<3; axis++)
                                assertTrue(to.get(axis).getAsDouble()>from.get(axis).getAsDouble(),
                                        "Zero-width or inverted cube at axis " + axis);
                            minX=Math.min(minX,from.get(0).getAsDouble());
                            minY=Math.min(minY,from.get(1).getAsDouble());
                            minZ=Math.min(minZ,from.get(2).getAsDouble());
                            maxX=Math.max(maxX,to.get(0).getAsDouble());
                            maxY=Math.max(maxY,to.get(1).getAsDouble());
                            maxZ=Math.max(maxZ,to.get(2).getAsDouble());
                            if(cuboid.has("rotation")) {
                                String axis=cuboid.getAsJsonObject("rotation").get("axis").getAsString();
                                assertEquals("z", axis);
                                double angle=Math.abs(cuboid.getAsJsonObject("rotation")
                                        .get("angle").getAsDouble());
                                assertTrue(angle==22.5 || angle==45);
                                sideFacets++;
                            }
                        }
                        assertTrue(maxZ-minZ>25, "Bit should be long from nozzle to tail bell");
                        assertTrue(maxZ-minZ>(maxX-minX)*3, "Bit should be a slender cone, not a saucer");
                        assertEquals(maxX-minX,maxY-minY,0.001, "Bell should be round in section");
                        assertTrue(sideFacets>120, "Sixteen-sided tapered shell must be faceted smoothly");
                        modelFound=true;
                    }
                    else if(path.equals("assets/funnel/textures/item/funnel_drone_3.png")) {
                        byte[] imageBytes=zip.readAllBytes();
                        assertTrue(imageBytes.length>100);
                        assertEquals(137,imageBytes[0]&0xff);
                        assertEquals(80,imageBytes[1]&0xff);
                        assertEquals(78,imageBytes[2]&0xff);
                        assertEquals(71,imageBytes[3]&0xff);
                        assertEquals(64,imageBytes[19]&0xff);
                        assertEquals(64,imageBytes[23]&0xff);
                        textureFound=true;
                    }
                    else if(path.equals("assets/minecraft/atlases/items.json")) {
                        String atlas=new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                        assertTrue(atlas.contains("funnel:item/funnel_drone_3"));
                        atlasFound=true;
                    }
                    zip.closeEntry();
                }
            }
            assertTrue(modelFound && textureFound && atlasFound);
        }
    }

    @Test
    void unicornShieldUvsUseMinecraftTextureSpaceAndValidRotations() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            boolean verified = false;
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    if (entry.getName().equals("assets/funnel/models/item/funnel_drone_4.json")) {
                        JsonObject model = parse(zip.readAllBytes());
                        assertEquals("funnel:item/funnel_drone_4",
                                model.getAsJsonObject("textures").get("0").getAsString());
                        for (var element : model.getAsJsonArray("elements")) {
                            JsonObject cuboid = element.getAsJsonObject();
                            for (var face : cuboid.getAsJsonObject("faces").entrySet()) {
                                var uv = face.getValue().getAsJsonObject().getAsJsonArray("uv");
                                assertEquals(4, uv.size());
                                for (var coord : uv) {
                                    assertTrue(coord.getAsDouble() >= 0 && coord.getAsDouble() <= 16,
                                            "UV must be scaled from 256px to 16-unit Minecraft space");
                                }
                            }
                            if (cuboid.has("rotation")) {
                                JsonObject rotation = cuboid.getAsJsonObject("rotation");
                                assertEquals("z", rotation.get("axis").getAsString());
                                assertTrue(Math.abs(rotation.get("angle").getAsDouble()) == 22.5 ||
                                        Math.abs(rotation.get("angle").getAsDouble()) == 45);
                            }
                        }
                        verified = true;
                    }
                    zip.closeEntry();
                }
            }
            assertTrue(verified, "Shield model missing from generated pack");
        }
    }

    @Test
    void itemDefinitionsPointToExistingModelFiles() throws Exception {
        try (InputStream stream = getClass().getResourceAsStream("/funnel-pack.zip")) {
            assertNotNull(stream);
            Set<String> paths = new HashSet<>();
            Set<String> referencedModels = new HashSet<>();
            try (ZipInputStream zip = new ZipInputStream(stream)) {
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    paths.add(entry.getName());
                    if (entry.getName().startsWith("assets/funnel/items/") && entry.getName().endsWith(".json")) {
                        JsonObject item = parse(zip.readAllBytes());
                        JsonObject definition = item.getAsJsonObject("model");
                        if ("minecraft:condition".equals(definition.get("type").getAsString())) {
                            assertEquals("minecraft:using_item",
                                    definition.get("property").getAsString());
                            for (String state : java.util.List.of("on_false", "on_true")) {
                                JsonObject child = definition.getAsJsonObject(state);
                                assertEquals("minecraft:model", child.get("type").getAsString());
                                String id = child.get("model").getAsString();
                                assertTrue(id.startsWith("funnel:item/"), id);
                                referencedModels.add("assets/funnel/models/item/" +
                                        id.substring("funnel:item/".length()) + ".json");
                            }
                        } else if ("minecraft:select".equals(definition.get("type").getAsString())) {
                            assertEquals("minecraft:display_context", definition.get("property").getAsString());
                            for (var pair : definition.getAsJsonArray("cases")) {
                                var child = pair.getAsJsonObject().getAsJsonObject("model");
                                assertEquals("minecraft:model", child.get("type").getAsString());
                                String id = child.get("model").getAsString();
                                assertTrue(id.startsWith("funnel:item/") ||
                                        id.matches("funnel:flight/aerial_v2_bit_(0[1-9]|1[01])"), id);
                                referencedModels.add("assets/funnel/models/" +
                                        id.substring("funnel:".length()) + ".json");
                            }
                            var fallback = definition.getAsJsonObject("fallback");
                            assertEquals("minecraft:model", fallback.get("type").getAsString());
                            String id = fallback.get("model").getAsString();
                            assertTrue(id.startsWith("funnel:item/"), id);
                            referencedModels.add("assets/funnel/models/item/" +
                                    id.substring("funnel:item/".length()) + ".json");
                        } else {
                            assertEquals("minecraft:model", definition.get("type").getAsString());
                            String modelId = definition.get("model").getAsString();
                            assertTrue(modelId.startsWith("funnel:item/"), modelId);
                            referencedModels.add("assets/funnel/models/item/" +
                                    modelId.substring("funnel:item/".length()) + ".json");
                        }
                    }
                    zip.closeEntry();
                }
            }
            assertFalse(referencedModels.isEmpty());
            assertTrue(paths.containsAll(referencedModels), "Every item model must exist in pack");
        }
    }
}
