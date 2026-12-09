package com.lion.sherdstories.mixin;

import com.lion.sherdstories.story.SherdFind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Tags a freshly brushed sherd with the structure it was dug out of.
@Mixin(BrushableBlockEntity.class)
public abstract class BrushableBlockEntityMixin {

    @Inject(method = "unpackLootTable", at = @At("RETURN"))
    private void sherdstories$tagFind(ServerLevel world, LivingEntity brusher, ItemInstance brush, CallbackInfo ci) {
        BrushableBlockEntity self = (BrushableBlockEntity) (Object) this;
        ItemStack item = self.getItem();

        if (item.isEmpty() || !item.is(ItemTags.DECORATED_POT_SHERDS) || SherdFind.read(item) != null) {
            return;
        }

        SherdFind.tag(item, world, self.getBlockPos());
    }
}
