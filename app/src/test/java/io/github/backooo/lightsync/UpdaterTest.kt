package io.github.backooo.lightsync

import org.junit.Assert.*
import org.junit.Test

class UpdaterTest {
    @Test fun comparesVersionsNumerically() {
        assertTrue(Updater.newer("v1.1", "1.0"))
        assertTrue(Updater.newer("v1.10", "1.9"))
        assertTrue(Updater.newer("v2", "1.9.9"))
        assertFalse(Updater.newer("v1.0", "1.0"))
        assertFalse(Updater.newer("v1.0", "1.1"))
    }
}
