package com.lion.sherdstories.mixin;

import com.lion.sherdstories.access.SherdFindsAccess;
import com.lion.sherdstories.story.PotFinds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Carries the pot's sherd finds through the block entity's own save and load.
@Mixin(DecoratedPotBlockEntity.class)
public abstract class DecoratedPotBlockEntityMixin implements SherdFindsAccess {
    @Unique
    private ListTag sherdstories$finds = PotFinds.empty();

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void sherdstories$writeFinds(ValueOutput view, CallbackInfo ci) {
        if (PotFinds.isAllEmpty(this.sherdstories$finds)) {
            return;
        }

        ValueOutput.TypedOutputList<CompoundTag> appender = view.list(PotFinds.NBT_KEY, CompoundTag.CODEC);
        for (int i = 0; i < this.sherdstories$finds.size(); i++) {
            appender.add(this.sherdstories$finds.getCompoundOrEmpty(i));
        }
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void sherdstories$readFinds(ValueInput view, CallbackInfo ci) {
        ListTag list = new ListTag();
        for (CompoundTag find : view.listOrEmpty(PotFinds.NBT_KEY, CompoundTag.CODEC)) {
            list.add(find);
        }
        this.sherdstories$finds = list.size() == 4 ? list : PotFinds.empty();
    }

    @Override
    public ListTag sherdstories$getFinds() {
        return this.sherdstories$finds;
    }
}
