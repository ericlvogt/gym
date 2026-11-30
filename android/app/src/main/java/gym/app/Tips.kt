package gym.app

/** Eric's notes, Setup steps and Cues for each Exercise, read from the bundled tips.md. */
class Tip(val notes: List<String>, val setup: List<String>, val cues: List<String>)

object Tips {
    private val link = Regex("""\[([^\]]+)]\([^)]+\)""")

    fun parse(md: String): Map<String, Tip> {
        val out = mutableMapOf<String, Tip>()
        // tips.md can have Windows line endings on this PC; the patterns below expect LF only.
        for (blk in md.replace("\r\n", "\n").split(Regex("(?m)^### ")).drop(1)) {
            val name = blk.substringBefore('\n').trim().lowercase()
            fun part(label: String): List<String> {
                val m = Regex("""\*\*""" + Regex.escape(label) + """[^\n]*\n((?:(?:- |\d+\. ).*\n?)+)""").find(blk) ?: return emptyList()
                return m.groupValues[1].trim().lines().map { it.trim().replace(Regex("""^(- |\d+\. )"""), "").replace(link, "$1") }
            }
            out[name] = Tip(part("Eric's notes:"), part("Setup"), part("Cues"))
        }
        return out
    }

    /** Tips are keyed by the routine name, which may run longer (e.g. "Cable woodchop, high to low"). */
    fun forExercise(all: Map<String, Tip>, name: String): Tip {
        val n = name.lowercase()
        all[n]?.let { return it }
        return all.entries.firstOrNull { it.key.startsWith(n.take(14)) || n.startsWith(it.key.take(14)) }?.value ?: Tip(emptyList(), emptyList(), emptyList())
    }
}
