package com.lion.occupiedvillages.mixin;

import com.lion.occupiedvillages.command.OccupiedVillagesCommand;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.server.command.CommandManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Adds the mod's test command to the same tree vanilla builds its own commands on.
@Mixin(CommandManager.class)
public abstract class CommandManagerMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void occupiedVillages$registerCommand(CommandManager.RegistrationEnvironment environment, CommandRegistryAccess registryAccess, CallbackInfo ci) {
        CommandManager self = (CommandManager) (Object) this;
        OccupiedVillagesCommand.register(self.getDispatcher());
    }
}
