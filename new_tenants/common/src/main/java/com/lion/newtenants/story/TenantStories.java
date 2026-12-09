package com.lion.newtenants.story;

import com.lion.newtenants.NewTenants;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.world.gen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class TenantStories {
    private static final List<TaggedStory> STORIES = List.of(
            tagged(new JungleTempleStory()),
            tagged(new SwampHutStory()),
            tagged(new RuinedPortalStory()),
            tagged(new StrongholdStory())
    );

    private TenantStories() {}

    @Nullable
    public static TenantStory forStructure(RegistryEntry<Structure> structure) {
        for (TaggedStory tagged : STORIES) {
            if (structure.isIn(tagged.tag())) {
                return tagged.story();
            }
        }
        return null;
    }

    @Nullable
    public static TenantStory forStructure(ServerWorld world, String structureId) {
        Identifier id = Identifier.tryParse(structureId);
        Registry<Structure> structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
        Structure structure = id == null ? null : structures.get(id);
        return structure == null ? null : forStructure(structures.getEntry(structure));
    }

    private static TaggedStory tagged(TenantStory story) {
        Identifier id = Identifier.of(NewTenants.MOD_ID, "story/" + story.id());
        return new TaggedStory(TagKey.of(RegistryKeys.STRUCTURE, id), story);
    }

    private record TaggedStory(TagKey<Structure> tag, TenantStory story) {}
}
