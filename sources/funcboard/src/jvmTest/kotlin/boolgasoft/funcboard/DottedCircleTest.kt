package boolgasoft.funcboard

import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The circle under the combining marks, and the layouts that have some. */
class DottedCircleTest {

    private val mDir = File("../funcboard-compose/src/commonMain/composeResources/files/layouts")
    private val mSource = LayoutSource { File(mDir, "$it.json").readText(Charsets.UTF_8) }

    private fun mark(name: String): String? =
        runBlocking { KeyboardLoader.load(mSource, name, KeyboardLoader.settingsOf()) }.circledMark()

    @Test
    fun aNoBreakSpaceTakesThePlaceOfTheCircle() {
        for (lMark in listOf("\u0E49", "\u093F", "\u064E")) {
            assertEquals("\u00A0$lMark", KeyDef.withoutDottedCircle(KeyDef.onDottedCircle(lMark)!!))
        }
        // not a mark, or the circle itself
        for (lText in listOf("a", "", "\u25CC", "\u25CCa", "\u0E01\u0E49")) {
            assertEquals(lText, KeyDef.withoutDottedCircle(lText))
        }
    }

    @Test
    fun onlyTheLayoutsWithMarksHaveOne() {
        assertEquals("\u25CC\u0E38", mark("layout-thai-th"))
        for (lName in listOf("layout-hindi-hi", "layout-arabic-ar", "layout-khmer-km_KH", "layout-slavonic-cu")) {
            assertEquals('\u25CC', mark(lName)?.first(), lName)
        }
        for (lName in listOf("layout-azerty-fr", "layout-qwerty-en_US")) {
            assertNull(mark(lName), lName)
        }
        val lMarked = mDir.list()!!.filter { it.startsWith("layout-") }.map { it.removeSuffix(".json") }
            .filter { mark(it) != null }.sorted()
        File("build/circled-layouts.txt").writeText(lMarked.joinToString("\n") { "$it ${mark(it)}" })
        assertEquals(25, lMarked.size, lMarked.toString())
    }
}
