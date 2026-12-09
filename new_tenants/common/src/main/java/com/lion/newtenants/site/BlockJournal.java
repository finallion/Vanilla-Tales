package com.lion.newtenants.site;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/// Keeps the first state of each changed block, so a reset restores it.
/// Both directions skip drops and neighbour shape updates and empty containers first.
public final class BlockJournal {
    public static final String DECOR_TAG = "new_tenants_decor";
    public static final int SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private final List<Entry> entries = new ArrayList<>();
    private final Set<Long> known = new HashSet<>();

    public boolean contains(BlockPos pos) {
        return known.contains(pos.asLong());
    }

    public List<BlockPos> changedPositions(ServerLevel world) {
        return entries.stream()
                .filter(entry -> world.hasChunkAt(entry.pos()) && world.getBlockState(entry.pos()) != entry.state())
                .map(Entry::pos)
                .toList();
    }

    public void set(ServerLevel world, BlockPos pos, BlockState state) {
        BlockState original = world.getBlockState(pos);
        BlockEntity blockEntity = world.getBlockEntity(pos);

        if (known.add(pos.asLong())) {
            CompoundTag data = blockEntity == null ? null : blockEntity.saveWithFullMetadata(world.registryAccess());
            entries.add(new Entry(pos.immutable(), original, data));
        }

        empty(blockEntity);
        world.setBlock(pos, state, SILENT);
    }

    public void restore(ServerLevel world) {
        // Lava that comes back next to placed water turns into obsidian, so the fluids go first.
        for (Entry entry : entries) {
            if (world.hasChunkAt(entry.pos()) && !world.getFluidState(entry.pos()).isEmpty()) {
                empty(world.getBlockEntity(entry.pos()));
                world.setBlock(entry.pos(), Blocks.AIR.defaultBlockState(), SILENT);
            }
        }

        for (int i = entries.size() - 1; i >= 0; i--) {
            Entry entry = entries.get(i);

            if (!world.hasChunkAt(entry.pos())) {
                continue;
            }

            empty(world.getBlockEntity(entry.pos()));
            world.setBlock(entry.pos(), entry.state(), SILENT);

            if (entry.blockEntity() != null) {
                BlockEntity blockEntity = world.getBlockEntity(entry.pos());

                if (blockEntity != null) {
                    blockEntity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, world.registryAccess(), entry.blockEntity()));
                    blockEntity.setChanged();
                }
            }
        }
        entries.clear();
        known.clear();
    }

    /// A container drops its items when it goes, and an unopened loot container rolls its table first.
    private static void empty(@Nullable BlockEntity blockEntity) {
        if (blockEntity instanceof RandomizableContainerBlockEntity lootable) {
            lootable.setLootTable(null, 0L);
        }

        if (blockEntity instanceof Clearable clearable) {
            clearable.clearContent();
        }
    }

    public static void tagDecor(Entity entity) {
        entity.addTag(DECOR_TAG);
    }

    public static void discardDecor(ServerLevel world, AABB area) {
        world.getEntitiesOfClass(Entity.class, area, entity -> entity.entityTags().contains(DECOR_TAG))
                .forEach(Entity::discard);
    }

    void writeNbt(CompoundTag nbt, String key) {
        if (entries.isEmpty()) {
            return;
        }

        ListTag list = new ListTag();
        for (Entry entry : entries) {
            CompoundTag compound = new CompoundTag();
            compound.putLong("Pos", entry.pos().asLong());
            compound.put("State", NbtUtils.writeBlockState(entry.state()));

            if (entry.blockEntity() != null) {
                compound.put("BlockEntity", entry.blockEntity());
            }

            list.add(compound);
        }
        nbt.put(key, list);
    }

    void readNbt(CompoundTag nbt, String key) {
        ListTag list = nbt.getListOrEmpty(key);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag compound = list.getCompoundOrEmpty(i);
            BlockPos pos = BlockPos.of(compound.getLongOr("Pos", 0L));
            BlockState state = NbtUtils.readBlockState(
                    BuiltInRegistries.BLOCK,
                    compound.getCompoundOrEmpty("State")
            );
            CompoundTag blockEntity = compound.getCompound("BlockEntity").orElse(null);

            if (known.add(pos.asLong())) {
                entries.add(new Entry(pos, state, blockEntity));
            }
        }
    }

    private record Entry(BlockPos pos, BlockState state, @Nullable CompoundTag blockEntity) {}
}
