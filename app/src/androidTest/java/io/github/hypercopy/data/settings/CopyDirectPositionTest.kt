package io.github.hypercopy.data.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CopyDirectPositionTest {
    @Test fun positionsPersistTogetherAndSurviveDisabling() {
        val repository = SettingsRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val original = repository.readCopyDirectPosition()
        try {
            val saved = CopyDirectPosition(true, 0.25f, 0.8f)
            repository.persistCopyDirectPosition(saved)
            assertEquals(saved, repository.readCopyDirectPosition())
            repository.persistCopyDirectPosition(saved.copy(enabled = false))
            assertEquals(saved.copy(enabled = false), repository.readCopyDirectPosition())
        } finally {
            repository.persistCopyDirectPosition(original)
        }
    }
}
