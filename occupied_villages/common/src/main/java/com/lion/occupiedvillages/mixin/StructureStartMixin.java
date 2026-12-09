package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.StructureStartMark;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.math.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/// Carries the occupation roll with the chunk data, so it survives a world restart untouched.
@Mixin(StructureStart.class)
public abstract class StructureStartMixin implements StructureStartMark {
    @Unique
    private boolean occupiedVillages$marked;

    @Override
    public boolean occupiedVillages$isMarked() {
        return this.occupiedVillages$marked;
    }

    @Override
    public void occupiedVillages$setMarked(boolean marked) {
        this.occupiedVillages$marked = marked;
    }

    @Inject(method = "toNbt", at = @At("RETURN"))
    private void occupiedVillages$writeMark(StructureContext context, ChunkPos chunkPos, CallbackInfoReturnable<NbtCompound> cir) {
        StructureStart self = (StructureStart) (Object) this;

        if (self.hasChildren() && this.occupiedVillages$marked) {
            cir.getReturnValue().putBoolean("occupied_villages:marked", true);
        }
    }

    @Inject(method = "fromNbt", at = @At("RETURN"))
    private static void occupiedVillages$readMark(StructureContext context, NbtCompound nbt, long seed, CallbackInfoReturnable<StructureStart> cir) {
        StructureStart result = cir.getReturnValue();

        if (result != null) {
            ((StructureStartMark) (Object) result).occupiedVillages$setMarked(nbt.getBoolean("occupied_villages:marked", false));
        }
    }
}
