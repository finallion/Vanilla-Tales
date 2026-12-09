package com.lion.newtenants.site;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Clearable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/// Keeps the first state of each changed block, so a reset restores it.
/// Both directions skip drops and neighbour shape updates and empty containers first.
public final class BlockJournal {
    public static final String DECOR_TAG = "new_tenants_decor";
    public static final int SILENT = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;

    private final List<Entry> entries = new ArrayList<>();
    private final Set<Long> known = new HashSet<>();

    public boolean contains(BlockPos pos) {
        return known.contains(pos.asLong());
    }

    public List<BlockPos> changedPositions(ServerWorld world) {
        return entries.stream()
                .filter(entry -> world.isChunkLoaded(entry.pos()) && world.getBlockState(entry.pos()) != entry.state())
                .map(Entry::pos)
                .toList();
    }

    public void set(ServerWorld world, BlockPos pos, BlockState state) {
        BlockState original = world.getBlockState(pos);
        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (known.add(pos.asLong())) {
            NbtCompound data = blockEntity == null ? null : blockEntity.createNbtWithIdentifyingData(world.getRegistryManager());
            entries.add(new Entry(pos.toImmutable(), original, data));
        }

        empty(blockEntity);
        world.setBlockState(pos, state, SILENT);
    }

    public void restore(ServerWorld world) {
        // Lava that comes back next to placed water turns into obsidian, so the fluids go first.
        for (Entry entry : entries) {
            if (world.isChunkLoaded(entry.pos()) && !world.getFluidState(entry.pos()).isEmpty()) {
                empty(world.getBlockEntity(entry.pos()));
                world.setBlockState(entry.pos(), Blocks.AIR.getDefaultState(), SILENT);
            }
        }

        for (int i = entries.size() - 1; i >= 0; i--) {
            Entry entry = entries.get(i);

            if (!world.isChunkLoaded(entry.pos())) {
                continue;
            }

            empty(world.getBlockEntity(entry.pos()));
            world.setBlockState(entry.pos(), entry.state(), SILENT);

            if (entry.blockEntity() != null) {
                BlockEntity blockEntity = world.getBlockEntity(entry.pos());

                if (blockEntity != null) {
                    blockEntity.read(entry.blockEntity(), world.getRegistryManager());
                    blockEntity.markDirty();
                }
            }
        }
        entries.clear();
        known.clear();
    }

    /// A container drops its items when it goes, and an unopened loot container rolls its table first.
    private static void empty(@Nullable BlockEntity blockEntity) {
        if (blockEntity instanceof LootableContainerBlockEntity lootable) {
            lootable.setLootTable(null, 0L);
        }

        if (blockEntity instanceof Clearable clearable) {
            clearable.clear();
        }
    }

    public static void tagDecor(Entity entity) {
        entity.addCommandTag(DECOR_TAG);
    }

    public static void discardDecor(ServerWorld world, Box area) {
        world.getEntitiesByClass(Entity.class, area, entity -> entity.getCommandTags().contains(DECOR_TAG))
                .forEach(Entity::discard);
    }

    void writeNbt(NbtCompound nbt, String key) {
        if (entries.isEmpty()) {
            return;
        }

        NbtList list = new NbtList();
        for (Entry entry : entries) {
            NbtCompound compound = new NbtCompound();
            compound.putLong("Pos", entry.pos().asLong());
            compound.put("State", NbtHelper.fromBlockState(entry.state()));

            if (entry.blockEntity() != null) {
                compound.put("BlockEntity", entry.blockEntity());
            }

            list.add(compound);
        }
        nbt.put(key, list);
    }

    void readNbt(NbtCompound nbt, String key) {
        NbtList list = nbt.getList(key, NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            NbtCompound compound = list.getCompound(i);
            BlockPos pos = BlockPos.fromLong(compound.getLong("Pos"));
            BlockState state = NbtHelper.toBlockState(
                    Registries.BLOCK.getReadOnlyWrapper(),
                    compound.getCompound("State")
            );
            NbtCompound blockEntity = compound.contains("BlockEntity", NbtElement.COMPOUND_TYPE)
                    ? compound.getCompound("BlockEntity")
                    : null;

            if (known.add(pos.asLong())) {
                entries.add(new Entry(pos, state, blockEntity));
            }
        }
    }

    private record Entry(BlockPos pos, BlockState state, @Nullable NbtCompound blockEntity) {}
}
