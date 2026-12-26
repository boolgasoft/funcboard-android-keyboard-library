package boolgasoft.funcboard

import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The hints of the real layouts, as the keyboard shows them. */
class KeyHintsTest {

    private val mDir = File("../funcboard-compose/src/commonMain/composeResources/files/layouts")
    private val mSource = LayoutSource { File(mDir, "$it.json").readText(Charsets.UTF_8) }

    private fun load(name: String): KeyboardDef =
        runBlocking { KeyboardLoader.load(mSource, name, KeyboardLoader.settingsOf()) }

    private fun shown(layout: KeyboardDef, shifted: Boolean, available: Set<Int>? = null): Map<String, String> =
        KeyHints.shown(layout, shifted, available).mapKeys { it.key.character!! }

    @Test
    fun theKeyWithNoOtherChoiceKeepsTheHint() {
        val lHints = shown(load("layout-azerty-fr"), false)
        assertEquals("@", lHints["q"])
        assertEquals("~", lHints["2"])
        // 9 has ( like k, and ^ like 6: 6 moves to |
        assertEquals("(", lHints["k"])
        assertEquals("^", lHints["9"])
        assertEquals("|", lHints["6"])
        assertEquals("_", lHints["a"])
        assertEquals("€", lHints["4"])
        assertEquals("é", lHints["e"])
    }

    @Test
    fun aKeyWithNothingLeftRepeatsAHint() {
        val lLayout = load("layout-azerty-fr")
        assertEquals("*", shown(lLayout, false)["8"])
        // a computer that types neither the fractions nor the superscripts
        val lHints = shown(lLayout, false, ((0x20 until 0x7F) + "€éèàùç".map { it.code }).toSet())
        assertEquals(listOf("%", "%", "#", "#", "!", "!"), listOf("5", "f", "3", "s", "1", "n").map { lHints[it] })
        assertEquals("é", lHints["e"])
    }

    @Test
    fun hintsFollowShiftAndTheHost() {
        val lLayout = load("layout-azerty-fr")
        assertEquals("É", shown(lLayout, true)["e"])
        assertEquals("|", shown(lLayout, false, (0x20 until 0x7F).toSet())["e"])
    }

    @Test
    fun thePopupStartsWithTheHint() {
        val lKeys = load("layout-azerty-fr").rows.flatten()
        fun popup(character: String, hint: String, case: String?): List<String?> =
            KeyHints.hintFirst(lKeys.first { it.character == character }.more, hint, case).map { it.character }
        assertEquals(listOf("~", "@", "²", "⅔"), popup("2", "~", null))
        assertEquals(listOf("_", "à", "â"), popup("a", "_", null).take(3))
        assertEquals("é", popup("e", "É", "fr").first())
    }

    /** Every key with variants has a hint, and one shown twice had no other choice. */
    @Test
    fun everyPopupIsAnnounced() {
        val lOut = StringBuilder()
        for (lName in mDir.list()!!.filter { it.startsWith("layout-") || it.startsWith("symbols-") }
            .map { it.removeSuffix(".json") }.sorted()) {
            val lLayout = load(lName)
            for (lShifted in listOf(false, true)) {
                val lHints = KeyHints.shown(lLayout, lShifted, null)
                val lUsed = lHints.values.toSet()
                val lKeys = lLayout.rows.flatten().filter { !it.isSpecial && it.character != null }
                val lVisible = lKeys.map { if (lShifted) it.withShift(lLayout.shiftCase()) else it }.map { it.character }
                val lRepeated = lHints.entries.groupBy({ it.value }, { it.key }).filterValues { it.size > 1 }
                for (lKey in lKeys) {
                    val lSource = if (lShifted) lKey.withShift(lLayout.shiftCase()) else lKey
                    val lAny = lSource.more.any { !it.isSpecial && it.character != lSource.character }
                    assertTrue(!lAny || lKey in lHints, "$lName $lShifted ${lKey.character}: no hint")
                }
                if (!lShifted) {
                    for ((lHint, lSame) in lRepeated) {
                        val lWithChoice = lSame.count { lKey ->
                            lKey.more.any { !it.isSpecial && it.character !in lUsed && it.character !in lVisible }
                        }
                        assertEquals(0, lWithChoice, "$lName: $lHint twice, although another one was free")
                    }
                }
                lOut.append("$lName $lShifted " + lHints.entries.joinToString(" ") { it.key.character + it.value } +
                        " repeated=${lRepeated.keys.joinToString("")}\n")
            }
        }
        File("build").mkdirs()
        File("build/key-hints.txt").writeText(lOut.toString(), Charsets.UTF_8)
    }

    @Test
    fun aHintIsInItsPopup() {
        val lMissing = mDir.list()!!.filter { it.startsWith("layout-") }.map { it.removeSuffix(".json") }.flatMap { lName ->
            load(lName).rows.flatten().flatMap { listOfNotNull(it, it.shifted) }
                .filter { lKey -> !lKey.isSpecial && lKey.hint != null && codePointsOf(lKey.hint).size == 1
                        && lKey.more.none { it.character == lKey.hint || it.label == lKey.hint } }
                .map { "$lName ${it.character} ${it.hint}" }
        }
        assertEquals(emptyList(), lMissing)
    }
}
