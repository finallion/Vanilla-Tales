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
    private PotChat() {}

    public static boolean sendStory(ServerPlayerEntity player, DecoratedPotBlockEntity pot) {
        NbtList finds = ((SherdFindsAccess) pot).sherdstories$getFinds();
        String title = StoryTitle.build(pot.getSherds());

        List<Text> lines = new ArrayList<>();
        if (title != null) lines.add(Text.literal(title));

        Identifier dimension = player.getWorld().getRegistryKey().getValue();
        for (int i = 0; i < finds.size(); i++) {
            NbtCompound find = finds.getCompound(i);
            if (!SherdFind.isValid(find) || !SherdFind.inDimension(find, dimension)) continue;
            lines.add(Text.literal(findLine(player, find)));
        }

        if (lines.isEmpty()) return false;
        for (Text line : lines) player.sendMessage(line, false);
        return true;
    }

    private static String findLine(ServerPlayerEntity player, NbtCompound find) {
        BlockPos pos = SherdFind.pos(find);
        double dx = pos.getX() - player.getX();
        double dz = pos.getZ() - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        String name = StoryDisplay.formatStructureName(SherdFind.structureId(find));
        return name + ", " + CompassDirection.distance(distance) + " " + CompassDirection.bearing(dx, dz);
    }
}
