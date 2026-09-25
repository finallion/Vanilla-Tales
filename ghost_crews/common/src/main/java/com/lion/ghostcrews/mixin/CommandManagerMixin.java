package com.lion.ghostcrews.mixin;

import com.lion.ghostcrews.command.GhostCrewsCommand;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.server.command.CommandManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CommandManager.class)
public abstract class CommandManagerMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ghostCrews$registerCommands(CommandManager.RegistrationEnvironment environment,
                                              CommandRegistryAccess registryAccess, CallbackInfo ci) {
        GhostCrewsCommand.register(((CommandManagerAccessor) this).ghostCrews$getDispatcher());
    }
}
