package za.co.neroland.neropower.forge;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
//? if <26.4 {
/*import net.minecraftforge.client.event.EntityRenderersEvent;
*///?}
//? if >=1.21.6 {
import net.minecraftforge.eventbus.api.bus.BusGroup;
//?} else {
/*import net.minecraftforge.eventbus.api.IEventBus;
*///?}
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import za.co.neroland.neropower.client.ClientBlockEntityRenderers;
import za.co.neroland.neropower.fission.client.FissionCoreScreen;
import za.co.neroland.neropower.storage.client.BatteryCellScreen;
import za.co.neroland.neropower.storage.client.BankControllerScreen;
import za.co.neroland.neropower.beam.client.BeamScreen;
import za.co.neroland.neropower.environmental.client.RtgScreen;
import za.co.neroland.neropower.environmental.client.StirlingScreen;
import za.co.neroland.neropower.fission.FissionContent;
import za.co.neroland.neropower.storage.StorageContent;
import za.co.neroland.neropower.beam.BeamContent;
import za.co.neroland.neropower.environmental.EnvironmentalContent;

/** Forge client-only wiring (machine screens + block-entity renderers). */
public final class ForgeClientSetup {

    private ForgeClientSetup() {
    }

    //? if >=26.4 {
    public static void init(BusGroup modBusGroup) {
        FMLClientSetupEvent.getBus(modBusGroup).addListener(ForgeClientSetup::onClientSetup);
        net.minecraftforge.client.event.ModelEvent.BakeFluidModels.BUS.addListener(ForgeClientSetup::onBakeFluidModels);
        // Particle providers are read once, when vanilla builds its particle resources, so they go in as soon as
        // NeroPower's particle types exist (after its own DeferredRegister, hence LOWEST) instead of at client setup.
        net.minecraftforge.registries.RegisterEvent.getBus(modBusGroup).addListener(
                net.minecraftforge.eventbus.api.listener.Priority.LOWEST, event -> {
                    if (event.getRegistryKey().equals(net.minecraft.core.registries.Registries.PARTICLE_TYPE)) {
                        registerParticles();
                        // The Geiger Counter and Dosimeter Badge item models name these; item models parse during the
                        // first resource load, before client setup.
                        za.co.neroland.neropower.client.PowerItemProperties.selectTypes((id, type) -> registerClient(
                                net.minecraft.client.core.registries.BuiltInClientRegistries
                                        .SELECT_ITEM_MODEL_PROPERTY_TYPE, id, type));
                    }
                });
        net.minecraftforge.client.event.AddGuiOverlayLayersEvent.BUS.addListener(ForgeClientSetup::onAddGuiLayers);
        net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(event ->
                za.co.neroland.neropower.client.NeroPowerClient.clientTick());
        za.co.neroland.neropower.client.NeroPowerClient.init();
    }
    //?} else if >=1.21.9 {
    /*public static void init(BusGroup modBusGroup) {
        FMLClientSetupEvent.getBus(modBusGroup).addListener(ForgeClientSetup::onClientSetup);
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(ForgeClientSetup::onRegisterEntityRenderers);
        //? if >=26.1 {
        net.minecraftforge.client.event.ModelEvent.BakeFluidModels.BUS.addListener(ForgeClientSetup::onBakeFluidModels);
        //?}
        net.minecraftforge.client.event.RegisterParticleProvidersEvent.BUS.addListener(ForgeClientSetup::onRegisterParticles);
        net.minecraftforge.client.event.AddGuiOverlayLayersEvent.BUS.addListener(ForgeClientSetup::onAddGuiLayers);
        net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(event ->
                za.co.neroland.neropower.client.NeroPowerClient.clientTick());
        za.co.neroland.neropower.client.NeroPowerClient.init();
    }
    *///?}
    //? if >=1.21.6 && <1.21.9 {
    /*public static void init(BusGroup modBusGroup) {
        FMLClientSetupEvent.getBus(modBusGroup).addListener(ForgeClientSetup::onClientSetup);
        EntityRenderersEvent.RegisterRenderers.getBus(modBusGroup).addListener(ForgeClientSetup::onRegisterEntityRenderers);
        net.minecraftforge.client.event.RegisterParticleProvidersEvent.getBus(modBusGroup).addListener(ForgeClientSetup::onRegisterParticles);
        net.minecraftforge.client.event.AddGuiOverlayLayersEvent.getBus(modBusGroup).addListener(ForgeClientSetup::onAddGuiLayers);
        net.minecraftforge.event.TickEvent.ClientTickEvent.Post.BUS.addListener(event ->
                za.co.neroland.neropower.client.NeroPowerClient.clientTick());
        za.co.neroland.neropower.client.NeroPowerClient.init();
    }
    *///?}
    //? if >=1.20.5 && <1.21.6 {
    /*public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ForgeClientSetup::onClientSetup);
        modEventBus.addListener(ForgeClientSetup::onRegisterEntityRenderers);
        modEventBus.addListener(ForgeClientSetup::onRegisterParticles);
        modEventBus.addListener(ForgeClientSetup::onAddGuiLayers);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ClientTickEvent.Post event) ->
                        za.co.neroland.neropower.client.NeroPowerClient.clientTick());
        za.co.neroland.neropower.client.NeroPowerClient.init();
    }
    *///?} elif <1.20.5 {
    /*public static void init(IEventBus modEventBus) {
        modEventBus.addListener(ForgeClientSetup::onClientSetup);
        modEventBus.addListener(ForgeClientSetup::onRegisterEntityRenderers);
        modEventBus.addListener(ForgeClientSetup::onRegisterParticles);
        modEventBus.addListener((net.minecraftforge.client.event.RegisterGuiOverlaysEvent event) ->
                event.registerBelow(net.minecraftforge.client.gui.overlay.VanillaGuiOverlay.CHAT_PANEL.id(), "geiger_hud",
                        (gui, graphics, delta, width, height) -> za.co.neroland.neropower.client.NeroPowerClient.hud(graphics, delta)));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
                (net.minecraftforge.event.TickEvent.ClientTickEvent event) -> {
                    if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                        za.co.neroland.neropower.client.NeroPowerClient.clientTick();
                    }
                });
        za.co.neroland.neropower.client.NeroPowerClient.init();
    }
    *///?}

    //? if >=26.4 {
    // 26.4 keeps screens, renderers and particle providers in client registries. Forge 26.4 freezes them before
    // mods load and fires no register event for them, so each registry is opened just long enough to add this
    // mod's entries.
    @SuppressWarnings("unchecked")
    private static <T> void registerClient(net.minecraft.core.Registry<T> registry,
            net.minecraft.resources.Identifier id, T value) {
        net.minecraft.core.MappedRegistry<T> mapped = (net.minecraft.core.MappedRegistry<T>) registry;
        synchronized (mapped) {
            mapped.unfreeze();
            try {
                net.minecraft.core.Registry.register(mapped, id, value);
            } finally {
                mapped.freeze();
            }
        }
    }

    private static <M extends net.minecraft.world.inventory.AbstractContainerMenu,
            U extends net.minecraft.client.gui.screens.Screen & net.minecraft.client.gui.screens.inventory.MenuAccess<M>>
            void screen(net.minecraft.world.inventory.MenuType<? extends M> type, MenuScreens.ScreenConstructor<M, U> ctor) {
        registerClient(net.minecraft.client.core.registries.BuiltInClientRegistries.MENU_SCREEN,
                net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(type), ctor);
    }

    // Machine BERs through the shared cross-loader seam, straight into the client registry.
    private static void registerRenderers() {
        ClientBlockEntityRenderers.registerAll(new ClientBlockEntityRenderers.Sink() {
            @Override
            public <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                    BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {
                registerClient(net.minecraft.client.core.registries.BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), provider);
            }
        });
    }

    // 0.4.0 particle providers (sprite sets from particles/<id>.json). A sprite-set provider also needs vanilla's
    // sprite-set entry, which only ParticleResources' private register(registry, type, registration) creates.
    @SuppressWarnings("unchecked")
    private static void registerParticles() {
        net.minecraft.core.MappedRegistry<net.minecraft.client.particle.ParticleProvider<?>> mapped =
                (net.minecraft.core.MappedRegistry<net.minecraft.client.particle.ParticleProvider<?>>)
                        net.minecraft.client.core.registries.BuiltInClientRegistries.PARTICLE_PROVIDER;
        try {
            java.lang.reflect.Method register = net.minecraft.client.particle.ParticleResources.class.getDeclaredMethod(
                    "register", net.minecraft.core.WritableRegistry.class, net.minecraft.core.particles.ParticleType.class,
                    net.minecraft.client.particle.ParticleResources.SpriteParticleRegistration.class);
            register.setAccessible(true);
            synchronized (mapped) {
                mapped.unfreeze();
                try {
                    za.co.neroland.neropower.client.particle.PowerParticles.registerAll((type, factory) -> {
                        net.minecraft.client.particle.ParticleResources.SpriteParticleRegistration<
                                net.minecraft.core.particles.SimpleParticleType> registration = factory::apply;
                        try {
                            register.invoke(null, mapped, type, registration);
                        } catch (ReflectiveOperationException e) {
                            throw new IllegalStateException("Could not register a NeroPower particle provider", e);
                        }
                    });
                } finally {
                    mapped.freeze();
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not register NeroPower's particle providers", e);
        }
    }
    //?} else {
    /*/^* 0.4.0 particle providers (sprite sets from {@code particles/<id>.json}). ^/
    private static void onRegisterParticles(net.minecraftforge.client.event.RegisterParticleProvidersEvent event) {
        za.co.neroland.neropower.client.particle.PowerParticles.registerAll(
                (type, factory) -> event.registerSpriteSet(type, factory::apply));
    }
    *///?}

    //? if >=1.20.5 {
    /** The Geiger Counter HUD plate (drawn only while a counter is held). */
    private static void onAddGuiLayers(net.minecraftforge.client.event.AddGuiOverlayLayersEvent event) {
        event.getLayeredDraw().add(net.minecraft.resources.Identifier.fromNamespaceAndPath(
                        za.co.neroland.neropower.NeroPowerCommon.MOD_ID, "geiger_hud"),
                (graphics, delta) -> za.co.neroland.neropower.client.NeroPowerClient.hud(graphics,
                        delta.getGameTimeDeltaPartialTick(false)));
    }
    //?}

    //? if <26.4 {
    /*/^* Machine BERs through the shared cross-loader seam (NeroTech / Nerospace pattern). ^/
    private static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        ClientBlockEntityRenderers.registerAll(new ClientBlockEntityRenderers.Sink() {
            //? if >=1.21.9 {
            @Override
            public <T extends BlockEntity, S extends BlockEntityRenderState> void register(
                    BlockEntityType<? extends T> type, BlockEntityRendererProvider<T, S> provider) {
                event.registerBlockEntityRenderer(type, provider);
            }
            //?} else {
            /^@Override
            public <T extends BlockEntity> void register(
                    BlockEntityType<? extends T> type, BlockEntityRendererProvider<T> provider) {
                event.registerBlockEntityRenderer(type, provider);
            }
            ^///?}
        });
    }
    *///?}

    /**
     * From 26.1 Forge takes a fluid's sprites from a baked fluid model, registered once per fluid
     * (NeroPower's fluids are never placed, so each has one model). Older lines use the types'
     * {@code initializeClient} extensions.
     */
    //? if >=26.1 {
    private static void onBakeFluidModels(net.minecraftforge.client.event.ModelEvent.BakeFluidModels event) {
        for (za.co.neroland.neropower.fluid.FluidSpec spec : za.co.neroland.neropower.fluid.FluidSpec.values()) {
            // BakeFluidModels is on Forge's global bus, so it also fires on the resource reload behind Forge's
            // mod-loading error screen, after loading stopped before NeroPower's DeferredRegisters were flushed.
            // RegistryObject.get() then throws "Registry Object not present" and hides the real error. Bake only
            // fluids that are in the registry (MC-NEROPOWER-3).
            if (!net.minecraft.core.registries.BuiltInRegistries.FLUID.containsKey(net.minecraft.resources.Identifier
                    .fromNamespaceAndPath(za.co.neroland.neropower.NeroPowerCommon.MOD_ID, spec.id()))) {
                continue;
            }
            net.minecraft.client.resources.model.sprite.Material still = new net.minecraft.client.resources.model.sprite.Material(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(za.co.neroland.neropower.NeroPowerCommon.MOD_ID, spec.stillTexture()));
            net.minecraft.client.resources.model.sprite.Material flow = new net.minecraft.client.resources.model.sprite.Material(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(za.co.neroland.neropower.NeroPowerCommon.MOD_ID, spec.flowTexture()));
            net.minecraft.client.renderer.block.FluidModel model = new net.minecraft.client.renderer.block.FluidModel.Unbaked(
                    still, flow, still, net.minecraft.client.color.block.BlockTintSources.constant(spec.tint()))
                    .bake(event.materials(), () -> za.co.neroland.neropower.NeroPowerCommon.MOD_ID + ":" + spec.id());
            event.register(za.co.neroland.neropower.fluid.NeroPowerFluids.get(spec), model);
        }
    }
    //?}

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(ForgeClientSetup::registerScreens);
        //? if >=26.4 {
        event.enqueueWork(ForgeClientSetup::registerRenderers);
        //?}
    }

    private static void registerScreens() {
        //? if >=26.4 {
        screen(FissionContent.FISSION_CORE_MENU.get(), FissionCoreScreen::new);
        screen(StorageContent.BATTERY_CELL_MENU.get(), BatteryCellScreen::new);
        screen(StorageContent.BATTERY_BANK_CONTROLLER_MENU.get(), BankControllerScreen::new);
        screen(BeamContent.BEAM_MENU.get(), BeamScreen::new);
        screen(EnvironmentalContent.RTG_MENU.get(), RtgScreen::new);
        screen(EnvironmentalContent.STIRLING_MENU.get(), StirlingScreen::new);
        //?} else {
        /*MenuScreens.register(FissionContent.FISSION_CORE_MENU.get(), FissionCoreScreen::new);
        MenuScreens.register(StorageContent.BATTERY_CELL_MENU.get(), BatteryCellScreen::new);
        MenuScreens.register(StorageContent.BATTERY_BANK_CONTROLLER_MENU.get(), BankControllerScreen::new);
        MenuScreens.register(BeamContent.BEAM_MENU.get(), BeamScreen::new);
        MenuScreens.register(EnvironmentalContent.RTG_MENU.get(), RtgScreen::new);
        MenuScreens.register(EnvironmentalContent.STIRLING_MENU.get(), StirlingScreen::new);
        *///?}
        za.co.neroland.neropower.client.NeroPowerClient.registerScreens(
                new za.co.neroland.neropower.client.NeroPowerClient.ScreenSink() {
                    @Override
                    public <M extends net.minecraft.world.inventory.AbstractContainerMenu,
                            U extends net.minecraft.client.gui.screens.Screen
                                    & net.minecraft.client.gui.screens.inventory.MenuAccess<M>> void register(
                            net.minecraft.world.inventory.MenuType<? extends M> type,
                            net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor<M, U> constructor) {
                        //? if >=26.4 {
                        screen(type, constructor);
                        //?} else {
                        /*MenuScreens.register(type, constructor);
                        *///?}
                    }
                });
    }
}
