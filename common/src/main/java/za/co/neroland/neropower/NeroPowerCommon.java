package za.co.neroland.neropower;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import za.co.neroland.neropower.beam.BeamConfig;
import za.co.neroland.neropower.beam.BeamContent;
import za.co.neroland.neropower.config.NeroPowerConfig;
import za.co.neroland.neropower.data.NeroPowerDataErasure;
import za.co.neroland.neropower.environmental.EnvironmentalConfig;
import za.co.neroland.neropower.environmental.EnvironmentalContent;
import za.co.neroland.neropower.fission.FissionConfig;
import za.co.neroland.neropower.fission.FissionContent;
import za.co.neroland.neropower.link.NeroPowerLinkModule;
import za.co.neroland.neropower.progression.QuestHooks;
import za.co.neroland.neropower.registry.ModBlockEntities;
import za.co.neroland.neropower.registry.ModRegistries;
import za.co.neroland.neropower.storage.StorageConfig;
import za.co.neroland.neropower.storage.StorageContent;
import za.co.neroland.neropower.telemetry.NeroPowerTelemetry;

/**
 * Loader-agnostic entry point for NeroPower. Each loader entry point
 * (Fabric / Forge / NeoForge) calls {@link #init()} once during mod
 * construction. It builds the cross-loader content registries via the
 * {@link za.co.neroland.neropower.registry.RegistrationProvider} seam and
 * registers every NeroPower machine type with NeroTech's public
 * {@link za.co.neroland.nerotech.api.MachineTypeRegistry}, so NeroTech's own loader wiring gives them
 * energy / item capabilities on every loader — NeroPower ships no capability
 * code of its own.
 *
 * <p>Timing (see {@code MachineTypeRegistry}): the registrations must land during
 * mod construction. NeroPower depends on NeroTech, so NeroTech's constructor —
 * which seeds the registry — has already run; NeoForge reads the snapshot in
 * {@code RegisterCapabilitiesEvent} (after every constructor), Fabric wires through
 * replaying listeners, Forge attaches by {@code instanceof NeroTechMachineBlockEntity}.
 */
public final class NeroPowerCommon {

    public static final String MOD_ID = "neropower";
    public static final Logger LOGGER = LoggerFactory.getLogger("NeroPower");

    private NeroPowerCommon() {
    }

    /** Called once per loader during mod construction. */
    public static void init() {
        LOGGER.info("[NeroPower] common init");
        // Own config file (config/neropower.properties) through Core's ConfigManager — never reads
        // nerotech.properties; NeroTech's balance stays NeroTech's.
        // Feature packages declare their keys on the shared schema; class-load them BEFORE Core
        // registers the schema so every key is part of neropower.properties from the first write.
        FissionConfig.init();
        StorageConfig.init();
        BeamConfig.init();
        EnvironmentalConfig.init();
        za.co.neroland.neropower.radiation.RadiationConfig.init();
        // 0.4.0 feature configs (keys on the same schema; must class-load before the load below).
        za.co.neroland.neropower.turbine.TurbineConfig.init();
        za.co.neroland.neropower.backend.BackEndConfig.init();
        za.co.neroland.neropower.generation.GenerationConfig.init();
        za.co.neroland.neropower.grid.GridConfig.init();
        za.co.neroland.neropower.city.CityConfig.init();
        za.co.neroland.neropower.stellarator.StellaratorConfig.init();
        NeroPowerConfig.load();
        // Opt-out, anonymous crash reporting (Sentry, EU ingest). Right after the config load so the
        // telemetryEnabled opt-out is honoured before Sentry is ever initialised; see PRIVACY.md.
        NeroPowerTelemetry.init();
        ModRegistries.init();
        za.co.neroland.neropower.fluid.NeroPowerFluids.init(); // steam, exhaust steam, heavy water (non-placeable)
        // Feature content (blocks, items, block entities, menus) — each package owns its own
        // registrations; the shared registries only aggregate.
        FissionContent.init();
        StorageContent.init();
        BeamContent.init();
        EnvironmentalContent.init();
        // 0.4.0 content holders (each package's own registrations) plus the shared sound, particle and
        // tool holders. All before registerMachineTypes(), which reads their machine-type lists.
        za.co.neroland.neropower.registry.ModSounds.init();
        za.co.neroland.neropower.registry.ModParticles.init();
        za.co.neroland.neropower.registry.content.FissionContent.init();
        za.co.neroland.neropower.registry.content.TurbineContent.init();
        za.co.neroland.neropower.registry.content.BackEndContent.init();
        za.co.neroland.neropower.registry.content.GenerationContent.init();
        za.co.neroland.neropower.registry.content.StorageContent.init();
        za.co.neroland.neropower.registry.content.GridContent.init();
        za.co.neroland.neropower.registry.content.CityContent.init();
        za.co.neroland.neropower.registry.content.StellaratorContent.init();
        za.co.neroland.neropower.registry.content.RadiationContent.init();
        za.co.neroland.neropower.registry.content.ToolContent.init();
        // Add-on seam: every NeroPower machine on NeroTech's capability surfaces. Must happen here,
        // in mod construction, so it precedes the loaders' capability events (class note).
        ModBlockEntities.registerMachineTypes();
        // Stage 8: POPIA/GDPR erasure (beam link owners, link session) on Core's shared hook, then
        // the NeroLink module (snapshots, scoped actions, targeted failure events) — last, so every
        // machine type it enumerates is registered first.
        NeroPowerDataErasure.register();
        za.co.neroland.neropower.data.NeroPowerDataExport.register(); // Core data export, the twin of erasure
        za.co.neroland.neropower.energy.PortableEnergyProvider.register(); // Power Cells on Core's item-energy seam
        NeroPowerLinkModule.register();
        za.co.neroland.neropower.map.NeroPowerMapLayers.register(); // Core map layers (NeroMaps); additive, swallows failure
        // Quest-pack hook gates (Core progression events only; no quest-mod dependency). The loaders
        // feed QuestHooks.tick from the server tick for offline-to-online delivery.
        QuestHooks.init();
        // Event-driven milestone gates (first vitrified log) credited to the operator in the moment.
        za.co.neroland.neropower.progression.MilestoneGates.init();
        // The exhibit in Neroland Core's Nero Mods Demo world.
        //? if >=26.3
        za.co.neroland.neropower.demo.NeroPowerDemoModule.register();
    }
}
