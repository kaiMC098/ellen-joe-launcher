package com.israadev.nuxlauncher

import com.israadev.nuxlauncher.core.update.hasNewerVersion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCompareTest {

    @Test
    fun `numeric segments compare 1_20_4 is older than 1_21`() {
        assertTrue(hasNewerVersion(current = "1.20.4", latest = "1.21"))
    }

    @Test
    fun `same version is not newer`() {
        assertFalse(hasNewerVersion(current = "1.21", latest = "1.21"))
    }

    @Test
    fun `snapshot is not considered newer than release`() {
        // Snapshot tuần (vd 24w10a) không được coi là mới hơn release.
        assertFalse(hasNewerVersion(current = "1.21", latest = "24w10a"))
        // Bản tiền phát hành (pre/rc) cũng không được coi là release mới hơn.
        assertFalse(hasNewerVersion(current = "1.20.4", latest = "1.21-rc1"))
    }
}
