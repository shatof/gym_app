package com.gymtracker.app.util

import kotlin.math.roundToInt

/**
 * Calculateur de disques : quels disques mettre pour atteindre une charge.
 *
 * Les calculs se font en « unités de 0,05 kg » (entiers) pour éviter les
 * erreurs d'arrondi des flottants (2.5 + 1.25 ...).
 */
object PlateCalculator {

    /** Disques disponibles en salle, du plus lourd au plus léger (kg) */
    val AVAILABLE_PLATES = listOf(20f, 15f, 10f, 5f, 2.5f, 1.25f)

    /** Barres proposées (kg). 0 = sans barre (ceinture de lestage, machine à disques...) */
    val BAR_CHOICES = listOf(20f, 15f, 10f, 0f)

    data class Result(
        /** Disques à charger (par côté si [perSide], sinon au total), du plus lourd au plus léger */
        val plates: List<Float>,
        /** true : les disques sont à mettre de chaque côté de la barre */
        val perSide: Boolean,
        /** Charge réellement obtenue avec ces disques (kg) */
        val achievedWeight: Float,
        /** true si la charge demandée est atteinte exactement */
        val isExact: Boolean,
        /** true si la charge demandée est inférieure au poids de la barre */
        val belowBar: Boolean
    )

    private fun units(kg: Float): Int = (kg * 20f).roundToInt()
    private fun kg(units: Int): Float = units / 20f

    /**
     * @param target charge totale voulue (kg)
     * @param barWeight poids de la barre (kg), 0 pour charger sans barre
     */
    fun calculate(
        target: Float,
        barWeight: Float,
        plates: List<Float> = AVAILABLE_PLATES
    ): Result {
        val perSide = barWeight > 0f
        val targetUnits = units(target.coerceAtLeast(0f))
        val barUnits = units(barWeight)

        if (targetUnits < barUnits) {
            return Result(emptyList(), perSide, barWeight, isExact = false, belowBar = true)
        }

        // Charge à répartir : moitié de chaque côté avec une barre, tout sinon
        var remaining = if (perSide) (targetUnits - barUnits) / 2 else targetUnits
        val chosen = mutableListOf<Float>()
        for (plate in plates.sortedDescending()) {
            val plateUnits = units(plate)
            if (plateUnits <= 0) continue
            while (remaining >= plateUnits) {
                chosen += plate
                remaining -= plateUnits
            }
        }

        val loadedUnits = chosen.sumOf { units(it) }
        val achievedUnits = if (perSide) barUnits + 2 * loadedUnits else loadedUnits
        return Result(
            plates = chosen,
            perSide = perSide,
            achievedWeight = kg(achievedUnits),
            isExact = achievedUnits == targetUnits,
            belowBar = false
        )
    }
}
