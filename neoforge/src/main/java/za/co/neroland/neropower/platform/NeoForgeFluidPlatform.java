package za.co.neroland.neropower.platform;

import net.minecraft.world.level.material.Fluid;
//? if <26.4 {
/*import net.neoforged.neoforge.fluids.FluidType;
*///?}

import za.co.neroland.neropower.fluid.FluidSpec;
import za.co.neroland.neropower.fluid.NeroPowerFluid;
//? if <26.4 {
/*import za.co.neroland.neropower.neoforge.NeoForgeFluidTypes;
*///?}

/** NeoForge {@link IFluidPlatform}: each fluid names its own {@link FluidType}. */
public final class NeoForgeFluidPlatform implements IFluidPlatform {

    @Override
    public Fluid create(FluidSpec spec) {
        return new Typed(spec);
    }

    private static final class Typed extends NeroPowerFluid {

        //? if >=26.4 {
        // 26.4 has no FluidType: NeoForge's extended traits ride on Fluid.Properties. Density, viscosity and
        // temperature have no 26.4 equivalent; these fluids are never placed, so nothing reads them.
        private Typed(FluidSpec spec) {
            super(spec, properties(spec));
        }

        private static Fluid.Properties properties(FluidSpec spec) {
            Fluid.Properties properties = Fluid.Properties.of().descriptionId(spec.translationKey());
            if (spec.gaseous()) {
                properties.canDrown(false).canPushEntity(false).canExtinguish(false);
            }
            return properties;
        }
        //?} else {
        /*private Typed(FluidSpec spec) {
            super(spec);
        }

        @Override
        public FluidType getFluidType() {
            return NeoForgeFluidTypes.forSpec(spec());
        }
        *///?}
    }
}
