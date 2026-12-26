package com.gymtracker.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateCalculatorTest {

    @Test
    fun `100 kg sur barre de 20 donne 20 + 20 par cote`() {
        val r = PlateCalculator.calculate(100f, 20f)
        assertEquals(listOf(20f, 20f), r.plates)
        assertTrue(r.perSide)
        assertTrue(r.isExact)
    }

    @Test
    fun `charge avec petits disques`() {
        // (63.75 - 20) / 2 = 21.875 -> pas exact ; 62.5 -> 20 + 1.25 par côté
        val r = PlateCalculator.calculate(62.5f, 20f)
        assertEquals(listOf(20f, 1.25f), r.plates)
        assertTrue(r.isExact)
    }

    @Test
    fun `utilise 15 et 2,5`() {
        // (55 - 20) / 2 = 17.5 = 15 + 2.5
        val r = PlateCalculator.calculate(55f, 20f)
        assertEquals(listOf(15f, 2.5f), r.plates)
    }

    @Test
    fun `charge impossible exactement donne la valeur atteignable en dessous`() {
        val r = PlateCalculator.calculate(61f, 20f)
        assertFalse(r.isExact)
        assertEquals(60f, r.achievedWeight, 0.001f)
        assertEquals(listOf(20f), r.plates)
    }

    @Test
    fun `charge inferieure a la barre`() {
        val r = PlateCalculator.calculate(15f, 20f)
        assertTrue(r.belowBar)
        assertTrue(r.plates.isEmpty())
    }

    @Test
    fun `barre seule`() {
        val r = PlateCalculator.calculate(20f, 20f)
        assertTrue(r.plates.isEmpty())
        assertTrue(r.isExact)
    }

    @Test
    fun `sans barre tout est au total`() {
        // Tractions lestées 18.75 kg : 15 + 2.5 + 1.25
        val r = PlateCalculator.calculate(18.75f, 0f)
        assertFalse(r.perSide)
        assertEquals(listOf(15f, 2.5f, 1.25f), r.plates)
        assertTrue(r.isExact)
    }
}
