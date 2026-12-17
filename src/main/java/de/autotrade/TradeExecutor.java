package de.autotrade;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.SelectMerchantTradeC2SPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.MerchantScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;

public class TradeExecutor {
    private static final int RESULT_SLOT = 2;
    private static final int DELAY_TICKS = 1;   // vorher 3
    private static final int MAX_FAILS = 4;

    private final MerchantScreen screen;
    private int cooldown = 2;                   // vorher 5
    private int tradeIndex = -1;
    private int fails = 0;
    private boolean done = false;
    private boolean selectStep = true;

    public TradeExecutor(MerchantScreen screen) { this.screen = screen; }

    public void tick(MinecraftClient client) {
        if (!AutoTradeConfig.enabled || done || client.player == null
                || client.interactionManager == null || client.getNetworkHandler() == null) return;
        if (cooldown-- > 0) return;
        cooldown = DELAY_TICKS;

        MerchantScreenHandler handler = screen.getScreenHandler();
        TradeOfferList offers = handler.getRecipes();
        if (offers.isEmpty()) return;

        if (tradeIndex < 0) {
            tradeIndex = findTrade(offers);
            if (tradeIndex < 0) {
                String what = AutoTradeConfig.normalize(AutoTradeConfig.targetItem);
                if (!AutoTradeConfig.targetEnchant.isBlank())
                    what += " mit " + AutoTradeConfig.normalize(AutoTradeConfig.targetEnchant) + " ≥ " + AutoTradeConfig.minLevel;
                finish(client, "Kein Trade für " + what + " gefunden.");
                return;
            }
        }

        TradeOffer offer = offers.get(tradeIndex);
        if (offer.isDisabled()) { finish(client, "Villager ist ausverkauft."); return; }

        if (selectStep) {
            handler.setRecipeIndex(tradeIndex);
            handler.switchTo(tradeIndex);
            client.getNetworkHandler().sendPacket(new SelectMerchantTradeC2SPacket(tradeIndex));
            selectStep = false;
        } else {
            ItemStack result = handler.getSlot(RESULT_SLOT).getStack();
            if (result.isEmpty()) {
                if (++fails >= MAX_FAILS) { finish(client, "Keine Zutaten mehr."); return; }
            } else {
                fails = 0;
                client.interactionManager.clickSlot(handler.syncId, RESULT_SLOT, 0,
                        SlotActionType.QUICK_MOVE, client.player);
            }
            selectStep = true;
        }
    }

    private int findTrade(TradeOfferList offers) {
        String wantItem = AutoTradeConfig.normalize(AutoTradeConfig.targetItem);
        String wantEnch = AutoTradeConfig.normalize(AutoTradeConfig.targetEnchant);
        for (int i = 0; i < offers.size(); i++) {
            ItemStack sell = offers.get(i).getSellItem();
            if (!Registries.ITEM.getId(sell.getItem()).toString().equals(wantItem)) continue;
            if (wantEnch.isEmpty() || hasEnchant(sell, wantEnch, AutoTradeConfig.minLevel)) return i;
        }
        return -1;
    }

    /** Prüft normale Verzauberungen UND gespeicherte (verzauberte Bücher). */
    private static boolean hasEnchant(ItemStack stack, String id, int minLevel) {
        return check(stack.get(DataComponentTypes.STORED_ENCHANTMENTS), id, minLevel)
            || check(stack.get(DataComponentTypes.ENCHANTMENTS), id, minLevel);
    }

    private static boolean check(ItemEnchantmentsComponent comp, String id, int minLevel) {
        if (comp == null) return false;
        for (RegistryEntry<Enchantment> e : comp.getEnchantments()) {
            boolean match = e.getKey().map(k -> k.getValue().toString().equals(id)).orElse(false);
            if (match && comp.getLevel(e) >= minLevel) return true;
        }
        return false;
    }

    private void finish(MinecraftClient client, String msg) {
        done = true;
        client.player.sendMessage(Text.literal("§6[AutoTrade] §f" + msg), false);
        if (AutoTradeConfig.closeWhenDone) client.player.closeHandledScreen();
    }
}
