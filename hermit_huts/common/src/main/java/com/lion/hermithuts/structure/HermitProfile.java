package com.lion.hermithuts.structure;

import java.util.List;
import java.util.Random;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public record HermitProfile(String name, ResourceKey<VillagerProfession> profession, Block workstation) {
    private record Job(ResourceKey<VillagerProfession> profession, Block workstation) {}

    private static final List<Job> JOBS = List.of(
            new Job(VillagerProfession.LIBRARIAN, Blocks.LECTERN),
            new Job(VillagerProfession.CLERIC, Blocks.BREWING_STAND),
            new Job(VillagerProfession.CARTOGRAPHER, Blocks.CARTOGRAPHY_TABLE),
            new Job(VillagerProfession.FLETCHER, Blocks.FLETCHING_TABLE),
            new Job(VillagerProfession.TOOLSMITH, Blocks.SMITHING_TABLE),
            new Job(VillagerProfession.ARMORER, Blocks.BLAST_FURNACE),
            new Job(VillagerProfession.WEAPONSMITH, Blocks.GRINDSTONE),
            new Job(VillagerProfession.MASON, Blocks.STONECUTTER),
            new Job(VillagerProfession.LEATHERWORKER, Blocks.CAULDRON),
            new Job(VillagerProfession.SHEPHERD, Blocks.LOOM)
    );

    private static final List<String> NAMES = List.of(
            "Old Mabel",
            "Brother Anselm",
            "Wick",
            "Hob the Quiet",
            "Sister Thessaly",
            "Grandfather Orrin",
            "Moss",
            "Hermit Edric",
            "Widow Hale",
            "Pip of the Pines",
            "Brother Cuthbert",
            "Old Tamsin",
            "Fennel",
            "Ash the Elder",
            "Mother Wren",
            "Silas Lone",
            "Thistle",
            "Brother Aldous",
            "Nan Bramble",
            "Hollis",
            "Old Garrick",
            "Sister Ottoline",
            "Burdock",
            "Ezra Greymoor",
            "Lark",
            "Brother Tobiah",
            "Old Maud",
            "Rowan the Still",
            "Cobb",
            "Sister Ysolde",
            "Tarn",
            "Grandmother Elspeth"
    );

    public static HermitProfile at(int startX, int startZ) {
        Random random = new Random((long) startX * 341873128712L ^ (long) startZ * 132897987541L);
        String name = NAMES.get(random.nextInt(NAMES.size()));
        Job job = JOBS.get(random.nextInt(JOBS.size()));
        return new HermitProfile(name, job.profession(), job.workstation());
    }
}
