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
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;

public class TradeExecutor {
    private static final int RESULT_SLOT = 2;
    private static final int WAIT_AFTER_SELECT = 4;  // Ticks, bis der Server die Slots gefuellt hat
    private static final int WAIT_AFTER_CLICK = 2;
    private static final int RESELECT_AFTER = 10;    // so lange auf ein Ergebnis warten, dann neu auswaehlen
    private static final int GIVE_UP_AFTER = 100;    // 5 Sekunden ohne Fortschritt -> Abbruch

    private final MerchantScreen screen;
    private int cooldown = 3;
    private int tradeIndex = -1;
    private boolean selected = false;
    private int waitingTicks = 0;
    private int noProgressTicks = 0;
    private int trades = 0;
    private boolean done = false;

    public TradeExecutor(MerchantScreen screen) { this.screen = screen; }

    public void tick(MinecraftClient client) {
        if (!AutoTradeConfig.enabled || done || client.player == null
                || client.interactionManager == null || client.getNetworkHandler() == null) return;

        MerchantScreenHandler handler = screen.getScreenHandler();
        TradeOfferList offers = handler.getRecipes();
        if (offers.isEmpty()) return;   // Angebote noch nicht angekommen

        if (cooldown > 0) { cooldown--; return; }

        if (tradeIndex < 0) {
            tradeIndex = findTrade(offers, handler);
            if (tradeIndex < 0) {
                String what = AutoTradeConfig.normalize(AutoTradeConfig.targetItem);
                if (!AutoTradeConfig.targetEnchant.isBlank())
                    what += " mit " + AutoTradeConfig.normalize(AutoTradeConfig.targetEnchant) + " >= " + AutoTradeConfig.minLevel;
                finish(client, "Kein Trade fuer " + what + " gefunden.");
                return;
            }
        }

        TradeOffer offer = offers.get(tradeIndex);
        if (offer.isDisabled()) { finish(client, "Villager ist ausverkauft. (" + trades + " Trades)"); return; }

        // Selbst nachzaehlen, ob genug Zutaten da sind (Inventar + Eingabeslots)
        if (!hasEnough(handler, offer.getDisplayedFirstBuyItem())
                || !hasEnough(handler, offer.getDisplayedSecondBuyItem())) {
            finish(client, "Keine Zutaten mehr. (" + trades + " Trades)");
            return;
        }

        if (!selected) {
            // Trade auswaehlen -> Server legt die Zutaten aus dem Inventar in die Slots
            handler.setRecipeIndex(tradeIndex);
            handler.switchTo(tradeIndex);
            client.getNetworkHandler().sendPacket(new SelectMerchantTradeC2SPacket(tradeIndex));
            selected = true;
            waitingTicks = 0;
            cooldown = WAIT_AFTER_SELECT;
            return;
        }

        ItemStack result = handler.getSlot(RESULT_SLOT).getStack();
        if (!result.isEmpty()) {
            // Shift-Klick: tradet so oft, wie die Zutaten in den Slots reichen
            client.interactionManager.clickSlot(handler.syncId, RESULT_SLOT, 0,
                    SlotActionType.QUICK_MOVE, client.player);
            trades++;
            noProgressTicks = 0;
            selected = false;          // danach neu auswaehlen, damit die Slots wieder aufgefuellt werden
            cooldown = WAIT_AFTER_CLICK;
            return;
        }

        // Noch kein Ergebnis da -> etwas warten, dann erneut auswaehlen
        waitingTicks++;
        noProgressTicks++;
        if (noProgressTicks >= GIVE_UP_AFTER) {
            finish(client, "Der Server liefert kein Ergebnis. Abgebrochen. (" + trades + " Trades)");
            return;
        }
        if (waitingTicks >= RESELECT_AFTER) selected = false;
    }

    /** Zaehlt das Item im ganzen Handelsfenster (ohne Ergebnis-Slot). Leerer Stack = nichts noetig. */
    private static boolean hasEnough(MerchantScreenHandler handler, ItemStack needed) {
        if (needed == null || needed.isEmpty()) return true;
        int count = 0;
        for (int i = 0; i < handler.slots.size(); i++) {
            if (i == RESULT_SLOT) continue;
            Slot slot = handler.slots.get(i);
            ItemStack s = slot.getStack();
            if (!s.isEmpty() && s.getItem() == needed.getItem()) count += s.getCount();
        }
        return count >= needed.getCount();
    }

    /** Nimmt den ersten passenden Trade, fuer den du die Zutaten hast (z.B. Netherwarzen statt Gammelfleisch). */
    private int findTrade(TradeOfferList offers, MerchantScreenHandler handler) {
        int fallback = -1;
        String wantItem = AutoTradeConfig.normalize(AutoTradeConfig.targetItem);
        String wantEnch = AutoTradeConfig.normalize(AutoTradeConfig.targetEnchant);
        for (int i = 0; i < offers.size(); i++) {
            ItemStack sell = offers.get(i).getSellItem();
            if (!Registries.ITEM.getId(sell.getItem()).toString().equals(wantItem)) continue;
            if (!wantEnch.isEmpty() && !hasEnchant(sell, wantEnch, AutoTradeConfig.minLevel)) continue;
            TradeOffer o = offers.get(i);
            if (fallback < 0) fallback = i;
            if (!o.isDisabled() && hasEnough(handler, o.getDisplayedFirstBuyItem())
                    && hasEnough(handler, o.getDisplayedSecondBuyItem())) return i;
        }
        return fallback;
    }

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
