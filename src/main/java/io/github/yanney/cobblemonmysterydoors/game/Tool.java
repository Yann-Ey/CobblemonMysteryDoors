package io.github.yanney.cobblemonmysterydoors.game;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Objets de jeu : la clé pour choisir une porte, les bonus (pour soi), les malus (contre l'autre) et le bouton « prêt ». */
public enum Tool {
    KEY(Items.TRIAL_KEY),
    SECOND_CLUE(Items.SPYGLASS),
    SCENT(Items.BONE),
    SECOND_CHANCE(Items.TOTEM_OF_UNDYING),
    SWAP(Items.ENDER_PEARL),
    LOCK(Items.IRON_BARS),
    HURRY(Items.CLOCK),
    READY(Items.EMERALD);

    static final List<Tool> BONUSES = List.of(SECOND_CLUE, SCENT, SECOND_CHANCE);
    static final List<Tool> MALUSES = List.of(SWAP, LOCK, HURRY);
    private static final String TAG = "mysterydoors_tool";

    private final Item item;

    Tool(Item item) {
        this.item = item;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component title() {
        return Say.t("tool." + id());
    }

    ChatFormatting color() {
        return BONUSES.contains(this) ? ChatFormatting.GREEN : MALUSES.contains(this) ? ChatFormatting.RED : ChatFormatting.GOLD;
    }

    Item item() {
        return item;
    }

    private ItemStack stack() {
        ItemStack s = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, name());
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        s.set(DataComponents.ITEM_NAME, title().copy().withStyle(color()));
        s.set(DataComponents.LORE, new ItemLore(List.of(Say.t("tool." + id() + ".desc").copy().withStyle(ChatFormatting.GRAY))));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, BONUSES.contains(this) || MALUSES.contains(this));
        return s;
    }

    /** L'outil que représente cet objet, ou null pour un objet normal. */
    public static Tool of(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(TAG)) return null;
        try {
            return valueOf(data.copyTag().getString(TAG));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Laisse au joueur exactement ces outils (ceux qu'il a jetés reviennent, ceux déjà utilisés partent). */
    static void give(ServerPlayer p, Set<Tool> tools) {
        for (Tool t : values()) {
            boolean kept = false;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                if (of(p.getInventory().getItem(i)) != t) continue;
                if (kept || !tools.contains(t)) p.getInventory().setItem(i, ItemStack.EMPTY);
                else kept = true;
            }
            if (tools.contains(t) && !kept) p.getInventory().add(t.stack());
        }
        p.inventoryMenu.broadcastChanges();
    }
}
