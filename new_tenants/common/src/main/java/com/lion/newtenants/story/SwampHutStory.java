package com.lion.newtenants.story;

import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.site.SiteState;
import com.lion.newtenants.site.Variant;
import com.lion.newtenants.tenant.TenantFactory;
import com.lion.newtenants.tenant.TenantSpots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.CatVariant;
import net.minecraft.world.entity.animal.feline.CatVariants;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.phys.AABB;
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
    private static final List<ResourceKey<CatVariant>> FRIENDLY_CATS = List.of(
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
    public BoundingBox spotBox(Site site) {
        StructurePiece hut = hutPiece(site);

        if (hut == null) {
            return site.box();
        }

        return BoundingBox.fromCorners(
                StructurePieces.local(hut, 2, FLOOR_LOCAL_Y, 3),
                StructurePieces.local(hut, 4, FLOOR_LOCAL_Y, 6)
        );
    }

    @Override
    public List<Mob> spawnHostile(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        Component name = Component.translatableWithFallback("new_tenants.name.mire", "%s of the Mire", site.name());
        Witch witch = loadedWitches(site).stream()
                .findFirst()
                .orElse(null);

        if (witch != null) {
            TenantFactory.adopt(site, witch, name);
            tenants.add(witch);
        } else {
            TenantFactory.spawnInto(tenants, site, TenantFactory.create(site, EntityTypes.WITCH, witchSpot(site), name));
        }

        if (!tenants.isEmpty()) {
            keepCat(site, record, CatVariants.ALL_BLACK);
        }

        return tenants;
    }

    @Override
    public List<Mob> spawnFriendly(Site site, SiteRecord record) {
        List<Mob> tenants = new ArrayList<>();
        BlockPos spot = witchSpot(site);

        if (spot == null) {
            return tenants;
        }

        TenantFactory.spawnInto(
                tenants,
                site,
                TenantFactory.createVillager(site, spot, VillagerProfession.CLERIC, 3, Component.literal(site.name()))
        );

        if (!tenants.isEmpty()) {
            loadedWitches(site).forEach(Witch::discard);
            keepCat(site, record, FRIENDLY_CATS.get((int) Math.floorMod(site.key(), (long) FRIENDLY_CATS.size())));
        }

        return tenants;
    }

    private static void keepCat(Site site, SiteRecord record, ResourceKey<CatVariant> variant) {
        Holder<CatVariant> coat = site.world().registryAccess().lookupOrThrow(Registries.CAT_VARIANT).get(variant).orElse(null);

        if (coat == null) {
            return;
        }

        StructurePiece hut = hutPiece(site);
        BoundingBox hutBox = hut == null ? site.box() : hut.getBoundingBox();
        List<Cat> cats = site.world().getEntitiesOfClass(
                Cat.class,
                AABB.of(hutBox),
                cat -> cat.isAlive() && !cat.isTame() && isInStructure(site, cat.blockPosition())
        );

        if (!cats.isEmpty()) {
            for (Cat cat : cats) {
                cat.setComponent(DataComponents.CAT_VARIANT, coat);
                record.addCompanion(cat.getUUID());
            }
            return;
        }

        BlockPos witch = witchSpot(site);
        BlockPos spot = witch == null ? null : TenantSpots.near(site.world(), witch, NEAR_TRIES, pos -> !pos.equals(witch));
        Cat cat = TenantFactory.create(site, EntityTypes.CAT, spot, null);

        if (cat != null) {
            cat.setComponent(DataComponents.CAT_VARIANT, coat);
            site.world().addFreshEntityWithPassengers(cat);
            record.addCompanion(cat.getUUID());
        }
    }

    @Override
    public void maintainHostile(Site site, SiteRecord record, SiteState state) {
        ServerLevel world = site.world();
        long timeOfDay = world.getDefaultClockTime();
        long day = timeOfDay / DAY_TICKS;

        if (timeOfDay % DAY_TICKS >= DAWN_WINDOW || record.lastDawn == day) {
            return;
        }

        record.lastDawn = day;
        state.setDirty();
        BlockState filled = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, FULL_CAULDRON);
        for (BlockPos pos : (Iterable<BlockPos>) BlockPos.betweenClosedStream(site.box())::iterator) {
            BlockState current = world.getBlockState(pos);

            if (current.is(Blocks.CAULDRON) || current.is(Blocks.WATER_CAULDRON)) {
                world.setBlock(pos, filled, Block.UPDATE_ALL);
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
        return site.start().getPieces()
                .stream()
                .filter(piece -> piece.getType() == StructurePieceType.SWAMPLAND_HUT)
                .findFirst()
                .orElse(null);
    }

    private static boolean isInStructure(Site site, BlockPos pos) {
        return site.world().structureManager().structureHasPieceAt(pos, site.start());
    }

    private static List<Witch> loadedWitches(Site site) {
        return site.world().getEntitiesOfClass(
                Witch.class,
                AABB.of(site.bounds()),
                witch -> witch.isAlive()
                        && !witch.entityTags().contains(TenantFactory.TAG)
                        && isInStructure(site, witch.blockPosition())
        );
    }
}
