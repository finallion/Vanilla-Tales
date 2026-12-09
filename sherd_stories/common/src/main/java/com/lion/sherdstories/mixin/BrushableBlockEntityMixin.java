package com.lion.sherdstories.mixin;

import com.lion.sherdstories.story.SherdFind;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Tags a freshly brushed sherd with the structure it was dug out of.
@Mixin(BrushableBlockEntity.class)
public abstract class BrushableBlockEntityMixin {

    @Inject(method = "generateItem", at = @At("RETURN"))
    private void sherdstories$tagFind(PlayerEntity player, CallbackInfo ci) {
        BrushableBlockEntity self = (BrushableBlockEntity) (Object) this;
        ItemStack item = self.getItem();

        if (item.isEmpty() || !item.isIn(ItemTags.DECORATED_POT_SHERDS) || SherdFind.read(item) != null) {
            return;
        }

        World world = self.getWorld();

        if (world instanceof ServerWorld serverWorld) {
            SherdFind.tag(item, serverWorld, self.getPos());
        }
    }
}
