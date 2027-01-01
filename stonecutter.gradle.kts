import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import za.co.neroland.gradle.jsonMap

// Stonecutter controller: the root project's build script (Stonecutter repoints rootProject.buildFileName here).
// The shared node configuration (Java release per line, repositories, common/ processing and renames, resource
// overlays, legacy datapack rewrites, Eclipse projects) is za.co.neroland.controller; this file holds what
// NeroPower does differently.
plugins {
    id("za.co.neroland.controller")
}

// The version checked out in the IDE / used by a plain `build`. Switch with the generated
// `stonecutterSwitchTo<v>` tasks (or the IDE button). A string LITERAL: Stonecutter rewrites it in place on switch.
stonecutter active "26.4.1"

neroland {
    dependsOnCore = true
    // NeroTech (required): mavenLocal() or its GitHub Packages repository.
    sibling("nerotech")
    testLoaders = setOf("neoforge", "forge", "fabric")
    // NeoForge mods.toml uses `mandatory` below 1.20.5.
    legacyDependencyBelow = "1.20.5"
    forgeJarJarMetadataSplit = false
    fabricLegacyAccessWidener = { "legacy.accesswidener" }
    legacyItemModels = false
    legacyLootMatchTool = false
    legacyAdvancementBackgrounds = true
    // No Blockbench models and no generated assets.
    syncModels = false
    genAssetsScripts = emptyList()
    legacyRecipes {
        // Recipe-unlock predicates are rewritten with the other 1.20-1.20.4 advancement shapes below.
        unlocks = false
        // input_a / input_b / catalyst: NeroTech-style recipes (kept identical to NeroTech's build).
        ingredientKeys += listOf("input_a", "input_b", "catalyst")
        // NeroTech 0.8.0 process recipes (centrifuging, reacting, ...): items[].ingredient.
        transform { json, toLegacy ->
            val items = json["items"]
            if (items is List<*>) {
                json["items"] = items.map { e ->
                    if (e is Map<*, *> && e["ingredient"] != null) LinkedHashMap(jsonMap(e)).apply { put("ingredient", toLegacy(e["ingredient"])) } else e
                }
            }
        }
    }

    // Mechanical renames for older lines, applied after Neroland Core's baseline.
    // Item container contents (carried radiation): both copy streams changed their names.
    rename("26.1", """\.nonEmptyItemCopyStream\(\)""", ".nonEmptyStream()")
    rename("26.3", """\bbundle\.itemCopies\(\)""", "bundle.itemCopyStream()")
    rename("1.20.5", """stack\.get\((StorageContent\.CELL_ENERGY|FissionContent\.BURNUP)\.get\(\)\)""", "\$1.read(stack)")
    rename("1.20.5", """stack\.set\((StorageContent\.CELL_ENERGY|FissionContent\.BURNUP)\.get\(\), """, "\$1.write(stack, ")
    rename("1.20.5", """super\.useItemOn\(stack, state, level, pos, player, hand, hit\)""", "super.use(state, level, pos, player, hand, hit)")
    rename("1.20.5", """\bprotected (void onPlace|boolean isSignalSource|int getSignal|void neighborChanged|void tick)\(""", "public \$1(")
    rename("1.20.5", """player\.hasInfiniteMaterials\(\)""", "player.getAbilities().instabuild")
    rename("1.20.3", """\bTransparentBlock\b""", "GlassBlock")
    rename("1.20.2", """mouseScrolled\(double mouseX, double mouseY, double scrollX, double scrollY\)""", "mouseScrolled(double mouseX, double mouseY, double scrollY)")
    rename("1.20.2", """super\.mouseScrolled\(mouseX, mouseY, scrollX, scrollY\)""", "super.mouseScrolled(mouseX, mouseY, scrollY)")
    rename("1.20.5", """\b(c)\.(vertex|addVertex)\(pose, (x, y, z)\)""", "\$1.\$2(pose.pose(), \$3)")
    rename("1.20.5", """\.(?:setNormal|normal)\(pose, (nx, ny, nz)\)""", ".normal(pose.normal(), \$1)")
    rename("1.20.5", """\bItemStack\.isSameItemSameComponents\(""", "ItemStack.isSameItemSameTags(")
    rename("1.20.5", """(ValueInput|ValueOutput)\.of\(tag, this\.registryAccess\(\)\)""", "\$1.of(tag, null)")
    rename("1.20.3", """\bBlocks\.SHORT_GRASS\b""", "Blocks.GRASS")
    rename("1.20.5", """void saveAdditional\(((?:net\.minecraft\.nbt\.)?CompoundTag \w+), (?:net\.minecraft\.core\.)?HolderLookup\.Provider registries\)""", "void saveAdditional(\$1)")
    rename("1.20.5", """protected void loadAdditional\(((?:net\.minecraft\.nbt\.)?CompoundTag \w+), (?:net\.minecraft\.core\.)?HolderLookup\.Provider registries\)""", "public void load(\$1)")
    rename("1.20.5", """super\.saveAdditional\((\w+), registries\)""", "super.saveAdditional(\$1)")
    rename("1.20.5", """super\.loadAdditional\((\w+), registries\)""", "super.load(\$1)")
    rename("1.20.5", """(ValueInput|ValueOutput)\.of\((\w+), registries\)""", "\$1.of(\$2, null)")
    rename("1.20.5", """CompoundTag getUpdateTag\(HolderLookup\.Provider registries\)""", "CompoundTag getUpdateTag()")
    rename("1.20.5", """super\.getUpdateTag\(registries\)""", "super.getUpdateTag()")
    rename("1.20.5", """saveCustomOnly\(registries\)""", "saveWithoutMetadata()")
    rename("1.20.5", """\bItem\.TooltipContext context\b""", "net.minecraft.world.level.Level context")
    rename("1.20.5", """\bprotected (BlockState rotate|BlockState mirror|RenderShape getRenderShape|BlockState updateShape|void onRemove|void attack|VoxelShape getShape|float getDestroyProgress|boolean hasAnalogOutputSignal|int getAnalogOutputSignal)\(""", "public \$1(")
    rename("1.20.5", """\bMath\.clamp\(""", "net.minecraft.util.Mth.clamp(")
    rename("1.20.3", """\breturn super\.playerWillDestroy\(""", "super.playerWillDestroy(")
    rename("1.20.3", """\bBlockState playerWillDestroy\(""", "void playerWillDestroy(")
    rename("1.20.5", """\.getOrThrow\(\)""", ".result().orElseThrow()")
    rename("1.21", """delta\.getGameTimeDeltaPartialTick\(false\)""", "delta")
    // --- NeroPower-specific (these match NeroTech's) ---
    // 1.21.2 made blocks/items carry their registry key in their Properties (mandatory .setId(key)); before
    // it the method does not exist and the id comes from registration alone.
    rename("1.21.2", """\.setId\(key\)""", "")
    // Block-entity renderers: 26.1 moved CameraRenderState into state.level; 1.21.11 split RenderType's
    // factories out into rendertype.RenderTypes (same methods).
    rename("26.1", """import net\.minecraft\.client\.renderer\.state\.level\.CameraRenderState;""", "import net.minecraft.client.renderer.state.CameraRenderState;")
    rename("1.21.11", """import net\.minecraft\.client\.renderer\.rendertype\.(RenderTypes|RenderType);""", "import net.minecraft.client.renderer.RenderType;")
    rename("1.21.11", """\bRenderTypes\.entityCutout\(""", "RenderType.entityCutout(")
    // Before 1.21.9 there is no render-state API (extract a state, then submit geometry). The renderers run
    // on look-alikes in client.render.legacy instead, adapted to the old renderer by LegacyBlockEntityRenderer.
    rename("1.21.9", """import net\.minecraft\.client\.renderer\.(?:[a-z]+\.)*(SubmitNodeCollector|CameraRenderState|BlockEntityRenderer|BlockEntityRenderState|ModelFeatureRenderer|ItemStackRenderState);""", "import za.co.neroland.neropower.client.render.legacy.\$1;")
    // GUI: 26.1 renamed the container-screen label hook and the GuiGraphics draw calls this codebase makes
    // on its `extractor` receiver (same arguments). The other extract* hooks are //? blocks in the screens.
    rename("26.1", """\bextractLabels\(""", "renderLabels(")
    rename("26.1", """\bextractor\.text\(""", "extractor.drawString(")
    rename("26.1", """\bextractor\.centeredText\(""", "extractor.drawCenteredString(")
    rename("26.1", """\bextractor\.item\(""", "extractor.renderItem(")
    // 1.21.2 added Level.recipeAccess(); before it the server level's recipe manager is getRecipeManager().
    rename("1.21.2", """\.recipeAccess\(\)""", ".getRecipeManager()")
    // 1.21.2 renamed the build-height bounds: getMinBuildHeight() -> getMinY(), and getMaxY() is the highest
    // buildable Y (the old exclusive getMaxBuildHeight() minus one).
    rename("1.21.2", """\blevel\.getMinY\(\)""", "level.getMinBuildHeight()")
    rename("1.21.2", """\blevel\.getMaxY\(\)""", "(level.getMaxBuildHeight() - 1)")
    // 1.21.5 introduced DataComponentGetter; before it block entities read implicit components through
    // the inherited (protected) BlockEntity.DataComponentInput, which needs no import (same get(type)).
    rename("1.21.5", """import net\.minecraft\.core\.component\.DataComponentGetter;""", "")
    rename("1.21.5", """\bDataComponentGetter\b""", "DataComponentInput")
}

@Suppress("UNCHECKED_CAST")
fun jsonMapOrNull(v: Any?): MutableMap<String, Any?>? = v as? MutableMap<String, Any?>

/** 1.20-1.20.4: the pre-1.20.5 advancement icon / inventory_changed predicate shapes. */
fun rewriteLegacyJava17Resources(project: Project, destinationDir: File) {
    val jsonReader = JsonSlurper()
    project.fileTree(destinationDir).matching {
        include("data/neropower/advancements/**/*.json")
    }.forEach { file ->
        val advancement = jsonMap(jsonReader.parse(file))
        val icon = jsonMapOrNull(jsonMapOrNull(advancement["display"])?.get("icon"))
        if (icon?.get("id") != null) {
            icon["item"] = icon.remove("id")
        }
        jsonMapOrNull(advancement["criteria"])?.values?.forEach { c ->
            val criterion = jsonMap(c)
            if (criterion["trigger"] == "minecraft:inventory_changed") {
                (jsonMap(criterion["conditions"])["items"] as? List<*>)?.forEach { p ->
                    val predicate = jsonMap(p)
                    if (predicate["items"] is String) {
                        val item = predicate.remove("items") as String
                        if (item.startsWith("#")) {
                            predicate["tag"] = item.substring(1)
                        } else {
                            predicate["items"] = listOf(item)
                        }
                    }
                }
            }
        }
        file.writeText(JsonOutput.toJson(advancement), Charsets.UTF_8)
    }
}

subprojects {
    if (name in listOf("1.20", "1.20.1", "1.20.2", "1.20.3", "1.20.4")) {
        tasks.withType<ProcessResources>().matching { it.name == "processResources" }.configureEach {
            val pr = this
            doLast {
                rewriteLegacyJava17Resources(project, pr.destinationDir)
            }
        }
    }
}
