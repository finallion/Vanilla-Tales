package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.access.StructureStartMark;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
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

    @Inject(method = "createTag", at = @At("RETURN"))
    private void occupiedVillages$writeMark(StructurePieceSerializationContext context, ChunkPos chunkPos, CallbackInfoReturnable<CompoundTag> cir) {
        StructureStart self = (StructureStart) (Object) this;

        if (self.isValid() && this.occupiedVillages$marked) {
            cir.getReturnValue().putBoolean("occupied_villages:marked", true);
        }
    }

    @Inject(method = "loadStaticStart", at = @At("RETURN"))
    private static void occupiedVillages$readMark(StructurePieceSerializationContext context, CompoundTag nbt, long seed, CallbackInfoReturnable<StructureStart> cir) {
        StructureStart result = cir.getReturnValue();

        if (result != null) {
            ((StructureStartMark) (Object) result).occupiedVillages$setMarked(nbt.getBooleanOr("occupied_villages:marked", false));
        }
    }
}
