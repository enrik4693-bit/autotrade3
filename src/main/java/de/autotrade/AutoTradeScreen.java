package de.autotrade;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class AutoTradeScreen extends Screen {
    private static final String[] ITEM_PRESETS = {
        "minecraft:emerald", "minecraft:enchanted_book", "minecraft:experience_bottle",
        "minecraft:diamond_sword", "minecraft:diamond_pickaxe", "minecraft:golden_carrot",
        "minecraft:name_tag", "minecraft:glass"
    };
    private static final String[] ENCH_PRESETS = {
        "", "minecraft:mending", "minecraft:unbreaking", "minecraft:efficiency", "minecraft:sharpness",
        "minecraft:protection", "minecraft:fortune", "minecraft:silk_touch", "minecraft:looting",
        "minecraft:feather_falling", "minecraft:power", "minecraft:infinity"
    };

    private final Screen parent;
    private TextFieldWidget itemField, enchField;
    private ButtonWidget levelButton;
    private int itemPreset = 0, enchPreset = 0;

    public AutoTradeScreen(Screen parent) {
        super(Text.literal("AutoTrade"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int y = height / 2 - 90;

        addDrawableChild(ButtonWidget.builder(toggleText(), b -> {
            AutoTradeConfig.enabled = !AutoTradeConfig.enabled;
            b.setMessage(toggleText());
        }).dimensions(cx - 100, y, 200, 20).build());

        itemField = new TextFieldWidget(textRenderer, cx - 100, y + 38, 145, 20, Text.literal("Item"));
        itemField.setMaxLength(128);
        itemField.setText(AutoTradeConfig.targetItem);
        addDrawableChild(itemField);
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> {
            itemPreset = (itemPreset + 1) % ITEM_PRESETS.length;
            itemField.setText(ITEM_PRESETS[itemPreset]);
        }).dimensions(cx + 50, y + 38, 50, 20).build());

        enchField = new TextFieldWidget(textRenderer, cx - 100, y + 76, 145, 20, Text.literal("Verzauberung"));
        enchField.setMaxLength(128);
        enchField.setText(AutoTradeConfig.targetEnchant);
        addDrawableChild(enchField);
        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> {
            enchPreset = (enchPreset + 1) % ENCH_PRESETS.length;
            enchField.setText(ENCH_PRESETS[enchPreset]);
        }).dimensions(cx + 50, y + 76, 50, 20).build());

        levelButton = addDrawableChild(ButtonWidget.builder(levelText(), b -> {
            AutoTradeConfig.minLevel = AutoTradeConfig.minLevel % 5 + 1;
            b.setMessage(levelText());
        }).dimensions(cx - 100, y + 100, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(closeText(), b -> {
            AutoTradeConfig.closeWhenDone = !AutoTradeConfig.closeWhenDone;
            b.setMessage(closeText());
        }).dimensions(cx - 100, y + 124, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Speichern & Schließen"), b -> close())
                .dimensions(cx - 100, y + 156, 200, 20).build());
    }

    private Text toggleText() { return Text.literal("Auto-Trade: " + (AutoTradeConfig.enabled ? "§aAN" : "§cAUS")); }
    private Text levelText() { return Text.literal("Mindest-Level: " + AutoTradeConfig.minLevel); }
    private Text closeText() { return Text.literal("Fenster danach schließen: " + (AutoTradeConfig.closeWhenDone ? "§aJa" : "§cNein")); }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = width / 2, y = height / 2 - 90;
        ctx.drawCenteredTextWithShadow(textRenderer, title, cx, y - 16, 0xFFFFFFFF);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Ergebnis-Item:"), cx - 100, y + 27, 0xFFAAAAAA);
        ctx.drawTextWithShadow(textRenderer, Text.literal("Verzauberung (leer = egal):"), cx - 100, y + 65, 0xFFAAAAAA);
    }

    @Override
    public void close() {
        AutoTradeConfig.targetItem = AutoTradeConfig.normalize(itemField.getText());
        AutoTradeConfig.targetEnchant = AutoTradeConfig.normalize(enchField.getText());
        AutoTradeConfig.save();
        client.setScreen(parent);
    }
}
