package za.co.neroland.neropower.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

class KeptValueTest {

    private static final Supplier<String> ABSENT = () -> {
        throw new NullPointerException("Registry Object not present");
    };

    @Test
    void readingBeforeRegistrationStillFails() {
        KeptValue<String> value = new KeptValue<>(() -> "scanner");
        assertThrows(NullPointerException.class, () -> value.get(() -> false, ABSENT));
    }

    @Test
    void theRegistryValueWinsWhileItIsThere() {
        KeptValue<String> value = new KeptValue<>(() -> "scanner");
        value.create();
        assertEquals("replaced", value.get(() -> true, () -> "replaced"));
    }

    @Test
    void theCreatedValueStandsInOnAServerWithoutTheMod() {
        KeptValue<String> value = new KeptValue<>(() -> "scanner");
        value.create();
        assertEquals("scanner", value.get(() -> false, ABSENT));
    }
}
