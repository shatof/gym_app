package com.gymtracker.app.util

import com.gymtracker.app.data.SettingsManager
import com.gymtracker.app.data.SettingsManager.Companion.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseSearchTest {

    private val catalog = SettingsManager.ALL_EXERCISES

    private fun suggest(query: String, history: List<String> = emptyList()) =
        ExerciseNames.suggest(
            query = query,
            favorites = SettingsManager.DEFAULT_EXERCISES,
            history = history,
            catalog = catalog
        )

    // ── Fautes de frappe ──────────────────────────────────────────────

    @Test
    fun trictionsFindsTractions() {
        val results = suggest("trictions")
        assertEquals("Tractions", results.first().name)
        assertTrue(results.first().isTypoFix)
    }

    @Test
    fun commonTyposStillFindTheExercise() {
        // faute au milieu, lettres inversées, lettre oubliée, saisie partielle fautive
        assertTrue(suggest("devlopé").any { it.name.startsWith("Développé") })
        assertTrue(suggest("crul").any { it.name.startsWith("Curl") })
        assertTrue(suggest("rwoing").any { it.name.startsWith("Rowing") })
        assertTrue(suggest("elevasions").any { it.name.startsWith("Élévations") })
        assertTrue(suggest("trict").any { it.name.startsWith("Tractions") })
    }

    @Test
    fun accentsAndCaseAreIgnored() {
        assertEquals("Élévations latérales", suggest("elevations lat").first().name)
        assertEquals("Écarté poulie", suggest("ecarte poulie").first().name)
    }

    @Test
    fun wordsCanBeTypedInAnyOrderOrPartially() {
        assertTrue(suggest("curl inc").any { it.name == "Curl incliné" })
        assertTrue(suggest("legpress").any { it.name == "Leg press" })
    }

    // ── Pertinence ────────────────────────────────────────────────────

    @Test
    fun realMatchesComeBeforeTypoFixes() {
        val results = suggest("curl")
        assertTrue(results.isNotEmpty())
        assertTrue("Pas de correction quand le mot existe : $results", results.none { it.isTypoFix })
    }

    @Test
    fun historyComesBeforeCatalogAtEqualRelevance() {
        val results = suggest("tractions l", history = listOf("Tractions lestées"))
        assertEquals("Tractions lestées", results.first().name)
        assertTrue(results.first().fromHistory)
    }

    @Test
    fun shortWordsDoNotGetFuzzyMatched() {
        // « dips » ne doit pas devenir « Hip thrust »
        assertTrue(suggest("dips").none { it.name.startsWith("Hip") })
        // trois lettres : préfixe exact uniquement
        assertTrue(suggest("lef").none { it.name.startsWith("Leg") })
    }

    @Test
    fun unrelatedQueryFindsNothing() {
        assertTrue(suggest("zzzzzz").isEmpty())
    }

    // ── Vérification à la création ────────────────────────────────────

    @Test
    fun typoIsDetectedBeforeCreatingADuplicate() {
        assertEquals(ExerciseNameCheck.LikelyTypo("Tractions"), ExerciseNames.check("Trictions", catalog))
        assertEquals(
            ExerciseNameCheck.LikelyTypo("Tractions lestées"),
            ExerciseNames.check("Tractions lestee", listOf("Tractions lestées") + catalog)
        )
    }

    @Test
    fun knownNameKeepsItsSpelling() {
        assertEquals(ExerciseNameCheck.Known("Tractions"), ExerciseNames.check("tractions", catalog))
        assertEquals(ExerciseNameCheck.Known("Élévations latérales"), ExerciseNames.check("elevations laterales", catalog))
    }

    @Test
    fun legitimateDistinctExercisesAreNotFlaggedAsTypos() {
        // « Back squat » et « Hack squat » ne diffèrent que d'une lettre, mais existent tous les deux
        assertEquals(ExerciseNameCheck.Known("Back squat"), ExerciseNames.check("Back squat", catalog))
        assertEquals(ExerciseNameCheck.New, ExerciseNames.check("Mon exercice perso", catalog))
    }

    // ── Catalogue ─────────────────────────────────────────────────────

    @Test
    fun catalogIsLargeAndHasNoDuplicates() {
        assertTrue("Catalogue trop petit : ${catalog.size}", catalog.size >= 150)
        val all = SettingsManager.EXERCISE_CATALOG.values.flatten()
        val duplicates = all.groupBy { it.normalizeForSearch() }.filterValues { it.size > 1 }.keys
        assertTrue("Doublons : $duplicates", duplicates.isEmpty())
    }

    @Test
    fun defaultsAndRealLifeExercisesAreInTheCatalog() {
        val known = catalog.map { it.normalizeForSearch() }.toSet()
        val expected = SettingsManager.DEFAULT_EXERCISES + listOf(
            "Bayesian curl", "Squat pendule", "Banc lombaires", "Rowing machine",
            "Écarté poulie", "Crunch poulie", "Tractions lestées", "Dips"
        )
        val missing = expected.filter { it.normalizeForSearch() !in known }
        assertTrue("Absents du catalogue : $missing", missing.isEmpty())
    }

    @Test
    fun muscleGroupsAreDetectedForCatalogAndCustomNames() {
        assertEquals(MuscleGroup.BACK, SettingsManager.getMuscleGroup("Banc lombaires"))
        assertEquals(MuscleGroup.LEGS, SettingsManager.getMuscleGroup("Squat pendule"))
        assertEquals(MuscleGroup.BICEPS, SettingsManager.getMuscleGroup("Bayesian curl"))
        // sans accents
        assertEquals(MuscleGroup.CHEST, SettingsManager.getMuscleGroup("Ecarte poulie"))
        // variante personnelle : le nom le plus spécifique l'emporte
        assertEquals(MuscleGroup.LEGS, SettingsManager.getMuscleGroup("Leg curl allongé unilatéral"))
        assertEquals(MuscleGroup.BACK, SettingsManager.getMuscleGroup("Tractions lestées pronation"))
        assertFalse(SettingsManager.getMuscleGroup("Extension lombaires") == MuscleGroup.TRICEPS)
    }
}
