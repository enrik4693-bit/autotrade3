package de.autotrade;

import net.fabricmc.loader.api.FabricLoader;
import java.io.*;
import java.nio.file.Path;
import java.util.Properties;

public class AutoTradeConfig {
    public static boolean enabled = false;
    public static String targetItem = "minecraft:emerald";
    /** Leer = egal. Sonst z.B. "minecraft:mending" */
    public static String targetEnchant = "";
    public static int minLevel = 1;
    public static boolean closeWhenDone = true;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("autotrade.properties");

    public static void load() {
        if (!FILE.toFile().exists()) return;
        Properties p = new Properties();
        try (Reader r = new FileReader(FILE.toFile())) {
            p.load(r);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "false"));
            targetItem = p.getProperty("targetItem", targetItem);
            targetEnchant = p.getProperty("targetEnchant", "");
            try { minLevel = Integer.parseInt(p.getProperty("minLevel", "1")); } catch (NumberFormatException e) { minLevel = 1; }
            closeWhenDone = Boolean.parseBoolean(p.getProperty("closeWhenDone", "true"));
        } catch (IOException e) { e.printStackTrace(); }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("enabled", String.valueOf(enabled));
        p.setProperty("targetItem", targetItem);
        p.setProperty("targetEnchant", targetEnchant);
        p.setProperty("minLevel", String.valueOf(minLevel));
        p.setProperty("closeWhenDone", String.valueOf(closeWhenDone));
        try (Writer w = new FileWriter(FILE.toFile())) { p.store(w, "AutoTrade config"); }
        catch (IOException e) { e.printStackTrace(); }
    }

    /** Ergänzt fehlendes "minecraft:" */
    public static String normalize(String id) {
        id = id.trim().toLowerCase();
        if (id.isEmpty() || id.contains(":")) return id;
        return "minecraft:" + id;
    }
}
