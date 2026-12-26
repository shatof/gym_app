package com.gymtracker.app.util

import java.text.Normalizer
import java.util.Locale

/**
 * Forme comparable d'un texte : sans accents, en minuscules, tirets et
 * apostrophes remplacés par des espaces, espaces multiples réduits.
 * « Élévations latérales » et « elevations laterales » deviennent identiques.
 */
fun String.normalizeForSearch(): String {
    val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
    return normalized
        .replace("\\p{M}+".toRegex(), "")
        .lowercase(Locale.ROOT)
        .replace("[-'’_/]".toRegex(), " ")
        .replace("\\s+".toRegex(), " ")
        .trim()
}

/** Recherche simple « contient » (notes, textes libres). */
fun matchesSearch(candidate: String, query: String): Boolean {
    if (query.isBlank()) return false
    return candidate.normalizeForSearch().contains(query.normalizeForSearch())
}

/**
 * Recherche tolérante aux fautes de frappe, pensée pour des noms courts
 * (exercices, séances). Chaque résultat reçoit un score : plus il est bas,
 * plus le résultat est pertinent. Les vraies correspondances passent
 * toujours devant les corrections de fautes.
 */
object FuzzySearch {
    const val EXACT = 0
    const val PREFIX = 1
    const val CONTAINS = 2
    const val WORD_PREFIXES = 3

    /** Score de base d'une correspondance obtenue en corrigeant des fautes */
    const val TYPO_BASE = 10

    /**
     * @return le score de [candidate] pour [query], ou null s'il ne correspond pas.
     */
    fun score(candidate: String, query: String): Int? {
        val q = query.normalizeForSearch()
        val c = candidate.normalizeForSearch()
        if (q.isEmpty() || c.isEmpty()) return null

        if (c == q) return EXACT
        if (c.startsWith(q)) return PREFIX
        if (c.contains(q)) return CONTAINS
        // « legpress » pour « Leg press »
        if (c.replace(" ", "").contains(q.replace(" ", ""))) return CONTAINS

        val queryWords = q.split(' ')
        val candidateWords = c.split(' ')

        // « curl inc » pour « Curl incliné » : chaque mot tapé commence un mot du nom
        if (queryWords.all { qw -> candidateWords.any { it.startsWith(qw) } }) return WORD_PREFIXES

        // Fautes de frappe : chaque mot tapé doit ressembler au début d'un mot du nom
        var typos = 0
        for (qw in queryWords) {
            val allowed = allowedTypos(qw.length)
            val best = candidateWords.minOf { prefixDistance(qw, it) }
            if (best > allowed) return null
            typos += best
        }
        return TYPO_BASE + typos
    }

    /**
     * Fautes tolérées selon la longueur du mot : aucune sur les mots très
     * courts (« dip », « leg »), sinon trop de faux positifs.
     */
    fun allowedTypos(length: Int): Int = when {
        length <= 3 -> 0
        length <= 5 -> 1
        else -> 2
    }

    /**
     * Nombre minimal de corrections pour que [typed] devienne le début de
     * [word] : la fin de [word] est gratuite, puisque l'utilisateur peut ne pas
     * avoir fini de taper. Les inversions de deux lettres comptent pour une
     * faute (« rwoing » → « rowing »).
     */
    fun prefixDistance(typed: String, word: String): Int {
        val d = editMatrix(typed, word)
        return d[typed.length].minOrNull() ?: typed.length
    }

    /** Distance d'édition entre deux textes complets (inversions comprises). */
    fun distance(a: String, b: String): Int = editMatrix(a, b)[a.length][b.length]

    private fun editMatrix(a: String, b: String): Array<IntArray> {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) {
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                d[i][j] = minOf(
                    d[i - 1][j] + 1,        // lettre en trop
                    d[i][j - 1] + 1,        // lettre oubliée
                    d[i - 1][j - 1] + cost  // lettre remplacée
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1) // lettres inversées
                }
            }
        }
        return d
    }
}

/** Correspondance tolérante aux fautes (titres de séances, noms d'exercices). */
fun fuzzyMatches(candidate: String, query: String): Boolean =
    query.isNotBlank() && FuzzySearch.score(candidate, query) != null

/** Trie [items] du plus au moins pertinent pour [query], en écartant les non-correspondants. */
fun <T> List<T>.rankedBySearch(query: String, key: (T) -> String): List<T> =
    mapIndexedNotNull { index, item ->
        FuzzySearch.score(key(item), query)?.let { Triple(item, it, index) }
    }
        .sortedWith(compareBy({ it.second }, { it.third }))
        .map { it.first }
