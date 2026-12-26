package com.gymtracker.app.data.model

/**
 * Modification d'un seul champ d'une série.
 *
 * L'interface envoie le champ modifié plutôt qu'une copie complète de la série :
 * le ViewModel peut ainsi cumuler plusieurs modifications rapprochées (reps puis
 * RIR, par exemple) au lieu que la seconde écrase la première avec des valeurs
 * périmées.
 */
sealed interface SetEdit {
    fun applyTo(set: ExerciseSet): ExerciseSet

    data class Weight(val value: Float) : SetEdit {
        override fun applyTo(set: ExerciseSet) = set.copy(weight = value)
    }

    data class Reps(val value: Int) : SetEdit {
        override fun applyTo(set: ExerciseSet) = set.copy(reps = value)
    }

    data class Miorep(val value: Int?) : SetEdit {
        override fun applyTo(set: ExerciseSet) = set.copy(miorep = value)
    }

    data class Rir(val value: Int?) : SetEdit {
        override fun applyTo(set: ExerciseSet) = set.copy(rir = value)
    }
}
