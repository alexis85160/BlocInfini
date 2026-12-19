package fr.blocinfini.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;

/** Messages cliquables (Adventure) à partir de textes colorés classiques (&a, &#RRGGBB). */
public final class Chat {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
            .character('§').hexColors().useUnusualXRepeatedCharacterHexFormat().build();

    private Chat() {}

    /** Texte coloré (codes &) -> composant. */
    public static Component of(String text) {
        return LEGACY.deserialize(Text.color(text));
    }

    /** Envoie une ligne qui lance (run = true) ou propose (run = false) une commande au clic. */
    public static void clickable(CommandSender to, String text, String hover, String command, boolean run) {
        Component c = of(text);
        if (command != null && !command.isBlank()) {
            String cmd = command.startsWith("/") ? command : "/" + command;
            c = c.clickEvent(run ? ClickEvent.runCommand(cmd) : ClickEvent.suggestCommand(cmd));
            if (hover != null && !hover.isBlank()) c = c.hoverEvent(HoverEvent.showText(of(hover)));
        }
        to.sendMessage(c);
    }

    /** Message suivi d'un bouton cliquable : « texte [bouton] ». */
    public static void withButton(CommandSender to, String text, String button, String hover, String command) {
        String cmd = command.startsWith("/") ? command : "/" + command;
        Component btn = of(button).clickEvent(ClickEvent.runCommand(cmd));
        if (hover != null && !hover.isBlank()) btn = btn.hoverEvent(HoverEvent.showText(of(hover)));
        to.sendMessage(of(text).append(Component.space()).append(btn));
    }
}
