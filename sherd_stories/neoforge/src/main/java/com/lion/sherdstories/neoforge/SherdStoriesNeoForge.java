package com.lion.sherdstories.neoforge;

import com.lion.sherdstories.SherdStories;
import com.lion.sherdstories.story.DecoratedPotInteraction;
import net.minecraft.util.ActionResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.fml.common.Mod;

@Mod(SherdStories.MOD_ID)
public class SherdStoriesNeoForge {
    public SherdStoriesNeoForge() {
        SherdStories.init();
        NeoForge.EVENT_BUS.addListener(this::onRightClickBlock);
    }

    private void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseBlock() == TriState.FALSE) {
            return;
        }

        ActionResult result = DecoratedPotInteraction.onUse(
                event.getEntity(),
                event.getLevel(),
                event.getHand(),
                event.getHitVec()
        );

        if (result == ActionResult.SUCCESS) {
            event.setCanceled(true);
            event.setCancellationResult(ActionResult.SUCCESS);
        }
    }
}