package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.data.DiaryStore
import java.io.File
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DiaryStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `without a file the app starts empty and asks for the role`() {
        val diary = DiaryStore(File(folder.root, "diary.json")).load().value
        assertNull(diary.settings.role)
        assertTrue(diary.plan.meals.isEmpty())
    }
}
