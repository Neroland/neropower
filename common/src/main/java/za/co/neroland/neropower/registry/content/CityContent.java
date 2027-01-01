package za.co.neroland.neropower.registry.content;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

import za.co.neroland.nerolandcore.registry.BlockEntityTypeCompat;
import za.co.neroland.nerotech.machine.NeroTechMachineBlockEntity;

import za.co.neroland.neropower.city.BackupStarterBlock;
import za.co.neroland.neropower.city.BackupStarterBlockEntity;
import za.co.neroland.neropower.city.CityConnectionBlock;
import za.co.neroland.neropower.city.CityConnectionBlockEntity;
import za.co.neroland.neropower.city.CityMenu;
import za.co.neroland.neropower.city.FieldBoosterBlock;
import za.co.neroland.neropower.city.FieldBoosterBlockEntity;
import za.co.neroland.neropower.city.GridBoardBlock;
import za.co.neroland.neropower.city.GridBoardBlockEntity;
import za.co.neroland.neropower.city.GridFeederBlock;
import za.co.neroland.neropower.city.GridFeederBlockEntity;
import za.co.neroland.neropower.city.PowerMeterBlock;
import za.co.neroland.neropower.city.PowerMeterBlockEntity;
import za.co.neroland.neropower.city.StreetLampBlock;
import za.co.neroland.neropower.city.StreetMainBlock;
import za.co.neroland.neropower.city.StreetMainBlockEntity;
import za.co.neroland.neropower.city.SubstationBlock;
import za.co.neroland.neropower.city.SubstationBlockEntity;
import za.co.neroland.neropower.city.SubstationTransformerBlock;
import za.co.neroland.neropower.city.SubstationTransformerBlockEntity;
import za.co.neroland.neropower.registry.ModBlockEntities;
import za.co.neroland.neropower.registry.ModBlocks;
import za.co.neroland.neropower.registry.ModItems;
import za.co.neroland.neropower.registry.ModMenuTypes;
import za.co.neroland.neropower.registry.RegistrationProvider.RegistryEntry;

/**
 * Registrations of the 0.16.0 power grid: the Substation and its parts, and everything a district can hold. One menu
 * serves every block here, see {@link CityMenu}.
 */
public final class CityContent {

    // --- blocks ----------------------------------------------------------------------------------------
    public static final RegistryEntry<SubstationBlock> SUBSTATION =
            ModBlocks.register("substation", SubstationBlock::new);
    public static final RegistryEntry<SubstationTransformerBlock> SUBSTATION_TRANSFORMER =
            ModBlocks.register("substation_transformer", SubstationTransformerBlock::new);
    public static final RegistryEntry<GridFeederBlock> GRID_FEEDER =
            ModBlocks.register("grid_feeder", GridFeederBlock::new);
    public static final RegistryEntry<GridBoardBlock> GRID_BOARD =
            ModBlocks.register("grid_board", GridBoardBlock::new);
    public static final RegistryEntry<PowerMeterBlock> POWER_METER =
            ModBlocks.register("power_meter", PowerMeterBlock::new);
    public static final RegistryEntry<BackupStarterBlock> BACKUP_STARTER =
            ModBlocks.register("backup_starter", BackupStarterBlock::new);
    public static final RegistryEntry<FieldBoosterBlock> FIELD_BOOSTER =
            ModBlocks.register("field_booster", FieldBoosterBlock::new);
    public static final RegistryEntry<StreetMainBlock> STREET_MAIN =
            ModBlocks.register("street_main", StreetMainBlock::new);
    public static final RegistryEntry<CityConnectionBlock> CITY_CONNECTION =
            ModBlocks.register("city_connection", CityConnectionBlock::new);
    public static final RegistryEntry<StreetLampBlock> STREET_LAMP = ModBlocks.BLOCKS.register("street_lamp",
            key -> new StreetLampBlock(ModBlocks.machineProperties().noOcclusion()
                    .lightLevel(StreetLampBlock::emission).setId(key)));

    // --- items -------------------------------------------------------------------------------------------
    public static final RegistryEntry<BlockItem> SUBSTATION_ITEM = blockItem("substation", SUBSTATION);
    public static final RegistryEntry<BlockItem> SUBSTATION_TRANSFORMER_ITEM = blockItem("substation_transformer", SUBSTATION_TRANSFORMER);
    public static final RegistryEntry<BlockItem> GRID_FEEDER_ITEM = blockItem("grid_feeder", GRID_FEEDER);
    public static final RegistryEntry<BlockItem> GRID_BOARD_ITEM = blockItem("grid_board", GRID_BOARD);
    public static final RegistryEntry<BlockItem> POWER_METER_ITEM = blockItem("power_meter", POWER_METER);
    public static final RegistryEntry<BlockItem> BACKUP_STARTER_ITEM = blockItem("backup_starter", BACKUP_STARTER);
    public static final RegistryEntry<BlockItem> FIELD_BOOSTER_ITEM = blockItem("field_booster", FIELD_BOOSTER);
    public static final RegistryEntry<BlockItem> STREET_MAIN_ITEM = blockItem("street_main", STREET_MAIN);
    public static final RegistryEntry<BlockItem> CITY_CONNECTION_ITEM = blockItem("city_connection", CITY_CONNECTION);
    public static final RegistryEntry<BlockItem> STREET_LAMP_ITEM = blockItem("street_lamp", STREET_LAMP);

    // --- block entities -----------------------------------------------------------------------------------
    public static final RegistryEntry<BlockEntityType<SubstationBlockEntity>> SUBSTATION_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("substation",
                    key -> BlockEntityTypeCompat.create(SubstationBlockEntity::new, SUBSTATION.get()));
    public static final RegistryEntry<BlockEntityType<SubstationTransformerBlockEntity>> SUBSTATION_TRANSFORMER_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("substation_transformer",
                    key -> BlockEntityTypeCompat.create(SubstationTransformerBlockEntity::new, SUBSTATION_TRANSFORMER.get()));
    public static final RegistryEntry<BlockEntityType<GridFeederBlockEntity>> GRID_FEEDER_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("grid_feeder",
                    key -> BlockEntityTypeCompat.create(GridFeederBlockEntity::new, GRID_FEEDER.get()));
    public static final RegistryEntry<BlockEntityType<GridBoardBlockEntity>> GRID_BOARD_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("grid_board",
                    key -> BlockEntityTypeCompat.create(GridBoardBlockEntity::new, GRID_BOARD.get()));
    public static final RegistryEntry<BlockEntityType<PowerMeterBlockEntity>> POWER_METER_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("power_meter",
                    key -> BlockEntityTypeCompat.create(PowerMeterBlockEntity::new, POWER_METER.get()));
    public static final RegistryEntry<BlockEntityType<BackupStarterBlockEntity>> BACKUP_STARTER_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("backup_starter",
                    key -> BlockEntityTypeCompat.create(BackupStarterBlockEntity::new, BACKUP_STARTER.get()));
    public static final RegistryEntry<BlockEntityType<FieldBoosterBlockEntity>> FIELD_BOOSTER_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("field_booster",
                    key -> BlockEntityTypeCompat.create(FieldBoosterBlockEntity::new, FIELD_BOOSTER.get()));
    public static final RegistryEntry<BlockEntityType<StreetMainBlockEntity>> STREET_MAIN_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("street_main",
                    key -> BlockEntityTypeCompat.create(StreetMainBlockEntity::new, STREET_MAIN.get()));
    public static final RegistryEntry<BlockEntityType<CityConnectionBlockEntity>> CITY_CONNECTION_BE =
            ModBlockEntities.BLOCK_ENTITIES.register("city_connection",
                    key -> BlockEntityTypeCompat.create(CityConnectionBlockEntity::new, CITY_CONNECTION.get()));

    // --- menu ------------------------------------------------------------------------------------------------
    public static final RegistryEntry<MenuType<CityMenu>> CITY_MENU =
            ModMenuTypes.MENUS.register("city", key -> new MenuType<>(CityMenu::new, FeatureFlags.VANILLA_SET));

    private CityContent() {
    }

    private static RegistryEntry<BlockItem> blockItem(String name, RegistryEntry<? extends Block> block) {
        return ModItems.ITEMS.register(name, key -> new BlockItem(block.get(), new Item.Properties().setId(key)));
    }

    /** Force class-load so the static registrations run (eager on Fabric). */
    public static void init() {
    }

    /** Every block entity here is on the energy surface; the ones that take no cable start with their faces off. */
    public static List<Supplier<BlockEntityType<? extends NeroTechMachineBlockEntity>>> energyTypes() {
        return List.of(SUBSTATION_BE::get, SUBSTATION_TRANSFORMER_BE::get, GRID_FEEDER_BE::get,
                GRID_BOARD_BE::get, POWER_METER_BE::get, BACKUP_STARTER_BE::get, FIELD_BOOSTER_BE::get,
                STREET_MAIN_BE::get, CITY_CONNECTION_BE::get);
    }

    /** Creative order: the substation, what reads it, what it feeds. */
    public static List<RegistryEntry<? extends ItemLike>> creativeItems() {
        return List.of(SUBSTATION_ITEM, SUBSTATION_TRANSFORMER_ITEM, GRID_FEEDER_ITEM, GRID_BOARD_ITEM, POWER_METER_ITEM,
                BACKUP_STARTER_ITEM, FIELD_BOOSTER_ITEM, STREET_MAIN_ITEM, STREET_LAMP_ITEM, CITY_CONNECTION_ITEM);
    }
}
