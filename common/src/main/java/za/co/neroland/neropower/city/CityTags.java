package za.co.neroland.neropower.city;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import za.co.neroland.neropower.NeroPowerCommon;

/** Block tags of the grid. */
public final class CityTags {

    /** Generators a Backup Starter may hold and start. */
    public static final TagKey<Block> BACKUP_GENERATORS = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(NeroPowerCommon.MOD_ID, "backup_generators"));

    private CityTags() {
    }
}
