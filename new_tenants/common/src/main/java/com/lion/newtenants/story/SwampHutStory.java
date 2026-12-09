package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.site.SiteState;
import com.lion.newtenants.site.Variant;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeveledCauldronBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WitchEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.CatVariant;
import net.minecraft.entity.passive.CatVariants;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructurePieceType;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.village.VillagerProfession;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

final class SwampHutStory implements TenantStory {
    private static final int NEAR_TRIES = 16;
    private static final int WITCH_LOCAL_X = 2;
    private static final int WITCH_LOCAL_Y = 2;
    private static final int WITCH_LOCAL_Z = 5;
    private static final long DAY_TICKS = 24000L;
    private static final long DAWN_WINDOW = 2000L;
    private static final int FULL_CAULDRON = 3;
    private static final int FLOOR_LOCAL_Y = 2;
    private static final List<RegistryKey<CatVariant>> FRIENDLY_CATS = List.of(
            CatVariants.TABBY,
            CatVariants.RED,
            CatVariants.SIAMESE,
            CatVariants.BRITISH_SHORTHAIR,
            CatVariants.CALICO,
            CatVariants.PERSIAN,
            CatVariants.RAGDOLL,
            CatVariants.WHITE,
            CatVariants.JELLIE
    );

    @Override
    public String id() {
        return "swamp_hut";
    }

    @Override
    public int lightCount() {
        return 1;
    }

    @Override
    public boolean keepsWitchesOut(Variant variant) {
        return variant == Variant.FRIENDLY;
    }

    /// The room floor covers local cells (2, 3) to (4, 6) of the hut piece.
    @Override
    public BlockBox spotBox(Site site) {
        StructurePiece hut = hutPiece(site);

        if (hut == null) {
            return site.box();
        }

        return BlockBox.create(
                StructurePieces.local(hut, 2, FLOOR_LOCAL_Y, 3),
                StructurePieces.local(hut, 4, FLOOR_LOCAL_Y, 6)
        );
    }

    @Override
    public List<MobEntity> spawnHostile(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        Text name = Text.translatableWithFallback("new_tenants.name.mire", "%s of the Mire", site.name());
        WitchEntity witch = loadedWitches(site).stream()
                .findFirst()
                .orElse(null);

        if (witch != null) {
            TenantFactory.adopt(site, witch, name);
            tenants.add(witch);
        } else {
            TenantFactory.spawnInto(tenants, site, TenantFactory.create(site, EntityType.WITCH, witchSpot(site), name));
        }

        if (!tenants.isEmpty()) {
            keepCat(site, record, CatVariants.ALL_BLACK);
        }

        return tenants;
    }

    @Override
    public List<MobEntity> spawnFriendly(Site site, SiteRecord record) {
        List<MobEntity> tenants = new ArrayList<>();
        BlockPos spot = witchSpot(site);

        if (spot == null) {
            return tenants;
        }

        TenantFactory.spawnInto(
                tenants,
                site,
                TenantFactory.createVillager(site, spot, VillagerProfession.CLERIC, 3, Text.literal(site.name()))
        );

        if (!tenants.isEmpty()) {
            loadedWitches(site).forEach(WitchEntity::discard);
            keepCat(site, record, FRIENDLY_CATS.get((int) Math.floorMod(site.key(), (long) FRIENDLY_CATS.size())));
        }

        return tenants;
    }

    private static void keepCat(Site site, SiteRecord record, RegistryKey<CatVariant> variant) {
        RegistryEntry<CatVariant> coat = site.world().getRegistryManager().getOrThrow(RegistryKeys.CAT_VARIANT).getOptional(variant).orElse(null);

        if (coat == null) {
            return;
        }

        StructurePiece hut = hutPiece(site);
        BlockBox hutBox = hut == null ? site.box() : hut.getBoundingBox();
        List<CatEntity> cats = site.world().getEntitiesByClass(
                CatEntity.class,
                Box.from(hutBox),
                cat -> cat.isAlive() && !cat.isTamed() && isInStructure(site, cat.getBlockPos())
        );

        if (!cats.isEmpty()) {
            for (CatEntity cat : cats) {
                cat.setComponent(DataComponentTypes.CAT_VARIANT, coat);
                record.addCompanion(cat.getUuid());
            }
            return;
        }

        BlockPos witch = witchSpot(site);
        BlockPos spot = witch == null ? null : TenantSpots.near(site.world(), witch, NEAR_TRIES, pos -> !pos.equals(witch));
        CatEntity cat = TenantFactory.create(site, EntityType.CAT, spot, null);

        if (cat != null) {
            cat.setComponent(DataComponentTypes.CAT_VARIANT, coat);
            site.world().spawnEntityAndPassengers(cat);
            record.addCompanion(cat.getUuid());
        }
    }

    @Override
    public void maintainHostile(Site site, SiteRecord record, SiteState state) {
        ServerWorld world = site.world();
        long timeOfDay = world.getTimeOfDay();
        long day = timeOfDay / DAY_TICKS;

        if (timeOfDay % DAY_TICKS >= DAWN_WINDOW || record.lastDawn == day) {
            return;
        }

        record.lastDawn = day;
        state.markDirty();
        BlockState filled = Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL, FULL_CAULDRON);
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.stream(site.box())::iterator) {
            BlockState current = world.getBlockState(pos);

            if (current.isOf(Blocks.CAULDRON) || current.isOf(Blocks.WATER_CAULDRON)) {
                world.setBlockState(pos, filled, Block.NOTIFY_ALL);
            }
        }
    }

    /// Vanilla places the hut witch at local cell (2, 2, 5) of the hut piece.
    @Nullable
    private static BlockPos witchSpot(Site site) {
        StructurePiece hut = hutPiece(site);

        if (hut == null) {
            return null;
        }

        BlockPos cell = StructurePieces.local(hut, WITCH_LOCAL_X, WITCH_LOCAL_Y, WITCH_LOCAL_Z);
        BlockPos exact = TenantSpots.near(site.world(), cell, 0, pos -> true);
        return exact != null ? exact : TenantSpots.near(site.world(), cell, NEAR_TRIES, pos -> true);
    }

    @Nullable
    private static StructurePiece hutPiece(Site site) {
        return site.start().getChildren()
                .stream()
                .filter(piece -> piece.getType() == StructurePieceType.SWAMP_HUT)
                .findFirst()
                .orElse(null);
    }

    private static boolean isInStructure(Site site, BlockPos pos) {
        return site.world().getStructureAccessor().structureContains(pos, site.start());
    }

    private static List<WitchEntity> loadedWitches(Site site) {
        return site.world().getEntitiesByClass(
                WitchEntity.class,
                Box.from(site.bounds()),
                witch -> witch.isAlive()
                        && !witch.getCommandTags().contains(TenantFactory.TAG)
                        && isInStructure(site, witch.getBlockPos())
        );
    }
}
