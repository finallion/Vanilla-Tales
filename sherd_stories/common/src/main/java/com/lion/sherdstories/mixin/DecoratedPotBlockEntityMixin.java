package com.lion.sherdstories.mixin;

import com.lion.sherdstories.access.SherdFindsAccess;
import com.lion.sherdstories.story.PotFinds;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Carries the pot's sherd finds through the block entity's own save and load.
@Mixin(DecoratedPotBlockEntity.class)
public abstract class DecoratedPotBlockEntityMixin implements SherdFindsAccess {
    @Unique
    private NbtList sherdstories$finds = PotFinds.empty();

    @Inject(method = "writeData", at = @At("TAIL"))
    private void sherdstories$writeFinds(WriteView view, CallbackInfo ci) {
        if (PotFinds.isAllEmpty(this.sherdstories$finds)) {
            return;
        }

        WriteView.ListAppender<NbtCompound> appender = view.getListAppender(PotFinds.NBT_KEY, NbtCompound.CODEC);
        for (int i = 0; i < this.sherdstories$finds.size(); i++) {
            appender.add(this.sherdstories$finds.getCompoundOrEmpty(i));
        }
    }

    @Inject(method = "readData", at = @At("TAIL"))
    private void sherdstories$readFinds(ReadView view, CallbackInfo ci) {
        NbtList list = new NbtList();
        for (NbtCompound find : view.getTypedListView(PotFinds.NBT_KEY, NbtCompound.CODEC)) {
            list.add(find);
        }
        this.sherdstories$finds = list.size() == 4 ? list : PotFinds.empty();
    }

    @Override
    public NbtList sherdstories$getFinds() {
        return this.sherdstories$finds;
    }
}
