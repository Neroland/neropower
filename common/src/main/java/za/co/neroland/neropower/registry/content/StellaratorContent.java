package za.co.neroland.neropower.registry.content;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntityType;

import za.co.neroland.nerolandcore.registry.BlockEntityTypeCompat;
import za.co.neroland.neropower.registry.ModBlockEntities;
import za.co.neroland.neropower.registry.ModBlocks;
import za.co.neroland.neropower.registry.ModItems;
import za.co.neroland.neropower.registry.ModMenuTypes;
import za.co.neroland.neropower.registry.RegistrationProvider.RegistryEntry;
import za.co.neroland.nerotech.machine.NeroTechMachineBlockEntity;
import za.co.neroland.neropower.stellarator.StellaratorCoreBlock;
import za.co.neroland.neropower.stellarator.StellaratorCoreBlockEntity;
import za.co.neroland.neropower.stellarator.StellaratorMenu;
import za.co.neroland.neropower.stellarator.StellaratorPartBlock;

/** Registrations of the Stellarator: its core, the vessel its plasma runs in and the coils round it. */
public final class StellaratorContent {

    public static final RegistryEntry<StellaratorCoreBlock> CORE = ModBlocks.BLOCKS.register("stellarator_core",
            key -> new StellaratorCoreBlock(ModBlocks.machineProperties().noOcclusion().setId(key)));
    public static final RegistryEntry<StellaratorPartBlock> VESSEL = ModBlocks.BLOCKS.register("stellarator_vessel",
            key -> new StellaratorPartBlock(ModBlocks.machineProperties().noOcclusion()
                    .lightLevel(StellaratorPartBlock::emission).setId(key)));
    public static final RegistryEntry<StellaratorPartBlock> COIL = ModBlocks.BLOCKS.register("stellarator_coil",
            key -> new StellaratorPartBlock(ModBlocks.machineProperties().noOcclusion().setId(key)));

    public static final RegistryEntry<BlockItem> CORE_ITEM = blockItem("stellarator_core", CORE);
    public static final RegistryEntry<BlockItem> VESSEL_ITEM = blockItem("stellarator_vessel", VESSEL);
    public static final RegistryEntry<BlockItem> COIL_ITEM = blockItem("stellarator_coil", COIL);

    public static final RegistryEntry<BlockEntityType<StellaratorCoreBlockEntity>> CORE_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("stellarator_core",
                    key -> BlockEntityTypeCompat.create(StellaratorCoreBlockEntity::new, CORE.get()));

    public static final RegistryEntry<MenuType<StellaratorMenu>> MENU = ModMenuTypes.MENUS.register("stellarator_core",
            key -> new MenuType<>(StellaratorMenu::new, FeatureFlags.VANILLA_SET));

    private StellaratorContent() {
    }

    private static RegistryEntry<BlockItem> blockItem(String name,
            RegistryEntry<? extends net.minecraft.world.level.block.Block> block) {
        return ModItems.ITEMS.register(name, key -> new BlockItem(block.get(), new Item.Properties().setId(key)));
    }

    /** Force class-load so the static registrations run. */
    public static void init() {
    }

    public static List<Supplier<BlockEntityType<? extends NeroTechMachineBlockEntity>>> machineTypes() {
        return List.of(CORE_BE::get);
    }

    public static List<RegistryEntry<? extends ItemLike>> creativeItems() {
        return List.of(CORE_ITEM, VESSEL_ITEM, COIL_ITEM);
    }
}
