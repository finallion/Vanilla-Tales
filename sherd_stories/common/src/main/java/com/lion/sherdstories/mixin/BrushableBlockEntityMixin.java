package com.lion.sherdstories.mixin;

import com.lion.sherdstories.story.SherdFind;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Tags a freshly brushed sherd with the structure it was dug out of.
@Mixin(BrushableBlockEntity.class)
public abstract class BrushableBlockEntityMixin {

    @Inject(method = "generateItem", at = @At("RETURN"))
    private void sherdstories$tagFind(ServerWorld world, LivingEntity brusher, ItemStack brush, CallbackInfo ci) {
        BrushableBlockEntity self = (BrushableBlockEntity) (Object) this;
        ItemStack item = self.getItem();

        if (item.isEmpty() || !item.isIn(ItemTags.DECORATED_POT_SHERDS) || SherdFind.read(item) != null) {
            return;
        }

        SherdFind.tag(item, world, self.getPos());
    }
}
