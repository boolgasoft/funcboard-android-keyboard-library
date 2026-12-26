package boolgasoft.funcboard

import kotlin.jvm.JvmStatic

/**
 * The hints a panel shows, in the top right corner of its character keys ([shown]): the more
 * characters are shown, the less they are searched for. So as many different ones as possible, and
 * every key with variants has one: a key whose variants are all shown elsewhere repeats one.
 *
 * A key can show the hint of its file, or any variant of its long press. When two keys want the
 * same character, the one with no other choice has it: @ stays on q, whose long press gives
 * nothing else, and 2, which also gives ~ and the superscript 2, shows ~. The popup of the variants
 * starts with the hint ([hintFirst]).
 */
object KeyHints {

    /**
     * The hint of each character key of [keyboard] that shows one, by its key at rest.
     *
     * @param shifted Shift is on: the keys as they are then, their variants in capitals too
     * @param available characters the host can type, or null when unknown
     */
    @JvmStatic
    fun shown(keyboard: KeyboardDef, shifted: Boolean, available: Set<Int>?): Map<KeyDef, String> {
        val lCase = keyboard.shiftCase()
        val lKeys = keyboard.rows.flatten().filter { !it.isSpecial && it.character != null }
        val lShown = lKeys.map { if (shifted) it.withShift(lCase) else it }
        val lVisible = lShown.mapNotNull { it.character }.toSet()
        // the other layer (Shift, page 2): one more gesture, so a last resort
        val lNear = lKeys.flatMap { listOf(it.character, it.withShift(lCase).character) }.toSet()
        // as the popup shows them: a key with a Shift version of its own brings its own variants
        val lVariants = lKeys.mapIndexed { lIdx, lKey ->
            variantsOf(lShown[lIdx], if (shifted && lKey.shifted == null) lCase else null)
        }
        val lTypable = lVariants.map { lList -> lList.filter { available == null || typable(it, available) } }
        val lChoices = lTypable.map { lList ->
            val lNew = lList.filter { it !in lVisible }
            lNew.filter { it !in lNear } + lNew.filter { it in lNear }
        }

        // A maximum matching between keys and characters, the keys with the fewest choices first:
        // a key without a free character asks those that hold its choices to take another one.
        val lHolder = HashMap<String, Int>()
        for (lIdx in lKeys.indices.sortedBy { lChoices[it].size }) {
            place(lIdx, lChoices, lHolder, HashSet())
        }
        val lResult = HashMap<KeyDef, String>()
        lHolder.forEach { (lHint, lIdx) -> lResult[lKeys[lIdx]] = lHint }
        // nothing left for these ones: shown twice rather than a popup that nothing announces
        for ((lIdx, lKey) in lKeys.withIndex()) {
            if (lKey !in lResult) {
                val lRepeated = lChoices[lIdx].firstOrNull() ?: lTypable[lIdx].firstOrNull() ?: lVariants[lIdx].firstOrNull()
                lRepeated?.let { lResult[lKey] = it }
            }
        }
        return lResult
    }

    /**
     * [variants], the one that [hint] shows first, the others in their order.
     *
     * @param case the language of the capitals the popup shows them in, or null
     */
    @JvmStatic
    fun hintFirst(variants: List<KeyDef>, hint: String?, case: String?): List<KeyDef> {
        val lIdx = variants.indexOfFirst {
            !it.isSpecial && hint != null && (if (case != null) it.toUpperCase(case) else it).character == hint
        }
        return if (lIdx <= 0) variants else listOf(variants[lIdx]) + variants.filterIndexed { lOther, _ -> lOther != lIdx }
    }

    /** Gives a character to the key [idx], if need be by moving other keys to another one. */
    private fun place(idx: Int, choices: List<List<String>>, holder: MutableMap<String, Int>,
                      tried: MutableSet<String>): Boolean {
        val lFree = choices[idx].firstOrNull { it !in holder }
        if (lFree != null) {
            holder[lFree] = idx
            return true
        }
        for (lChoice in choices[idx]) {
            if (tried.add(lChoice) && place(holder.getValue(lChoice), choices, holder, tried)) {
                holder[lChoice] = idx
                return true
            }
        }
        return false
    }

    /** The characters [key] can show, the best first: the hint of its file, its variants in their order. */
    private fun variantsOf(key: KeyDef, case: String?): List<String> =
        (listOfNotNull(key.hint?.ifEmpty { null }) + key.more.filter { !it.isSpecial }
            .mapNotNull { (if (case != null) it.toUpperCase(case) else it).character })
            .distinct().filter { it != key.character }

    private fun typable(text: String, available: Set<Int>): Boolean =
        codePointsOf(text).all { available.contains(it) }
}
