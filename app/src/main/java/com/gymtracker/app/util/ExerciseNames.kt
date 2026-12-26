package com.gymtracker.app.util

/** Un nom d'exercice proposé pendant la saisie. */
data class ExerciseSuggestion(
    val name: String,
    /** Déjà utilisé dans tes séances (sinon : vient du catalogue) */
    val fromHistory: Boolean,
    /** Proposé en corrigeant une faute de frappe */
    val isTypoFix: Boolean
)

/** Verdict sur un nom d'exercice saisi, au moment de le valider. */
sealed interface ExerciseNameCheck {
    /** Le nom existe déjà, à la casse ou aux accents près : on garde l'orthographe connue. */
    data class Known(val canonical: String) : ExerciseNameCheck

    /** Le nom ressemble beaucoup à un nom connu : probablement une faute de frappe. */
    data class LikelyTypo(val suggestion: String) : ExerciseNameCheck

    /** Nom réellement nouveau. */
    data object New : ExerciseNameCheck
}

object ExerciseNames {

    /**
     * Suggestions pour [query], de la plus à la moins pertinente.
     * À pertinence égale : tes exercices favoris, puis ceux de ton historique,
     * puis le catalogue. Un même nom n'apparaît qu'une fois.
     */
    fun suggest(
        query: String,
        favorites: List<String>,
        history: List<String>,
        catalog: List<String>,
        exclude: Collection<String> = emptyList(),
        limit: Int = 6
    ): List<ExerciseSuggestion> {
        if (query.normalizeForSearch().length < 2) return emptyList()

        val excluded = exclude.map { it.normalizeForSearch() }.toSet()
        val seen = mutableSetOf<String>()
        val historyKeys = history.map { it.normalizeForSearch() }.toSet()

        data class Candidate(val name: String, val score: Int, val sourceRank: Int, val order: Int)

        val candidates = mutableListOf<Candidate>()
        var order = 0
        listOf(favorites to 0, history to 1, catalog to 2).forEach { (names, rank) ->
            names.forEach { name ->
                val key = name.normalizeForSearch()
                if (key.isNotEmpty() && key !in excluded && seen.add(key)) {
                    FuzzySearch.score(name, query)?.let { candidates += Candidate(name, it, rank, order++) }
                }
            }
        }

        return candidates
            .sortedWith(compareBy({ it.score }, { it.sourceRank }, { it.order }))
            .take(limit)
            .map {
                ExerciseSuggestion(
                    name = it.name,
                    fromHistory = it.name.normalizeForSearch() in historyKeys,
                    isTypoFix = it.score >= FuzzySearch.TYPO_BASE
                )
            }
    }

    /**
     * Vérifie un nom avant de créer l'exercice. Un exercice mal orthographié
     * (« Trictions ») créerait un historique séparé et casserait le suivi de
     * progression : on le détecte pour proposer le nom connu.
     *
     * @param known noms connus, du plus prioritaire (historique) au moins prioritaire (catalogue)
     */
    fun check(typed: String, known: List<String>): ExerciseNameCheck {
        val key = typed.normalizeForSearch()
        if (key.isEmpty()) return ExerciseNameCheck.New

        // Même nom à la casse / aux accents près : on reprend l'orthographe connue
        known.firstOrNull { it.normalizeForSearch() == key }?.let {
            return ExerciseNameCheck.Known(it)
        }

        // Nom très proche d'un nom connu : sans doute une faute de frappe
        val allowed = FuzzySearch.allowedTypos(key.length)
        if (allowed == 0) return ExerciseNameCheck.New
        var best: String? = null
        var bestDistance = Int.MAX_VALUE
        for (name in known) {
            val distance = FuzzySearch.distance(key, name.normalizeForSearch())
            if (distance < bestDistance) {
                best = name
                bestDistance = distance
            }
        }
        return if (best != null && bestDistance <= allowed) {
            ExerciseNameCheck.LikelyTypo(best)
        } else {
            ExerciseNameCheck.New
        }
    }
}
