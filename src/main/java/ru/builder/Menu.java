package ru.builder;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

class Menu extends GenericContainerScreenHandler {
    private static final Item[] ICONS = {Items.OAK_PLANKS, Items.STONE_BRICKS, Items.BRICKS, Items.LEAD,
            Items.OAK_FENCE, Items.SHIELD, Items.IRON_SWORD, Items.IRON_PICKAXE, Items.ARMOR_STAND};
    private static final String[] NAMES = {"Маленький дом", "Бункер", "Большой дом", "Следуй за мной",
            "Оставайся тут", "Охраняй точку", "Защищай меня", "Сходить в шахту", "Снять броню"};
    private final VillagerEntity v;

    private Menu(int id, PlayerInventory inv, SimpleInventory box, VillagerEntity v) {
        super(ScreenHandlerType.GENERIC_9X1, id, inv, box, 1);
        this.v = v;
    }

    static void open(ServerPlayerEntity p, VillagerEntity v) {
        SimpleInventory box = new SimpleInventory(9);
        for (int i = 0; i < 9; i++) {
            ItemStack s = new ItemStack(ICONS[i]);
            s.set(DataComponentTypes.CUSTOM_NAME, Text.literal(NAMES[i]));
            box.setStack(i, s);
        }
        p.openHandledScreen(new SimpleNamedScreenHandlerFactory(
                (id, inv, pl) -> new Menu(id, inv, box, v), Text.literal("Строитель")));
    }

    @Override
    public void onSlotClick(int slot, int button, SlotActionType type, PlayerEntity player) {
        // super не вызывается, поэтому кнопки нельзя забрать из меню
        if (slot < 0 || slot >= 9 || !(player instanceof ServerPlayerEntity p) || !v.isAlive()) {
            syncState();
            return;
        }
        switch (slot) {
            case 0, 1, 2 -> Builder.start(p, v, slot);
            case 3 -> mode("FOLLOW");
            case 4 -> mode("STAY");
            case 5 -> {
                BuilderMod.setTag(v, "bv_point:", v.getX() + "," + v.getY() + "," + v.getZ());
                mode("GUARD");
            }
            case 6 -> mode("PROTECT");
            case 7 -> mode("MINE");
            default -> {
                for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    BuilderMod.give(p, v.getEquippedStack(s).copy());
                    v.equipStack(s, ItemStack.EMPTY);
                }
            }
        }
        p.sendMessage(Text.literal("Строитель: " + NAMES[slot]), true);
        p.closeHandledScreen();
    }

    private void mode(String m) {
        BuilderMod.setTag(v, "bv_mode:", m);
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return v.isAlive() && player.squaredDistanceTo(v) < 64;
    }
}
