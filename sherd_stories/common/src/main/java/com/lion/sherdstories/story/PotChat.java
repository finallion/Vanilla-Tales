package com.lion.sherdstories.story;

import com.lion.sherdstories.access.SherdFindsAccess;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/// Sends a right-clicked pot's title and find directions to the player who asked.
public final class PotChat {
    private static final String FIND_LINE_KEY = "sherd_stories.chat.find_line";
    private static final String FIND_LINE_FALLBACK = "%1$s, %2$s %3$s";

    private PotChat() {}

    public static boolean sendStory(ServerPlayerEntity player, DecoratedPotBlockEntity pot) {
        NbtList finds = ((SherdFindsAccess) pot).sherdstories$getFinds();
        Text title = StoryTitle.build(pot.getSherds());

        List<Text> lines = new ArrayList<>();

        if (title != null) {
            lines.add(title);
        }

        Identifier dimension = player.getEntityWorld().getRegistryKey().getValue();
        for (int i = 0; i < finds.size(); i++) {
            NbtCompound find = finds.getCompoundOrEmpty(i);

            if (!SherdFind.isValid(find) || !SherdFind.inDimension(find, dimension)) {
                continue;
            }

            lines.add(findLine(player, find));
        }

        if (lines.isEmpty()) {
            return false;
        }

        for (Text line : lines) {
            player.sendMessage(line, false);
        }
        return true;
    }

    private static Text findLine(ServerPlayerEntity player, NbtCompound find) {
        BlockPos pos = SherdFind.pos(find);
        double dx = pos.getX() - player.getX();
        double dz = pos.getZ() - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        Text name = StructureTitles.of(SherdFind.structureId(find));
        String distanceText = CompassDirection.distance(distance);
        Text bearing = CompassDirection.bearing(dx, dz);
        return Text.translatableWithFallback(FIND_LINE_KEY, FIND_LINE_FALLBACK, name, distanceText, bearing);
    }
}
