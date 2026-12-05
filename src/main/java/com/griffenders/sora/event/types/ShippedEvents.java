package com.griffenders.sora.event.types;

import com.griffenders.sora.particle.ParticleEffects;
import com.griffenders.sora.text.Lang;
import com.griffenders.sora.util.Effects;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom events shipped with Sora: odd ones for fun, and some for other mods, written to the
 * config only when that mod is installed.
 */
final class ShippedEvents {
    private static final Map<String, CustomEvent.Settings> ALL = new LinkedHashMap<>();

    static {
        CustomEvent.Settings skyfall = event("aether", "Sky Invasion", "Invasion céleste",
                "Creatures of the Aether are slipping through the clouds. Feathers fall with them.",
                "Des créatures de l'Aether passent à travers les nuages. Des plumes tombent avec elles.",
                "The sky closes again.", "Le ciel se referme.");
        skyfall.color = "blue";
        skyfall.durationMinutes = 10;
        skyfall.playerEffects = List.of(new Effects.Entry("minecraft:slow_falling", 0));
        CustomEvent.Wave zephyrs = new CustomEvent.Wave(45, 1, 4, "aether:zephyr");
        zephyrs.height = 14;
        skyfall.waves = List.of(zephyrs, new CustomEvent.Wave(30, 1, 8, "aether:cockatrice"));
        skyfall.dropEverySeconds = 12;
        skyfall.drops = List.of(
                new StarShower.Drop("aether:ambrosium_shard", 0.25),
                new StarShower.Drop("aether:blue_berry", 0.2),
                new StarShower.Drop("aether:golden_amber", 0.15),
                new StarShower.Drop("aether:zanite_gemstone", 0.1));
        ParticleEffects.Layer leaves = new ParticleEffects.Layer("aura", "aether:golden_oak_leaves", 4, 3, 6, 6);
        leaves.spreadY = 2;
        skyfall.particles = List.of(leaves);
        skyfall.minWorldDays = 7;
        ALL.put("aether_skyfall", skyfall);

        CustomEvent.Settings mages = event("irons_spellbooks", "Rogue Mages", "Mages renégats",
                "Rogue mages roam the land. What they carry is worth the fight.",
                "Des mages renégats parcourent les terres. Ce qu'ils transportent vaut le combat.",
                "The rogue mages are gone.", "Les mages renégats sont partis.");
        mages.durationMinutes = 15;
        CustomEvent.Wave casters = new CustomEvent.Wave(60, 1, 6,
                "irons_spellbooks:pyromancer", "irons_spellbooks:cryomancer", "irons_spellbooks:necromancer");
        casters.minDistance = 16;
        casters.maxDistance = 32;
        mages.waves = List.of(casters);
        mages.dropEverySeconds = 20;
        mages.drops = List.of(
                new StarShower.Drop("irons_spellbooks:arcane_essence", 0.3),
                new StarShower.Drop("irons_spellbooks:common_ink", 0.1));
        mages.particles = List.of(new ParticleEffects.Layer("aura", "minecraft:enchant", 3, 6, 1, 3));
        mages.minWorldDays = 10;
        ALL.put("rogue_mages", mages);

        CustomEvent.Settings grottols = event("mowziesmobs", "Grottol Rush", "Ruée des grottols",
                "Grottols came up to the surface. Catch them before they dig back down!",
                "Des grottols sont remontés à la surface. Attrapez-les avant qu'ils ne replongent !",
                "The grottols went back underground.", "Les grottols sont retournés sous terre.");
        grottols.color = "green";
        grottols.durationMinutes = 8;
        CustomEvent.Wave rush = new CustomEvent.Wave(30, 2, 8, "mowziesmobs:grottol");
        rush.minDistance = 8;
        rush.maxDistance = 20;
        grottols.waves = List.of(rush);
        grottols.minWorldDays = 3;
        ALL.put("grottol_rush", grottols);

        CustomEvent.Settings harvest = event("farmersdelight", "Harvest Festival", "Fête des récoltes",
                "The harvest is plentiful: food falls from the sky and everyone feels at home.",
                "La récolte est abondante : la nourriture tombe du ciel et tout le monde se sent bien.",
                "The festival is over, back to the fields.", "La fête est finie, retour aux champs.");
        harvest.color = "yellow";
        harvest.durationMinutes = 15;
        harvest.playerEffects = List.of(
                new Effects.Entry("farmersdelight:comfort", 0),
                new Effects.Entry("farmersdelight:nourishment", 0));
        harvest.dropEverySeconds = 8;
        harvest.drops = List.of(
                new StarShower.Drop("farmersdelight:tomato", 0.2),
                new StarShower.Drop("farmersdelight:cabbage", 0.2),
                new StarShower.Drop("farmersdelight:onion", 0.2),
                new StarShower.Drop("farmersdelight:rice", 0.15),
                new StarShower.Drop("farmersdelight:apple_pie_slice", 0.1),
                new StarShower.Drop("farmersdelight:apple_cider", 0.05));
        harvest.particles = List.of(new ParticleEffects.Layer("aura", "minecraft:happy_villager", 10, 2, 1, 1.5));
        ALL.put("harvest_festival", harvest);

        CustomEvent.Settings tide = event("cataclysm", "Deepling Tide", "Marée des Deeplings",
                "The tide brings Deeplings ashore tonight. Stay together.",
                "La marée amène des Deeplings sur la terre ferme cette nuit. Restez groupés.",
                "The Deeplings went back to the deep.", "Les Deeplings sont retournés dans les profondeurs.");
        tide.color = "blue";
        tide.nightOnly = true;
        tide.durationMinutes = 9;
        tide.waves = List.of(new CustomEvent.Wave(40, 1, 8,
                "cataclysm:deepling", "cataclysm:deepling_angler", "cataclysm:deepling_brute"));
        tide.minWorldDays = 10;
        tide.minPlayers = 2;
        ALL.put("deepling_tide", tide);
        fun();
    }

    private static void fun() {
        CustomEvent.Settings flipped = event(null, "Upside Down", "Monde à l'envers",
                "Every creature around has flipped over. Nobody knows why.",
                "Toutes les créatures se sont retournées. Personne ne sait pourquoi.",
                "Everything is back on its feet.", "Tout est revenu sur ses pattes.");
        flipped.outsideOnly = false;
        flipped.twists.mobName = "Dinnerbone";
        ALL.put("upside_down", flipped);

        CustomEvent.Settings rainbow = event(null, "Rainbow Flock", "Troupeau arc-en-ciel",
                "A flock of rainbow sheep is passing through.",
                "Un troupeau de moutons arc-en-ciel traverse la région.",
                "The rainbow flock moved on.", "Le troupeau arc-en-ciel est reparti.");
        rainbow.color = "pink";
        rainbow.waves = List.of(new CustomEvent.Wave(30, 2, 12, "minecraft:sheep"));
        rainbow.twists.mobs = List.of("minecraft:sheep");
        rainbow.twists.mobName = "jeb_";
        ALL.put("rainbow_flock", rainbow);

        CustomEvent.Settings noise = event(null, "Cacophony", "Cacophonie",
                "Animals have forgotten their own voice. Listen closely...",
                "Les animaux ont oublié leur propre cri. Tendez l'oreille...",
                "Everyone found their voice again.", "Chacun a retrouvé sa voix.");
        noise.color = "green";
        noise.durationMinutes = 15;
        noise.outsideOnly = false;
        noise.twists.mixedUpSounds = true;
        ALL.put("cacophony", noise);

        CustomEvent.Settings flying = event(null, "Everything Flies", "Tout s'envole",
                "Animals and monsters keep floating up high, and you jump like on the moon. Nobody gets hurt landing.",
                "Animaux et monstres s'envolent très haut, et vous sautez comme sur la lune. Personne ne se fait mal en retombant.",
                "Everyone keeps their feet on the ground again.", "Tout le monde garde de nouveau les pieds sur terre.");
        flying.color = "white";
        // mobs: all, animals, monsters or mob ids, an empty list for the players only;
        // player_attributes empty for the mobs only
        flying.twists.mobs = List.of("all");
        flying.twists.mobAttributes = List.of(new Twists.Change("minecraft:generic.gravity", 0.35, 0.35));
        flying.twists.mobEffects = List.of(new Effects.Entry("minecraft:levitation", 4));
        flying.twists.effectsEverySeconds = 12;
        flying.twists.effectsSeconds = 4;
        flying.twists.playerAttributes = List.of(
                new Twists.Change("minecraft:generic.gravity", 0.35, 0.35),
                new Twists.Change("minecraft:generic.jump_strength", 1.4, 1.4));
        flying.twists.noFallDamage = true;
        ALL.put("flying_animals", flying);

        CustomEvent.Settings sizes = event(null, "Size Chaos", "Tailles en folie",
                "Creatures come in every size today: tiny zombies, giant chickens.",
                "Les créatures ont toutes les tailles aujourd'hui : zombies minuscules, poules géantes.",
                "Everything is back to its usual size.", "Tout a retrouvé sa taille habituelle.");
        sizes.color = "yellow";
        sizes.outsideOnly = false;
        sizes.twists.mobAttributes = List.of(new Twists.Change("minecraft:generic.scale", 0.3, 2.5));
        sizes.minWorldDays = 2;
        ALL.put("size_chaos", sizes);


        CustomEvent.Settings coffee = event(null, "Too Much Coffee", "Overdose de café",
                "Someone spiked the water with coffee. Everything moves way too fast.",
                "Quelqu'un a mis du café dans l'eau. Tout bouge beaucoup trop vite.",
                "The caffeine wore off.", "L'effet du café est retombé.");
        coffee.color = "red";
        coffee.durationMinutes = 10;
        coffee.outsideOnly = false;
        coffee.playerEffects = List.of(new Effects.Entry("minecraft:speed", 2), new Effects.Entry("minecraft:haste", 1));
        coffee.twists.mobAttributes = List.of(new Twists.Change("minecraft:generic.movement_speed", 1.8, 1.8));
        ALL.put("too_much_coffee", coffee);

        CustomEvent.Settings shrunk = event(null, "Shrunk Players", "Joueurs rétrécis",
                "Every player has shrunk. The world suddenly looks huge.",
                "Tous les joueurs ont rétréci. Le monde paraît soudain immense.",
                "Players are back to their size.", "Les joueurs ont retrouvé leur taille.");
        shrunk.color = "green";
        shrunk.durationMinutes = 10;
        shrunk.outsideOnly = false;
        shrunk.twists.mobs = List.of();
        shrunk.twists.playerAttributes = List.of(new Twists.Change("minecraft:generic.scale", 0.35, 0.35));
        ALL.put("shrunk_players", shrunk);
    }

    private ShippedEvents() {
    }

    static Map<String, CustomEvent.Settings> all() {
        return ALL;
    }

    private static CustomEvent.Settings event(String mod, String english, String french,
                                              String introEnglish, String introFrench, String endEnglish, String endFrench) {
        CustomEvent.Settings settings = new CustomEvent.Settings();
        settings.requiredMods = mod == null ? List.of() : List.of(mod);
        settings.weight = mod == null ? 4 : 6;
        settings.name = Lang.texts(english, french);
        settings.intro = Lang.texts(introEnglish, introFrench);
        settings.end = Lang.texts(endEnglish, endFrench);
        return settings;
    }
}
