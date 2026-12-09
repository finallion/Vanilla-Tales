package com.lion.sherdstories.story;

import com.lion.sherdstories.access.SherdFindsAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;

/// Sends a right-clicked pot's title and find directions to the player who asked.
public final class PotChat {
    private static final String FIND_LINE_KEY = "sherd_stories.chat.find_line";
    private static final String FIND_LINE_FALLBACK = "%1$s, %2$s %3$s";

    private PotChat() {}

    public static boolean sendStory(ServerPlayer player, DecoratedPotBlockEntity pot) {
        ListTag finds = ((SherdFindsAccess) pot).sherdstories$getFinds();
        Component title = StoryTitle.build(pot.getDecorations());

        List<Component> lines = new ArrayList<>();

        if (title != null) {
            lines.add(title);
        }

        Identifier dimension = player.level().dimension().identifier();
        for (int i = 0; i < finds.size(); i++) {
            CompoundTag find = finds.getCompoundOrEmpty(i);

            if (!SherdFind.isValid(find) || !SherdFind.inDimension(find, dimension)) {
                continue;
            }

            lines.add(findLine(player, find));
        }

        if (lines.isEmpty()) {
            return false;
        }

        for (Component line : lines) {
            player.sendSystemMessage(line);
        }
        return true;
    }

    private static Component findLine(ServerPlayer player, CompoundTag find) {
        BlockPos pos = SherdFind.pos(find);
        double dx = pos.getX() - player.getX();
        double dz = pos.getZ() - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        Component name = StructureTitles.of(SherdFind.structureId(find));
        String distanceText = CompassDirection.distance(distance);
        Component bearing = CompassDirection.bearing(dx, dz);
        return Component.translatableWithFallback(FIND_LINE_KEY, FIND_LINE_FALLBACK, name, distanceText, bearing);
    }
}
