package com.lion.newtenants.story;

import com.lion.newtenants.NewTenants;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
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
    public static TenantStory forStructure(Holder<Structure> structure) {
        for (TaggedStory tagged : STORIES) {
            if (structure.is(tagged.tag())) {
                return tagged.story();
            }
        }
        return null;
    }

    @Nullable
    public static TenantStory forStructure(ServerLevel world, String structureId) {
        Identifier id = Identifier.tryParse(structureId);
        Registry<Structure> structures = world.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        Structure structure = id == null ? null : structures.getValue(id);
        return structure == null ? null : forStructure(structures.wrapAsHolder(structure));
    }

    private static TaggedStory tagged(TenantStory story) {
        Identifier id = Identifier.fromNamespaceAndPath(NewTenants.MOD_ID, "story/" + story.id());
        return new TaggedStory(TagKey.create(Registries.STRUCTURE, id), story);
    }

    private record TaggedStory(TagKey<Structure> tag, TenantStory story) {}
}
