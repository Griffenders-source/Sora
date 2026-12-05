package com.griffenders.sora.menu;

import com.griffenders.sora.text.Lang;
import com.griffenders.sora.text.Texts;
import com.griffenders.sora.util.JsonConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;

/**
 * /menu: everything there is to do on the server, one click away. Each button runs a command as
 * the player, so it can open any Sora menu or a command from another mod.
 */
public final class MainMenu {
    public static class Button {
        public int slot;
        public String icon = "minecraft:paper";
        public Map<String, String> name;
        public Map<String, String> description = Map.of();
        /** Without the slash, run as the player who clicks. */
        public String command;

        public Button() {
        }

        Button(int slot, String icon, String command, String english, String french, String englishText, String frenchText) {
            this.slot = slot;
            this.icon = icon;
            this.command = command;
            this.name = Lang.texts(english, french);
            this.description = Lang.texts(englishText, frenchText);
        }
    }

    public static class Settings {
        public boolean enabled = true;
        public Map<String, String> title = Lang.texts("What to do?", "Que faire ?");
        public int rows = 3;
        public List<Button> buttons = List.of(
                new Button(10, "minecraft:clock", "challenge", "&eChallenge of the day", "&eDéfi du jour",
                        "A new one every day", "Un nouveau chaque jour"),
                new Button(11, "minecraft:paper", "bounty", "&eBounties", "&ePrimes",
                        "Contracts for the week", "Les contrats de la semaine"),
                new Button(12, "minecraft:beacon", "goal", "&eServer goal", "&eObjectif du serveur",
                        "Everyone working together", "Tout le monde ensemble"),
                new Button(13, "minecraft:iron_sword", "arena join", "&cArena", "&cArène",
                        "Waves of monsters, nobody dies", "Des vagues de monstres, personne ne meurt"),
                new Button(14, "minecraft:map", "treasure", "&eTreasure hunt", "&eChasse au trésor",
                        "Clues to a hidden chest", "Des indices vers un coffre caché"),
                new Button(15, "minecraft:firework_star", "particles", "&dParticle effects", "&dEffets de particules",
                        "Something to wear", "De quoi briller"),
                new Button(16, "minecraft:player_head", "leaderboard", "&6Leaderboard", "&6Classement",
                        "Who plays the most", "Qui joue le plus"),
                new Button(21, "minecraft:name_tag", "rank", "&bMy title", "&bMon titre",
                        "And the next one", "Et le suivant"),
                new Button(23, "minecraft:experience_bottle", "progress", "&aServer level", "&aNiveau du serveur",
                        "Grows with what everyone does", "Monte avec ce que tout le monde fait"));
    }

    private static Settings settings = new Settings();

    private MainMenu() {
    }

    public static void reload() {
        settings = JsonConfig.load("menu.json", Settings.class, Settings::new);
    }

    public static boolean enabled() {
        return settings.enabled;
    }

    public static void open(ServerPlayer player) {
        ButtonMenu.open(player, Texts.format(Lang.pick(settings.title, Lang.of(player), "Sora")), settings.rows, MainMenu::fill);
    }

    private static void fill(ButtonMenu menu) {
        ServerPlayer player = menu.viewer();
        String lang = Lang.of(player);
        for (Button button : settings.buttons) {
            if (button.command == null || button.command.isBlank()) {
                continue;
            }
            String command = button.command.startsWith("/") ? button.command.substring(1) : button.command;
            String description = Lang.pick(button.description, lang, "");
            menu.button(button.slot, ButtonMenu.named(ButtonMenu.icon(button.icon, Items.PAPER),
                    Texts.format(Lang.pick(button.name, lang, command)),
                    description.isEmpty() ? List.of() : List.of(Texts.format("&7" + description))), () -> {
                // a command that answers in chat needs the chest out of the way, one that opens a menu replaces it
                player.closeContainer();
                player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), command);
            });
        }
    }
}
