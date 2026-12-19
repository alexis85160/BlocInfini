package fr.blocinfini.util;

import org.bukkit.ChatColor;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Couleurs (&a, &#RRGGBB), nombres au format français et barres de progression. */
public final class Text {
    private static final Pattern HEX = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final DecimalFormat NUM;
    private static final DecimalFormat DEC;

    static {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.FRANCE);
        s.setGroupingSeparator(' ');
        s.setDecimalSeparator(',');
        NUM = new DecimalFormat("#,##0", s);
        DEC = new DecimalFormat("#,##0.##", s);
    }

    private Text() {}

    public static String color(String s) {
        if (s == null) return "";
        Matcher m = HEX.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String hex = m.group(1);
            StringBuilder r = new StringBuilder("§x");
            for (char c : hex.toCharArray()) r.append('§').append(c);
            m.appendReplacement(sb, Matcher.quoteReplacement(r.toString()));
        }
        m.appendTail(sb);
        return ChatColor.translateAlternateColorCodes('&', sb.toString());
    }

    public static List<String> color(List<String> l) {
        List<String> out = new ArrayList<>();
        if (l != null) for (String s : l) out.add(color(s));
        return out;
    }

    public static String strip(String s) {
        return ChatColor.stripColor(color(s));
    }

    public static String num(long n) {
        synchronized (NUM) { return NUM.format(n); }
    }

    public static String num(double n) {
        synchronized (DEC) { return DEC.format(n); }
    }

    /** Remplace des paires clé/valeur : replace(s, "%a%", 1, "%b%", "x"). */
    public static String replace(String s, Object... kv) {
        if (s == null) return "";
        for (int i = 0; i + 1 < kv.length; i += 2) {
            s = s.replace(String.valueOf(kv[i]), String.valueOf(kv[i + 1]));
        }
        return s;
    }

    public static List<String> replace(List<String> l, Object... kv) {
        List<String> out = new ArrayList<>();
        for (String s : l) out.add(replace(s, kv));
        return out;
    }

    public static String bar(double ratio, int length, String full, String empty) {
        ratio = Math.max(0, Math.min(1, ratio));
        int f = (int) Math.round(ratio * length);
        StringBuilder sb = new StringBuilder();
        sb.append(full);
        for (int i = 0; i < f; i++) sb.append('|');
        sb.append(empty);
        for (int i = f; i < length; i++) sb.append('|');
        return color(sb.toString());
    }

    public static String percent(double ratio) {
        return num(Math.max(0, Math.min(100, ratio * 100.0))) + "%";
    }

    public static String duration(long seconds) {
        if (seconds < 0) seconds = 0;
        long h = seconds / 3600, m = (seconds % 3600) / 60, s = seconds % 60;
        if (h > 0) return h + "h" + String.format("%02d", m);
        if (m > 0) return m + "min" + String.format("%02d", s);
        return s + "s";
    }

    public static String roman(int n) {
        if (n <= 0) return "0";
        int[] v = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        String[] r = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < v.length; i++) while (n >= v[i]) { n -= v[i]; sb.append(r[i]); }
        return sb.toString();
    }
}
