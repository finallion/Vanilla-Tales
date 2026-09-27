package com.lion.sherdstories.mixin;

import com.lion.sherdstories.access.SherdFindsAccess;
import com.lion.sherdstories.story.PotFinds;
import net.minecraft.block.entity.DecoratedPotBlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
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

    @Inject(method = "writeNbt", at = @At("TAIL"))
    private void sherdstories$writeFinds(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup, CallbackInfo ci) {
        PotFinds.write(nbt, this.sherdstories$finds);
    }

    @Inject(method = "readNbt", at = @At("TAIL"))
    private void sherdstories$readFinds(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup, CallbackInfo ci) {
        this.sherdstories$finds = PotFinds.read(nbt);
    }

    @Override
    public NbtList sherdstories$getFinds() {
        return this.sherdstories$finds;
    }
}
