package ru.builder;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class BuilderMod implements ModInitializer {
    static final String TAG = "bv_builder";
    private static final Map<UUID, Long> LAST_USE = new HashMap<>();

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) ->
            dispatcher.register(CommandManager.literal("builder").executes(ctx -> {
                ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                ServerWorld w = ctx.getSource().getWorld();
                VillagerEntity v = new VillagerEntity(EntityType.VILLAGER, w);
                v.refreshPositionAndAngles(p.getX() + 1, p.getY(), p.getZ(), 0, 0);
                v.setCustomName(Text.literal("Строитель"));
                v.setCustomNameVisible(true);
                v.setPersistent();
                v.setAiDisabled(true);
                v.addCommandTag(TAG);
                v.addCommandTag("bv_owner:" + p.getUuidAsString());
                v.addCommandTag("bv_mode:FOLLOW");
                w.spawnEntity(v);
                return 1;
            })));

        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient() || !(entity instanceof VillagerEntity v) || !v.getCommandTags().contains(TAG)
                    || !(player instanceof ServerPlayerEntity p)) return ActionResult.PASS;
            if (hand != Hand.MAIN_HAND) return ActionResult.SUCCESS;
            if (!v.getCommandTags().contains("bv_owner:" + p.getUuidAsString())) {
                p.sendMessage(Text.literal("Это не твой строитель"), true);
                return ActionResult.SUCCESS;
            }
            long now = world.getTime();
            Long last = LAST_USE.put(v.getUuid(), now);
            if (last != null && now - last >= 0 && now - last < 5) return ActionResult.SUCCESS;
            ItemStack held = p.getStackInHand(hand);
            EquippableComponent eq = held.get(DataComponentTypes.EQUIPPABLE);
            if (eq != null && eq.slot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR) {
                EquipmentSlot slot = eq.slot();
                ItemStack old = v.getEquippedStack(slot).copy();
                v.equipStack(slot, held.copyWithCount(1));
                v.setEquipmentDropChance(slot, 2.0f);
                held.decrement(1);
                give(p, old);
                p.sendMessage(Text.literal("Броня надета"), true);
            } else {
                Menu.open(p, v);
            }
            return ActionResult.SUCCESS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerWorld w : server.getWorlds()) {
                for (VillagerEntity v : w.getEntitiesByType(EntityType.VILLAGER, e -> e.getCommandTags().contains(TAG))) {
                    Brain.tick(w, v);
                }
                Builder.tick(w);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { Builder.JOBS.clear(); LAST_USE.clear(); });
    }

    static void give(PlayerEntity p, ItemStack s) {
        if (!s.isEmpty()) p.getInventory().offerOrDrop(s);
    }

    static String tag(VillagerEntity v, String prefix) {
        for (String t : v.getCommandTags()) if (t.startsWith(prefix)) return t.substring(prefix.length());
        return null;
    }

    static void setTag(VillagerEntity v, String prefix, String value) {
        String old = tag(v, prefix);
        if (old != null) v.removeCommandTag(prefix + old);
        v.addCommandTag(prefix + value);
    }
}
