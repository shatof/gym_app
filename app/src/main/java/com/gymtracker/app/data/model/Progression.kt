package com.gymtracker.app.data.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// ────────────────────────────────────────────────────────────────
// Historique d'un exercice, séance par séance
// ────────────────────────────────────────────────────────────────

/**
 * Une série historique d'un exercice, accompagnée du contexte de sa séance.
 * Permet de ne comparer que des séances du même type (ex. « Pec » avec « Pec »).
 */
data class HistoricalSet(
    val workoutId: Long,
    val workoutDate: Long,
    val workoutName: String,
    val templateId: Long?,
    val setNumber: Int,
    val reps: Int,
    val weight: Float,
    val miorep: Int?,
    val rir: Int?,
    val isCompleted: Boolean
)

/**
 * Identifie le « type » de séance courant : on cherche en priorité l'historique
 * des séances issues du même template, sinon du même nom.
 */
data class SessionContext(
    val workoutId: Long = -1L,
    val templateId: Long? = null,
    val name: String = ""
) {
    /** Vrai si la séance décrite appartient au même type que celle-ci. */
    fun matches(otherTemplateId: Long?, otherName: String): Boolean {
        // Meme template : correspondance certaine
        if (templateId != null && otherTemplateId != null && templateId == otherTemplateId) return true
        // Sinon meme nom de seance : couvre les seances d'avant l'ajout du templateId,
        // les donnees importees et les templates recrees
        if (name.isNotBlank() && name.equals(otherName, ignoreCase = true)) return true
        return false
    }

    /** Vrai si on sait sur quoi filtrer (sinon on prend tout l'historique). */
    val isTyped: Boolean get() = templateId != null || name.isNotBlank()
}

/** Performance d'un exercice sur une séance donnée. */
data class ExerciseSessionPerformance(
    val workoutId: Long,
    val date: Long,
    val sessionName: String,
    /** La séance est du même type que la séance courante */
    val sameContext: Boolean,
    val sets: List<HistoricalSet>
) {
    /** Séries retenues pour l'analyse : les séries validées, à défaut toutes celles remplies. */
    private val analysed: List<HistoricalSet> =
        sets.filter { it.isCompleted && (it.weight > 0f || it.reps > 0) }
            .ifEmpty { sets.filter { it.weight > 0f || it.reps > 0 } }

    val plannedCount: Int = sets.size
    val completedCount: Int = sets.count { it.isCompleted }

    val completionRate: Float =
        if (plannedCount == 0) 0f else completedCount.toFloat() / plannedCount

    val allCompleted: Boolean = plannedCount > 0 && completedCount == plannedCount

    val topWeight: Float = analysed.maxOfOrNull { it.weight } ?: 0f

    val bestSet: HistoricalSet? =
        analysed.maxByOrNull { calculate1RM(it.weight, it.reps, it.miorep) }

    val best1RM: Float =
        analysed.maxOfOrNull { calculate1RM(it.weight, it.reps, it.miorep) } ?: 0f

    val totalVolume: Float =
        analysed.sumOf { (it.weight * calculateEffectiveReps(it.reps, it.miorep)).toDouble() }.toFloat()

    val totalEffectiveReps: Float =
        analysed.sumOf { calculateEffectiveReps(it.reps, it.miorep).toDouble() }.toFloat()

    /** RIR moyen des séries où il a été renseigné (null si jamais renseigné). */
    val avgRir: Float? =
        analysed.mapNotNull { it.rir }.takeIf { it.isNotEmpty() }?.average()?.toFloat()

    /** RIR de la série la plus dure (le plus petit renseigné). */
    val minRir: Int? = analysed.mapNotNull { it.rir }.minOrNull()

    /** Reps de la meilleure série, utilisées comme objectif de reps. */
    val referenceReps: Int = bestSet?.reps ?: 0

    /** Résumé lisible : « 60×8 · 60×8 · 57.5×7 » ou « 3 × 60×8 ». */
    fun summary(): String {
        if (analysed.isEmpty()) return "—"
        val labels = analysed.map { set ->
            val mio = set.miorep?.takeIf { it > 0 }?.let { "+${it}mio" } ?: ""
            "${formatKg(set.weight)}×${set.reps}$mio"
        }
        return if (labels.size > 1 && labels.distinct().size == 1) {
            "${labels.size} × ${labels.first()}"
        } else {
            labels.joinToString(" · ")
        }
    }
}

// ────────────────────────────────────────────────────────────────
// Moteur de suggestion
// ────────────────────────────────────────────────────────────────

enum class ProgressionTrend {
    /** Jamais fait : aucune référence */
    FIRST_TIME,

    /** On monte la charge */
    PROGRESS,

    /** On reste au même poids (consolidation) */
    HOLD,

    /** Stagnation installée : délestage volontaire */
    STAGNATION,

    /** Perf en baisse par rapport à la séance précédente */
    REGRESSION,

    /** Reprise après une coupure */
    RETURN
}

object ProgressionEngine {

    /** Nombre de séances sans record avant de parler de stagnation */
    const val STAGNATION_MIN_SESSIONS = 3

    /** Ancienneté minimale du dernier record pour parler de stagnation */
    const val STAGNATION_MIN_DAYS = 21

    /** Au-delà de ce délai sans faire l'exercice, on parle de reprise */
    const val LAYOFF_DAYS = 21

    /** Marge sous laquelle deux 1RM estimés sont considérés équivalents */
    const val PLATEAU_TOLERANCE = 0.01f

    private const val DAY_MS = 86_400_000L

    /**
     * Calcule la suggestion pour la prochaine séance d'un exercice.
     *
     * @param history séances passées du même exercice, **de la plus récente à la plus ancienne**
     * @param incrementKg pas de charge configuré par l'utilisateur
     * @param useRir false si le suivi du RIR est désactivé : le RIR éventuellement
     *   présent en base est alors ignoré et n'apparaît dans aucun texte
     */
    fun advise(
        history: List<ExerciseSessionPerformance>,
        incrementKg: Float,
        now: Long = System.currentTimeMillis(),
        useRir: Boolean = true
    ): LoadSuggestion? {
        val last = history.firstOrNull() ?: return null
        // RIR retenu pour la décision (null = on raisonne sans)
        val lastRir: Float? = if (useRir) last.avgRir else null
        if (last.topWeight <= 0f && last.totalEffectiveReps <= 0f) return null

        val step = if (incrementKg > 0f) incrementKg else 1.25f
        val base = last.topWeight
        val prev = history.getOrNull(1)
        val daysSinceLast = ((now - last.date) / DAY_MS).toInt()

        val reference = last.sessionName
            .takeIf { last.sameContext && it.isNotBlank() }
            ?.let { "Dernier $it" }
            ?: "Dernière fois"
        val lastLabel = buildString {
            append(reference)
            append(if (daysSinceLast <= 0) " (aujourd'hui)" else " (il y a $daysSinceLast j)")
            append(" : ").append(last.summary())
            lastRir?.let { append(" · RIR ").append(formatRir(it)) }
        }

        val stagnation = stagnationCount(history)
        val daysSinceProgress = daysSinceLastProgress(history, stagnation, now)

        fun suggest(
            trend: ProgressionTrend,
            weight: Float,
            reason: String,
            detail: String,
            targetReps: Int? = last.referenceReps.takeIf { it > 0 }
        ) = LoadSuggestion(
            suggestedWeight = roundToStep(weight, step),
            reason = reason,
            isProgression = trend == ProgressionTrend.PROGRESS,
            trend = trend,
            suggestedReps = targetReps,
            detail = detail,
            lastSessionSummary = lastLabel,
            daysSinceLast = daysSinceLast,
            stagnationSessions = stagnation,
            usedRir = lastRir != null,
            sameSessionType = last.sameContext
        )

        // 0. Exercice au poids du corps (aucune charge) : on progresse en répétitions
        if (base <= 0f) {
            val reps = last.referenceReps
            val rir = lastRir
            val canAddRep = last.allCompleted && (rir == null || rir >= 1f)
            return suggest(
                if (canAddRep) ProgressionTrend.PROGRESS else ProgressionTrend.HOLD,
                0f,
                if (canAddRep) "+1 rep" else "mêmes reps",
                if (canAddRep) "Exercice au poids du corps : ajoute une répétition."
                else "Exercice au poids du corps : consolide ce volume avant d'ajouter une répétition.",
                targetReps = (if (canAddRep) reps + 1 else reps).takeIf { it > 0 }
            )
        }

        // 1. Reprise après une coupure : on repart légèrement en dessous
        if (daysSinceLast >= LAYOFF_DAYS) {
            return suggest(
                ProgressionTrend.RETURN,
                base * 0.92f,
                "reprise",
                "$daysSinceLast jours sans cet exercice : repars ~8 % en dessous pour une séance de reprise."
            )
        }

        // 2. Séance précédente écourtée : rien à conclure, on refait le même travail
        if (last.plannedCount > 0 && last.completionRate < 0.6f) {
            return suggest(
                ProgressionTrend.HOLD,
                base,
                "même poids",
                "Dernière fois : ${last.completedCount}/${last.plannedCount} séries validées seulement. Refais la séance en entier avant de monter."
            )
        }

        // 3. Perf en nette baisse par rapport à la séance d'avant
        if (prev != null && prev.best1RM > 0f && last.best1RM < prev.best1RM * 0.95f) {
            return suggest(
                ProgressionTrend.REGRESSION,
                base,
                "même poids",
                "1RM estimé en baisse (${formatKg(last.best1RM)} kg contre ${formatKg(prev.best1RM)} kg) : garde la charge, surveille sommeil et alimentation."
            )
        }

        // 4. Stagnation installée
        if (stagnation >= STAGNATION_MIN_SESSIONS && daysSinceProgress >= STAGNATION_MIN_DAYS) {
            val rirAtPlateau = lastRir
            return if (rirAtPlateau != null && rirAtPlateau >= 2f) {
                suggest(
                    ProgressionTrend.PROGRESS,
                    base + 2 * step,
                    "+${formatKg(2 * step)} kg",
                    "Aucun record depuis $stagnation séances ($daysSinceProgress j), mais RIR ${formatRir(rirAtPlateau)} : tu gardes trop de marge, ose la charge."
                )
            } else {
                suggest(
                    ProgressionTrend.STAGNATION,
                    base * 0.9f,
                    "délestage −10 %",
                    "Stagnation : $stagnation séances sans record ($daysSinceProgress j). Allège 10 % une séance, ajoute des reps, puis remonte par paliers.",
                    targetReps = last.referenceReps.takeIf { it > 0 }?.plus(2)
                )
            }
        }

        // 5. Décision sur le RIR de la dernière séance
        val avgRir = lastRir
        if (avgRir != null) {
            return when {
                avgRir >= 3f -> suggest(
                    ProgressionTrend.PROGRESS,
                    base + 2 * step,
                    "+${formatKg(2 * step)} kg",
                    "RIR moyen ${formatRir(avgRir)} : beaucoup trop de marge, double le palier."
                )

                avgRir >= 1.5f -> suggest(
                    ProgressionTrend.PROGRESS,
                    base + step,
                    "+${formatKg(step)} kg",
                    "RIR moyen ${formatRir(avgRir)} : marge confortable, monte d'un palier."
                )

                avgRir >= 0.5f -> if (last.allCompleted) {
                    suggest(
                        ProgressionTrend.PROGRESS,
                        base + step,
                        "+${formatKg(step)} kg",
                        "RIR moyen ${formatRir(avgRir)} et toutes les séries validées : un palier."
                    )
                } else {
                    suggest(
                        ProgressionTrend.HOLD,
                        base,
                        "même poids",
                        "RIR moyen ${formatRir(avgRir)} avec des séries manquées : consolide avant de monter."
                    )
                }

                else -> suggest(
                    ProgressionTrend.HOLD,
                    base,
                    "même poids, +1 rep",
                    "RIR ${formatRir(avgRir)} : tu étais à l'échec. Garde la charge et gagne une répétition.",
                    targetReps = last.referenceReps.takeIf { it > 0 }?.plus(1)
                )
            }
        }

        // 6. Pas de RIR renseigné : on retombe sur la complétion et le volume
        val volumeProgress = prev == null || last.totalVolume >= prev.totalVolume
        return if (last.allCompleted && volumeProgress) {
            suggest(
                ProgressionTrend.PROGRESS,
                base + step,
                "+${formatKg(step)} kg",
                if (useRir) "Toutes les séries validées. Renseigne le RIR pour affiner la suggestion."
                else "Toutes les séries validées : un palier."
            )
        } else {
            suggest(
                ProgressionTrend.HOLD,
                base,
                "même poids",
                if (last.allCompleted) "Volume en baisse : refais au moins la même chose."
                else "Séries manquées la dernière fois : reste sur cette charge."
            )
        }
    }

    /**
     * Nombre de séances récentes consécutives sans nouveau record de 1RM estimé.
     * [history] est ordonné de la plus récente à la plus ancienne.
     */
    fun stagnationCount(history: List<ExerciseSessionPerformance>): Int {
        var count = 0
        for (i in history.indices) {
            val bestBefore = history.drop(i + 1).maxOfOrNull { it.best1RM } ?: 0f
            if (bestBefore <= 0f) break
            if (history[i].best1RM > bestBefore * (1f + PLATEAU_TOLERANCE)) break
            count++
        }
        return count
    }

    /** Jours écoulés depuis la dernière séance qui a battu un record. */
    private fun daysSinceLastProgress(
        history: List<ExerciseSessionPerformance>,
        stagnation: Int,
        now: Long
    ): Int {
        if (stagnation <= 0 || history.isEmpty()) return 0
        val lastProgressSession = history.getOrNull(stagnation) ?: history.last()
        return ((now - lastProgressSession.date) / DAY_MS).toInt()
    }

    /** Arrondit sur la grille du pas de charge. */
    fun roundToStep(weight: Float, step: Float): Float {
        val grid = if (step > 0f) step else 1.25f
        val rounded = (weight / grid).roundToInt() * grid
        return if (rounded <= 0f) weight else (rounded * 100).roundToInt() / 100f
    }
}

/** Formate un poids sans décimale inutile. */
fun formatKg(value: Float): String =
    if (abs(value - value.roundToInt()) < 0.01f) value.roundToInt().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

/** Formate un RIR moyen (une décimale au maximum). */
fun formatRir(value: Float): String =
    if (abs(value - value.roundToInt()) < 0.05f) value.roundToInt().toString()
    else String.format(Locale.US, "%.1f", value)
