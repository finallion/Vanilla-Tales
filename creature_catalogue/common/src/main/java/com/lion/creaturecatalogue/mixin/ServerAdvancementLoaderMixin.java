package com.lion.creaturecatalogue.mixin;

import com.google.common.collect.ImmutableMap;
import com.lion.creaturecatalogue.catalogue.AdvancementJson;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementTree;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.server.ServerAdvancementManager;

@Mixin(ServerAdvancementManager.class)
public class ServerAdvancementLoaderMixin {
    @Final
    @Mutable
    @Shadow
    private Map<Identifier, AdvancementHolder> advancements;

    @Final
    @Mutable
    @Shadow
    private AdvancementTree tree;

    @Inject(method = "<init>(Lnet/minecraft/core/HolderLookup$Provider;)V", at = @At("RETURN"))
    private void creature_catalogue$addGenerated(HolderLookup.Provider registries, CallbackInfo ci) {
        Map<Identifier, AdvancementHolder> merged = new LinkedHashMap<>(advancements);
        AdvancementJson.generate(registries).forEach(merged::putIfAbsent);
        advancements = ImmutableMap.copyOf(merged);
        AdvancementTree rebuilt = new AdvancementTree();
        rebuilt.addAll(advancements.values());
        rebuilt.repositionNodes();
        tree = rebuilt;
    }
}
