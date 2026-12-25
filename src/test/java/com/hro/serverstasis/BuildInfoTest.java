package com.hro.serverstasis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

/** Guards the generated single source of truth for the mod version. */
class BuildInfoTest {

    @Test
    void generatedVersionMatchesTheGradleProjectVersion() {
        String expected = System.getProperty("serverstasis.expectedVersion");
        assertNotNull(expected, "Gradle test task must provide serverstasis.expectedVersion");
        assertEquals(expected, BuildInfo.VERSION);
    }
}
