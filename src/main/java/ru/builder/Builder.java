package ru.builder;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

class Builder {
    record Put(BlockPos pos, BlockState state) {}
    record Job(ServerWorld world, ArrayDeque<Put> queue) {}
    static final Map<UUID, Job> JOBS = new HashMap<>();

    static void start(ServerPlayerEntity p, VillagerEntity v, int type) {
        if (JOBS.containsKey(v.getUuid())) {
            p.sendMessage(Text.literal("Я ещё строю!"), false);
            return;
        }
        ServerWorld w = (ServerWorld) v.getEntityWorld();
        Plan plan = new Plan(p.getBlockPos(), p.getHorizontalFacing());
        if (type == 0) plan.house(7, 7, 1, Blocks.OAK_PLANKS);
        else if (type == 2) plan.house(13, 11, 2, Blocks.SPRUCE_PLANKS);
        else plan.bunker();
        JOBS.put(v.getUuid(), new Job(w, plan.queue));
    }

    static void tick(ServerWorld w) {
        JOBS.values().removeIf(job -> {
            if (job.world != w) return false;
            for (int i = 0; i < 12 && !job.queue.isEmpty(); i++) {
                Put put = job.queue.poll();
                BlockState old = w.getBlockState(put.pos);
                if (w.getBlockEntity(put.pos) == null && !old.isOf(Blocks.BEDROCK)) {
                    w.setBlockState(put.pos, put.state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                }
            }
            return job.queue.isEmpty();
        });
    }

    static class Plan {
        final ArrayDeque<Put> queue = new ArrayDeque<>();
        private final BlockPos base;
        private final Direction front, right;

        Plan(BlockPos player, Direction facing) {
            front = facing;
            right = facing.rotateYClockwise();
            base = player.offset(facing, 3);
        }

        private void set(int x, int y, int z, BlockState s) {
            queue.add(new Put(base.offset(front, z).offset(right, x).up(y), s));
        }

        private void set(int x, int y, int z, Block b) {
            set(x, y, z, b.getDefaultState());
        }

        void house(int width, int depth, int floors, Block wall) {
            int half = width / 2, top = floors * 4;
            for (int y = -1; y <= top; y++)
                for (int x = -half; x <= half; x++)
                    for (int z = 0; z < depth; z++) {
                        boolean edgeX = Math.abs(x) == half, edgeZ = z == 0 || z == depth - 1;
                        Block b = Blocks.AIR;
                        if (y == -1) b = Blocks.COBBLESTONE;
                        else if (y == top) b = Blocks.DARK_OAK_PLANKS;
                        else if (edgeX && edgeZ) b = Blocks.OAK_LOG;
                        else if (edgeX || edgeZ) b = y % 4 == 1 && (x + z) % 2 == 0 ? Blocks.GLASS : wall;
                        else if (y % 4 == 3) b = Blocks.OAK_PLANKS;
                        set(x, y, z, b);
                    }
            BlockState door = Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.FACING, front);
            set(0, 0, 0, door);
            set(0, 1, 0, door.with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            set(-half + 1, 0, depth - 2, Blocks.CRAFTING_TABLE);
            set(-half + 2, 0, depth - 2, Blocks.FURNACE);
            set(half - 1, 0, depth - 2, Blocks.CHEST);
            for (int f = 0; f < floors; f++) set(0, f * 4, depth - 2, Blocks.LANTERN);
            if (floors == 2) {
                // лестница на второй этаж с опорой
                BlockState ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, right);
                for (int y = 0; y <= 3; y++) {
                    set(-half + 1, y, 2, Blocks.OAK_LOG);
                    set(-half + 2, y, 2, ladder);
                }
                set(-half + 1, 3, 2, Blocks.OAK_LOG);
            }
        }

        void bunker() {
            for (int y = -6; y <= -2; y++)
                for (int x = -4; x <= 4; x++)
                    for (int z = 0; z <= 8; z++) {
                        boolean shell = y == -6 || y == -2 || Math.abs(x) == 4 || z == 0 || z == 8;
                        set(x, y, z, shell ? Blocks.STONE_BRICKS : Blocks.AIR);
                    }
            for (int y = -5; y <= 0; y++) set(0, y, 1, Blocks.STONE_BRICKS);
            BlockState ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, front);
            for (int y = -5; y <= 0; y++) set(0, y, 2, ladder);
            set(-3, -5, 7, Blocks.CRAFTING_TABLE);
            set(-2, -5, 7, Blocks.FURNACE);
            set(3, -5, 7, Blocks.CHEST);
            set(-3, -5, 1, Blocks.LANTERN);
            set(3, -5, 1, Blocks.LANTERN);
            set(0, -5, 7, Blocks.LANTERN);
        }
    }
}
