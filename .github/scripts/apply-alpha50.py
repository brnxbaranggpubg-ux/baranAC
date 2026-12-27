from pathlib import Path

def replace_once(path, old, new):
    p = Path(path)
    source = p.read_text(encoding="utf-8")
    if new in source:
        print("Already applied:", path)
        return
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"Expected one anchor in {path}, found {count}")
    p.write_text(source.replace(old, new, 1), encoding="utf-8")
    print("Applied Alpha.50:", path)

replace_once(
    "src/main/java/com/baranac/command/BaranCommands.java",
    '                        .then(CommandManager.literal("menu")',
    '                        .then(CommandManager.literal("Close")\n'
    '                                .then(CommandManager.argument("module", StringArgumentType.word())\n'
    '                                        .executes(ctx -> setModule(ctx.getSource(), StringArgumentType.getString(ctx, "module"), false))))\n'
    '                        .then(CommandManager.literal("Open")\n'
    '                                .then(CommandManager.argument("module", StringArgumentType.word())\n'
    '                                        .executes(ctx -> setModule(ctx.getSource(), StringArgumentType.getString(ctx, "module"), true))))\n'
    '                        .then(CommandManager.literal("menu")'
)
replace_once(
    "src/main/java/com/baranac/command/BaranCommands.java",
    '    private static int setAntiXray(ServerCommandSource source, boolean enabled) {',
    '    private static int setModule(ServerCommandSource source, String module, boolean enabled) {\n'
    '        try {\n'
    '            if (module.equalsIgnoreCase("all")) BaranConfig.setEnabled(enabled);\n'
    '            else if (module.equalsIgnoreCase("nofall")) BaranConfig.setModuleEnabled("nofall", enabled);\n'
    '            else { source.sendError(Text.literal("[BaranAC] Bilinmeyen modül: " + module + ". Desteklenenler: nofall, All.")); return 0; }\n'
    '            source.sendFeedback(() -> Text.literal("[BaranAC] " + module + (enabled ? " açıldı." : " kapatıldı.")), false);\n'
    '            return 1;\n'
    '        } catch (IOException e) {\n'
    '            source.sendError(Text.literal("[BaranAC] Modül ayarı kaydedilemedi: " + e.getMessage()));\n'
    '            return 0;\n'
    '        }\n'
    '    }\n\n'
    '    private static int setAntiXray(ServerCommandSource source, boolean enabled) {'
)
replace_once(
    "src/main/java/com/baranac/config/BaranConfig.java",
    '    private static volatile boolean noWebCheckEnabled = true;',
    '    private static volatile boolean noWebCheckEnabled = true;\n'
    '    private static final java.util.concurrent.ConcurrentHashMap<String, Boolean> MODULE_CHECKS = new java.util.concurrent.ConcurrentHashMap<>();'
)
replace_once(
    "src/main/java/com/baranac/config/BaranConfig.java",
    '        noWebCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.movement.noweb.enabled", "true"));',
    '        noWebCheckEnabled = Boolean.parseBoolean(p.getProperty("checks.movement.noweb.enabled", "true"));\n'
    '        MODULE_CHECKS.clear();\n'
    '        for (String key : p.stringPropertyNames()) {\n'
    '            if (key.startsWith("checks.modules.") && key.endsWith(".enabled")) {\n'
    '                String name = key.substring("checks.modules.".length(), key.length() - ".enabled".length());\n'
    '                MODULE_CHECKS.put(name.toLowerCase(java.util.Locale.ROOT), Boolean.parseBoolean(p.getProperty(key, "true")));\n'
    '            }\n'
    '        }'
)
replace_once(
    "src/main/java/com/baranac/config/BaranConfig.java",
    '    public static void setAutoBanEnabled(boolean value) throws IOException {',
    '    public static void setEnabled(boolean value) throws IOException { update("enabled", Boolean.toString(value)); }\n'
    '    public static void setModuleEnabled(String module, boolean value) throws IOException {\n'
    '        String safe = module.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", "");\n'
    '        if (safe.isBlank() || safe.equals("all")) throw new IllegalArgumentException("Invalid module");\n'
    '        update("checks.modules." + safe + ".enabled", Boolean.toString(value));\n'
    '    }\n'
    '    public static boolean isModuleEnabled(String module) {\n'
    '        return MODULE_CHECKS.getOrDefault(module.toLowerCase(java.util.Locale.ROOT), true);\n'
    '    }\n\n'
    '    public static void setAutoBanEnabled(boolean value) throws IOException {'
)
replace_once(
    "src/main/java/com/baranac/checks/UnifiedDetectionEngine.java",
    '        String safeSource = normalize(source);',
    '        String safeSource = normalize(source);\n'
    '        if (safeSource.toLowerCase(Locale.ROOT).contains("nofall") && !BaranConfig.isModuleEnabled("nofall")) return;'
)
