package it.giacomo.tachi.voice

/** Un comando capito da una frase. Nessuna dipendenza da Android: si prova con test automatici. */
sealed interface Command {
    /** «apri Spotify»: [name] è il nome detto, da cercare tra le app installate. */
    data class Open(val name: String) : Command

    /** «cruscotto»: torna Tachimetro a tutto schermo. */
    data object Dashboard : Command

    /** «chiudi» (name null, l'app che hai davanti) oppure «chiudi Spotify». */
    data class Close(val name: String?) : Command

    /** «chiudi Tachimetro»: chiede conferma. */
    data object CloseTachimetro : Command

    /** «tema notte», «tema giorno», «tema automatico». */
    data class Theme(val mode: String) : Command

    data object Status : Command
    data object Settings : Command
    data object Time : Command
    data object Unknown : Command
}

object CommandParser {
    private val WAKE = Regex("^(ehi|hey|hei|ei|e) (tachi|tacchi|taxi|ta chi)\\b")
    private val POLITE = Regex("\\b(per favore|per piacere|grazie)\\b")
    private val LEADING = Regex("^(puoi|potresti|vorrei|voglio|mi|ti prego di)\\s+")
    private val ARTICLES = setOf("il", "lo", "la", "i", "gli", "le", "l", "un", "una", "uno", "app", "applicazione", "di", "su", "questa", "quest")

    /** Minuscole, senza accenti né punteggiatura, spazi singoli. */
    fun normalize(s: String): String {
        val sb = StringBuilder(s.length)
        for (c in s.lowercase()) {
            sb.append(
                when (c) {
                    'à', 'á', 'â', 'ä' -> 'a'
                    'è', 'é', 'ê', 'ë' -> 'e'
                    'ì', 'í', 'î', 'ï' -> 'i'
                    'ò', 'ó', 'ô', 'ö' -> 'o'
                    'ù', 'ú', 'û', 'ü' -> 'u'
                    in 'a'..'z', in '0'..'9' -> c
                    else -> ' '
                },
            )
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    fun parse(text: String): Command {
        var t = normalize(text)
        t = t.replace(WAKE, "").replace(POLITE, "").replace(Regex("\\s+"), " ").trim()
        repeat(2) { t = t.replace(LEADING, "").trim() }
        if (t.isEmpty()) return Command.Unknown
        val words = t.split(" ")
        val first = words[0]
        val rest = cleanName(words.drop(1))

        // chiudere Tachimetro: sempre con conferma
        if ((first in CLOSE_VERBS || first == "esci") && (rest.contains("tachimetro") || rest == "tutto" || (first == "esci" && rest.isEmpty()))) {
            return Command.CloseTachimetro
        }
        if (t.contains("cruscotto") || t == "torna indietro" || t == "indietro" || t == "torna a tachimetro") return Command.Dashboard
        if (first in CLOSE_VERBS) return Command.Close(rest.ifEmpty { null })

        theme(t)?.let { return it }
        if (Regex("\\bche (ora|ore) (sono|e)\\b").containsMatchIn(t) || t == "ora esatta" || t == "che ora") return Command.Time
        if (t == "stato" || t == "pagina stato" || t.endsWith(" stato") && first in OPEN_VERBS) return Command.Status
        if (t == "impostazioni" || (first in OPEN_VERBS && (rest == "impostazioni" || rest == "impostazioni di tachimetro"))) return Command.Settings

        if (first in OPEN_VERBS) {
            return if (rest.isEmpty()) Command.Unknown else Command.Open(rest)
        }
        // due parole come «fammi vedere» o «metti su»
        if (words.size > 2 && "${words[0]} ${words[1]}" in OPEN_PHRASES) {
            val name = cleanName(words.drop(2))
            return if (name.isEmpty()) Command.Unknown else Command.Open(name)
        }
        return Command.Unknown
    }

    /** Risposta a «Chiudo Tachimetro?». */
    fun isYes(text: String): Boolean {
        val t = normalize(text)
        return Regex("\\b(si|chiudi|chiudilo|ok|okay|certo|confermo|va bene|esatto|vai)\\b").containsMatchIn(t) && !Regex("\\bno\\b").containsMatchIn(t)
    }

    private fun theme(t: String): Command? {
        val about = Regex("\\b(tema|modalita|schermo|colori)\\b").containsMatchIn(t)
        if (!about) return null
        return when {
            Regex("\\b(notte|notturn\\w*|scuro|scura)\\b").containsMatchIn(t) -> Command.Theme("night")
            Regex("\\b(giorno|diurn\\w*|chiaro|chiara)\\b").containsMatchIn(t) -> Command.Theme("day")
            Regex("\\bautomatic\\w*\\b").containsMatchIn(t) -> Command.Theme("auto")
            else -> null
        }
    }

    private fun cleanName(words: List<String>): String =
        words.dropWhile { it in ARTICLES }.joinToString(" ").trim()

    private val OPEN_VERBS = setOf("apri", "aprimi", "avvia", "lancia", "metti", "mostra", "mostrami")
    private val OPEN_PHRASES = setOf("fammi vedere", "metti su", "vai su", "passa a")
    private val CLOSE_VERBS = setOf("chiudi", "chiudere", "chiudimi", "spegni", "ferma", "togli")
}

/** Trova l'app installata più vicina al nome detto. */
object AppMatcher {
    /** [apps]: coppie pacchetto e nome visibile. Restituisce il pacchetto, o null se nessuna è abbastanza simile. */
    fun match(spoken: String, apps: List<Pair<String, String>>): String? {
        val s = CommandParser.normalize(spoken)
        if (s.isEmpty()) return null
        var best: String? = null
        var bestScore = 0.0
        for ((pkg, label) in apps) {
            val score = score(s, CommandParser.normalize(label))
            if (score > bestScore) {
                bestScore = score
                best = pkg
            }
        }
        return if (bestScore >= 0.72) best else null
    }

    fun score(spoken: String, label: String): Double {
        if (label.isEmpty()) return 0.0
        if (spoken == label) return 1.0
        val s2 = spoken.replace(" ", "")
        val l2 = label.replace(" ", "")
        if (s2 == l2) return 0.98
        if (label.startsWith("$spoken ") || spoken.startsWith("$label ")) return 0.9
        if (l2.length >= 4 && s2.length >= 4 && (l2.contains(s2) || s2.contains(l2))) return 0.82
        // parola per parola: «youtube» trova «YouTube Music» se non c'è di meglio
        val sw = spoken.split(" ")
        val lw = label.split(" ")
        val wordHit = sw.any { a -> a.length >= 4 && lw.any { b -> similarity(a, b) >= 0.8 } }
        val whole = similarity(s2, l2)
        return maxOf(whole, if (wordHit) 0.74 else 0.0)
    }

    /** 1 = uguali, 0 = del tutto diverse. */
    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        val d = levenshtein(a, b)
        return 1.0 - d.toDouble() / maxOf(a.length, b.length)
    }

    private fun levenshtein(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val tmp = prev; prev = cur; cur = tmp
        }
        return prev[b.length]
    }
}

/** Come Tachi dice l'ora. */
object SpokenTime {
    fun say(hour: Int, minute: Int): String {
        val h = when (hour) {
            0 -> "È mezzanotte"
            1, 13 -> "È l'una"
            else -> "Sono le $hour"
        }
        return when (minute) {
            0 -> if (hour == 0) "È mezzanotte" else "$h in punto"
            else -> "$h e $minute"
        }
    }
}

/** Quando la parola di attivazione è valida, secondo la sensibilità. */
object WakeRules {
    private val WORDS = listOf("tachi", "tacchi", "taxi", "ta chi")
    private val EXTRA = listOf("taki", "tacci", "tachy", "tazzi", "dacchi")

    /** Parole che il riconoscitore sul telefono può restituire, per sensibilità. */
    fun grammar(sensitivity: String): String {
        val base = listOf("ehi tachi", "ehi tacchi", "ehi taxi")
        val mid = base + listOf("hey tachi", "hey tacchi", "e tacchi", "ehi ta chi")
        val list = when (sensitivity) {
            "low" -> base
            "high" -> mid + listOf("tacchi", "taxi", "tachi")
            else -> mid
        } + "[unk]"
        return list.joinToString(prefix = "[", postfix = "]") { "\"$it\"" }
    }

    /** [partial]: frase ancora in corso. La bassa sensibilità vuole la frase finita e «ehi» davanti. */
    fun isWake(text: String, partial: Boolean, sensitivity: String): Boolean {
        val t = CommandParser.normalize(text)
        if (t.isEmpty()) return false
        return when (sensitivity) {
            "low" -> !partial && Regex("\\b(ehi|hey|hei) (tachi|tacchi|taxi|ta chi)\\b").containsMatchIn(t)
            "high" -> (WORDS + EXTRA).any { t.contains(it) }
            else -> WORDS.any { t.contains(it) }
        }
    }
}
