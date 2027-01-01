package ru.builder;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import java.util.List;
import java.util.UUID;

class Brain {
    static void tick(ServerWorld w, VillagerEntity v) {
        if (!v.isAlive() || Builder.JOBS.containsKey(v.getUuid())) return;
        if (v.age % 100 == 0) v.heal(1);
        String owner = BuilderMod.tag(v, "bv_owner:");
        String mode = BuilderMod.tag(v, "bv_mode:");
        if (owner == null || mode == null || mode.equals("STAY")) return;
        PlayerEntity p = w.getPlayerByUuid(UUID.fromString(owner));

        if (mode.equals("GUARD")) {
            String[] c = BuilderMod.tag(v, "bv_point:").split(",");
            Vec3d point = new Vec3d(Double.parseDouble(c[0]), Double.parseDouble(c[1]), Double.parseDouble(c[2]));
            if (!fight(w, v, point)) move(v, point, 0);
            return;
        }
        if (p == null) return;
        Vec3d home = new Vec3d(p.getX(), p.getY(), p.getZ());
        if (v.squaredDistanceTo(p) > 24 * 24) {
            v.requestTeleport(home.x, home.y, home.z);
            return;
        }
        if (mode.equals("PROTECT") && fight(w, v, home)) return;
        if (mode.equals("MINE") && mine(w, v, p)) return;
        move(v, home, 2.5);
    }

    private static boolean fight(ServerWorld w, VillagerEntity v, Vec3d center) {
        List<HostileEntity> mobs = w.getEntitiesByClass(HostileEntity.class,
                v.getBoundingBox().expand(12), m -> m.isAlive()
                        && m.squaredDistanceTo(center.x, center.y, center.z) < 100);
        if (mobs.isEmpty()) return false;
        HostileEntity m = mobs.get(0);
        move(v, new Vec3d(m.getX(), m.getY(), m.getZ()), 1.8);
        if (v.squaredDistanceTo(m) < 6 && v.age % 15 == 0) {
            v.swingHand(Hand.MAIN_HAND);
            m.damage(w, w.getDamageSources().mobAttack(v), 7);
        }
        return true;
    }

    private static boolean mine(ServerWorld w, VillagerEntity v, PlayerEntity p) {
        BlockPos best = null;
        for (BlockPos pos : BlockPos.iterateOutwards(p.getBlockPos(), 8, 5, 8)) {
            if (isOre(w.getBlockState(pos))) {
                best = pos.toImmutable();
                break;
            }
        }
        if (best == null) return false;
        Vec3d t = Vec3d.ofBottomCenter(best);
        move(v, t, 1.5);
        if (v.squaredDistanceTo(t.x, t.y, t.z) < 5 && v.age % 20 == 0) {
            v.swingHand(Hand.MAIN_HAND);
            List<ItemStack> drops = Block.getDroppedStacks(w.getBlockState(best), w, best, null, v,
                    new ItemStack(Items.DIAMOND_PICKAXE));
            w.breakBlock(best, false);
            drops.forEach(s -> BuilderMod.give(p, s));
        }
        return true;
    }

    private static boolean isOre(BlockState s) {
        return s.isIn(BlockTags.COAL_ORES) || s.isIn(BlockTags.IRON_ORES) || s.isIn(BlockTags.GOLD_ORES)
                || s.isIn(BlockTags.COPPER_ORES) || s.isIn(BlockTags.DIAMOND_ORES)
                || s.isIn(BlockTags.EMERALD_ORES) || s.isIn(BlockTags.LAPIS_ORES)
                || s.isIn(BlockTags.REDSTONE_ORES) || s.isOf(Blocks.ANCIENT_DEBRIS);
    }

    private static void move(VillagerEntity v, Vec3d target, double stop) {
        Vec3d d = target.subtract(v.getX(), v.getY(), v.getZ());
        double len = d.length();
        if (len <= stop || len < 0.05) return;
        double step = Math.min(0.28, len);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        v.setYaw(yaw);
        v.setHeadYaw(yaw);
        v.setBodyYaw(yaw);
        v.requestTeleport(v.getX() + d.x / len * step, v.getY() + d.y / len * step, v.getZ() + d.z / len * step);
    }
}
