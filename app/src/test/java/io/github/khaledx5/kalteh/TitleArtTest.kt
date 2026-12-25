package io.github.khaledx5.kalteh

import io.github.khaledx5.kalteh.domain.EatenFood
import io.github.khaledx5.kalteh.domain.Food
import io.github.khaledx5.kalteh.domain.Slot
import io.github.khaledx5.kalteh.domain.Variant
import io.github.khaledx5.kalteh.ui.titleArt
import org.junit.Assert.assertEquals
import org.junit.Test

class TitleArtTest {
    private fun slot(id: String, vararg foods: String) = Slot(id, id, 1, foods.map { Food("$id-$it", it, "1") })

    private val breakfast = Variant("v", "فطار", listOf(slot("a", "عيش بلدي", "عيش سياحي"), slot("b", "بيض", "فول")))

    @Test
    fun `the title of a meal shows a food from each part in turn`() {
        val expected = listOf(R.drawable.food_bread, R.drawable.food_egg, R.drawable.food_foul)
        assertEquals(expected, titleArt(breakfast))
    }

    @Test
    fun `what was eaten comes first and nothing is shown twice`() {
        val foul = EatenFood("b", "b-فول", "فول", "1")
        val expected = listOf(R.drawable.food_foul, R.drawable.food_bread, R.drawable.food_egg)
        assertEquals(expected, titleArt(breakfast, listOf(foul)))
    }

    @Test
    fun `a meal without foods has a title without pictures`() = assertEquals(emptyList<Int>(), titleArt(null))
}
