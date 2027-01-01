package za.co.neroland.neropower.telemetry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.sentry.SentryEvent;
import io.sentry.protocol.SentryException;

/** Which mixin failures the telemetry filter drops as another mod's. */
class ForeignMixinMissingClassTest {

    private static SentryException exception(String module, String type, String value) {
        SentryException ex = new SentryException();
        ex.setModule(module);
        ex.setType(type);
        ex.setValue(value);
        return ex;
    }

    private static SentryEvent event(SentryException... exceptions) {
        SentryEvent event = new SentryEvent();
        event.setExceptions(new ArrayList<>(List.of(exceptions)));
        return event;
    }

    private static SentryException transformerError() {
        return exception("org.spongepowered.asm.mixin.transformer.throwables", "MixinTransformerError",
                "An unexpected critical error was encountered");
    }

    private static SentryException missingClass(String name) {
        return exception("org.spongepowered.asm.mixin.throwables", "ClassMetadataNotFoundException", name);
    }

    /** MC-NEROSPACE-1B: a Valkyrien Skies addon's mixin names a class its Valkyrien Skies core does not have. */
    @Test
    void missingForeignClassIsDropped() {
        assertTrue(ForeignMixinFailure.matches(
                event(transformerError(), missingClass("org.valkyrienskies.core.apigame.world.ShipWorldCore"))));
    }

    @Test
    void missingNerolandClassIsReported() {
        assertFalse(ForeignMixinFailure.matches(
                event(transformerError(), missingClass("za.co.neroland.neropower.Example"))));
        assertEquals(-1, ForeignMixinFailure.missingClassOwner("za/co/neroland/neropower/Example"));
    }

    @Test
    void missingMinecraftClassDecidesNothing() {
        assertFalse(ForeignMixinFailure.matches(
                event(transformerError(), missingClass("net.minecraft.world.entity.Display"))));
        assertEquals(0, ForeignMixinFailure.missingClassOwner("net/minecraft/world/entity/Display$BlockDisplay"));
        assertEquals(0, ForeignMixinFailure.missingClassOwner("not a class name"));
        assertEquals(0, ForeignMixinFailure.missingClassOwner(null));
    }

    @Test
    void ownMixinConfigIsReportedEvenBesideAForeignClass() {
        assertFalse(ForeignMixinFailure.matches(event(
                exception("org.spongepowered.asm.mixin.transformer.throwables", "MixinTransformerError",
                        "Mixin [neropower-common.mixins.json:BlockDisplayScanAccess] failed"),
                missingClass("org.valkyrienskies.core.apigame.world.ShipWorldCore"))));
    }

    @Test
    void foreignMixinConfigIsDropped() {
        assertTrue(ForeignMixinFailure.matches(event(
                exception("org.spongepowered.asm.mixin.injection.throwables", "InvalidInjectionException",
                        "Critical injection failure on othermod.mixins.json:SomeMixin"))));
    }

    @Test
    void nonMixinFailureIsKept() {
        assertFalse(ForeignMixinFailure.matches(event(
                exception("java.lang", "ClassCastException", "org.valkyrienskies.Foo"))));
    }
}
