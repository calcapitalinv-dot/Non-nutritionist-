package com.example.plate

import android.content.Context
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt

data class ChildGrowthScores(
    val weightForHeight: Double?,
    val heightForAge: Double,
    val weightForAge: Double,
)

private data class Lms(val l: Double, val m: Double, val s: Double)

class ChildGrowthCalculator(context: Context) {
    private val weightForAge = readAgeTable(context, "weianthro.txt")
    private val heightForAge = readAgeTable(context, "lenanthro.txt")
    private val weightForLength = readMeasurementTable(context, "wflanthro.txt")
    private val weightForHeight = readMeasurementTable(context, "wfhanthro.txt")

    fun calculate(
        male: Boolean,
        ageMonths: Double,
        weightKg: Double,
        heightCm: Double,
        measuredAsLength: Boolean,
    ): ChildGrowthScores? {
        if (!ageMonths.isFinite() || ageMonths < 0.0 || ageMonths >= 60.0 ||
            !weightKg.isFinite() || weightKg <= 0.0 ||
            !heightCm.isFinite() || heightCm <= 0.0
        ) return null

        val ageDays = floor(ageMonths * DAYS_PER_MONTH + 0.5).toInt()
        val sex = if (male) MALE else FEMALE
        val weightLms = weightForAge[sex to ageDays] ?: return null
        val heightLms = heightForAge[sex to ageDays] ?: return null
        val standardHeight = when {
            ageDays < TWO_YEARS_IN_DAYS && !measuredAsLength -> heightCm + LENGTH_HEIGHT_CORRECTION_CM
            ageDays >= TWO_YEARS_IN_DAYS && measuredAsLength -> heightCm - LENGTH_HEIGHT_CORRECTION_CM
            else -> heightCm
        }

        val heightScore = lmsZScore(standardHeight, heightLms)
        val weightScore = lmsZScoreAdjusted(weightKg, weightLms)
        val whTable = if (ageDays < TWO_YEARS_IN_DAYS) weightForLength else weightForHeight
        val whLimits = if (ageDays < TWO_YEARS_IN_DAYS) 45.0..110.0 else 65.0..120.0
        val whLms = if (standardHeight in whLimits) {
            interpolatedLms(whTable[sex], standardHeight)
        } else {
            null
        }

        return ChildGrowthScores(
            weightForHeight = whLms?.let { lmsZScoreAdjusted(weightKg, it) },
            heightForAge = heightScore,
            weightForAge = weightScore,
        )
    }

    private fun readAgeTable(context: Context, file: String): Map<Pair<Int, Int>, Lms> =
        context.assets.open(file).bufferedReader().useLines { lines ->
            lines.drop(1).associate { line ->
                val columns = line.split('\t')
                (columns[0].toInt() to columns[1].toInt()) to Lms(
                    columns[2].toDouble(), columns[3].toDouble(), columns[4].toDouble(),
                )
            }
        }

    private fun readMeasurementTable(context: Context, file: String): Map<Int, Map<Int, Lms>> =
        context.assets.open(file).bufferedReader().useLines { lines ->
            lines.drop(1).groupBy { it.substringBefore('\t').toInt() }.mapValues { (_, rows) ->
                rows.associate { line ->
                    val columns = line.split('\t')
                    (columns[1].toDouble() * 10).roundToInt() to Lms(
                        columns[2].toDouble(), columns[3].toDouble(), columns[4].toDouble(),
                    )
                }
            }
        }

    private fun interpolatedLms(table: Map<Int, Lms>?, measureCm: Double): Lms? {
        table ?: return null
        val tenths = measureCm * 10.0
        val lowerIndex = floor(tenths + 1e-8).toInt()
        val fraction = tenths - lowerIndex
        val lower = table[lowerIndex] ?: return null
        if (fraction < 1e-8) return lower
        val upper = table[lowerIndex + 1] ?: return null
        return Lms(
            lower.l + fraction * (upper.l - lower.l),
            lower.m + fraction * (upper.m - lower.m),
            lower.s + fraction * (upper.s - lower.s),
        )
    }

    private fun lmsZScore(measure: Double, lms: Lms): Double {
        val raw = ((measure / lms.m).pow(lms.l) - 1.0) / (lms.s * lms.l)
        return round(raw * 100.0) / 100.0
    }

    private fun lmsZScoreAdjusted(measure: Double, lms: Lms): Double {
        val raw = ((measure / lms.m).pow(lms.l) - 1.0) / (lms.s * lms.l)
        fun measureAt(sd: Double) = lms.m * (1.0 + lms.l * lms.s * sd).pow(1.0 / lms.l)

        val adjusted = when {
            raw > 3.0 -> 3.0 + (measure - measureAt(3.0)) / (measureAt(3.0) - measureAt(2.0))
            raw < -3.0 -> -3.0 + (measure - measureAt(-3.0)) / (measureAt(-2.0) - measureAt(-3.0))
            else -> raw
        }
        return round(adjusted * 100.0) / 100.0
    }

    private companion object {
        const val MALE = 1
        const val FEMALE = 2
        const val DAYS_PER_MONTH = 30.4375
        const val TWO_YEARS_IN_DAYS = 731
        const val LENGTH_HEIGHT_CORRECTION_CM = 0.7
    }
}
