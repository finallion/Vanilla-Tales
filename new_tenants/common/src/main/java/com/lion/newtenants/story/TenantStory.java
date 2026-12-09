package com.lion.newtenants.story;

import com.lion.newtenants.site.RoomLighting;
import com.lion.newtenants.site.Site;
import com.lion.newtenants.site.SiteRecord;
import com.lion.newtenants.site.SiteState;
import com.lion.newtenants.site.Variant;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePiece;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/// The first mob in each returned list is the leader.
public interface TenantStory {
    String id();

    List<MobEntity> spawnHostile(Site site, SiteRecord record);

    List<MobEntity> spawnFriendly(Site site, SiteRecord record);

    default int hostileCastSize(Site site) {
        return 1;
    }

    default List<MobEntity> spawnMissing(Site site, SiteRecord record, int missing) {
        return List.of();
    }

    default int lightCount() {
        return 0;
    }

    default boolean lightsInterior() {
        return false;
    }

    default boolean lightsByRoom() {
        return false;
    }

    /// One entry per structure piece, in the order of the pieces.
    default List<RoomLighting> roomLighting(Site site) {
        return List.of();
    }

    default Block lanternPost() {
        return Blocks.DARK_OAK_FENCE;
    }

    default BlockBox spotBox(Site site) {
        return site.box();
    }

    default List<BlockBox> lightBoxes(Site site) {
        return List.of(spotBox(site));
    }

    default BlockPos home(Site site, MobEntity mob) {
        return site.anchor();
    }

    default boolean keepsWitchesOut(Variant variant) {
        return false;
    }

    /// Runs on each check of a hostile site, also after the tenants are gone.
    default void maintainHostile(Site site, SiteRecord record, SiteState state) {}

    /// Runs on each check of a friendly site, also after the leader is gone.
    default void maintainFriendly(Site site, SiteRecord record, SiteState state) {}

    default void furnish(Site site, SiteRecord record) {}

    default Variant adjustVariant(ServerWorld world, StructureStart start, Variant rolled) {
        return rolled;
    }

    @Nullable
    default BlockBox focus(ServerWorld world, StructureStart start, Variant variant) {
        return null;
    }

    default boolean earnsFriendlyAdvancement(PlayerEntity player) {
        return true;
    }

    default boolean isResolvedExternally(Site site) {
        return false;
    }

    default BlockPos anchor(Site site) {
        return site.start().getChildren()
                .stream()
                .map(StructurePiece::getBoundingBox)
                .max(Comparator.comparingInt(BlockBox::getMaxY))
                .orElse(site.box())
                .getCenter();
    }
}
