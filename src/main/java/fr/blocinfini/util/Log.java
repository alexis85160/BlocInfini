package fr.blocinfini.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.logger.slf4j.ComponentLogger;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Journal de la console : couleurs, rapport de démarrage encadré
 * et anti-spam pour les avertissements qui se répètent.
 */
public final class Log {

    private static final TextColor ACCENT = TextColor.color(0xF5A623);
    private static final TextColor FRAME = NamedTextColor.DARK_GRAY;
    private static final TextColor LABEL = NamedTextColor.GRAY;
    private static final int WIDTH = 60;

    private static ComponentLogger logger;
    private static final Map<String, Long> lastWarn = new ConcurrentHashMap<>();

    private Log() {}

    public static void init(JavaPlugin plugin) { logger = plugin.getComponentLogger(); }

    private static ComponentLogger logger() {
        if (logger == null) logger = ComponentLogger.logger("BlocInfini");
        return logger;
    }

    public static void info(String msg) { logger().info(Component.text(msg, NamedTextColor.WHITE)); }

    public static void success(String msg) { logger().info(Component.text(msg, NamedTextColor.GREEN)); }

    public static void warn(String msg) { logger().warn(Component.text(msg, NamedTextColor.YELLOW)); }

    public static void error(String msg) { logger().error(Component.text(msg, NamedTextColor.RED)); }

    public static void error(String msg, Throwable t) { logger().error(Component.text(msg, NamedTextColor.RED), t); }

    /** Avertissement limité à un message par clé et par période (évite d'inonder la console). */
    public static boolean warnOnce(String key, long periodMs, String msg) {
        long now = System.currentTimeMillis();
        Long last = lastWarn.get(key);
        if (last != null && now - last < periodMs) return false;
        lastWarn.put(key, now);
        warn(msg);
        return true;
    }

    // ------------------------------------------------------------ rapport encadré

    /** Rapport de démarrage lisible d'un coup d'œil (contenu, intégrations, réglages). */
    public static final class Report {
        private final String title;
        private final String subtitle;
        private final List<Component> lines = new ArrayList<>();
        private int warnings;

        public Report(String title, String subtitle) {
            this.title = title;
            this.subtitle = subtitle;
        }

        public Report section(String name) {
            lines.add(Component.text("  " + name.toUpperCase(), ACCENT, TextDecoration.BOLD));
            return this;
        }

        public Report row(String label, String value) {
            lines.add(Component.text("    " + pad(label, 16), LABEL).append(Component.text(value, NamedTextColor.WHITE)));
            return this;
        }

        /** Ligne d'état : vert « ACTIF », sinon gris (facultatif) ou jaune (important). */
        public Report status(String label, boolean ok, String okText, String offText, boolean important) {
            Component state = ok
                    ? Component.text("■ ACTIF  ", NamedTextColor.GREEN)
                    : Component.text("■ ABSENT ", important ? NamedTextColor.YELLOW : NamedTextColor.DARK_GRAY);
            if (!ok && important) warnings++;
            lines.add(Component.text("    " + pad(label, 16), LABEL).append(state)
                    .append(Component.text(ok ? okText : offText, ok ? NamedTextColor.WHITE : NamedTextColor.GRAY)));
            return this;
        }

        /** Ligne de vérification : vert « OK » ou jaune « À VOIR ». */
        public Report check(String label, boolean ok, String okText, String badText) {
            if (!ok) warnings++;
            lines.add(Component.text("    " + pad(label, 16), LABEL)
                    .append(ok ? Component.text("■ OK     ", NamedTextColor.GREEN) : Component.text("■ À VOIR ", NamedTextColor.YELLOW))
                    .append(Component.text(ok ? okText : badText, ok ? NamedTextColor.WHITE : NamedTextColor.YELLOW)));
            return this;
        }

        public Report blank() {
            lines.add(Component.empty());
            return this;
        }

        public int warnings() { return warnings; }

        public void print(String footer) {
            String bar = "─".repeat(WIDTH);
            ComponentLogger l = logger();
            l.info(Component.text("┌" + bar, FRAME));
            l.info(Component.text("│ ", FRAME)
                    .append(Component.text(title, ACCENT, TextDecoration.BOLD))
                    .append(Component.text("  " + subtitle, NamedTextColor.GRAY)));
            l.info(Component.text("├" + bar, FRAME));
            for (Component c : lines) l.info(Component.text("│", FRAME).append(c));
            l.info(Component.text("├" + bar, FRAME));
            Component end = warnings == 0
                    ? Component.text(" " + footer, NamedTextColor.GREEN)
                    : Component.text(" " + footer + "  ·  " + warnings + " point(s) à vérifier", NamedTextColor.YELLOW);
            l.info(Component.text("└", FRAME).append(end));
        }
    }

    private static String pad(String s, int n) {
        return s.length() >= n ? s + " " : s + " ".repeat(n - s.length());
    }
}
