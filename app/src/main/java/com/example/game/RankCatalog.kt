package com.example.game

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class RankTier(
    val id: String,
    val name: String,
    val minPoints: Long,
    val colorHex: Long,
    val description: String
)

@Immutable
data class RankProgress(
    val current: RankTier,
    val next: RankTier?,
    val points: Long,
    val progressToNext: Float,
    val pointsNeededForNext: Long
)

/**
 * Competitive Rank progression & monthly season helpers for Cyberclub Duel.
 */
object RankCatalog {
    val tiers: List<RankTier> = listOf(
        RankTier("bronce", "Bronce", 0L, 0xFFCD7F32, "Inicio en la arena cibernética"),
        RankTier("plata", "Plata", 150L, 0xFFC0D0E0, "Duelista constante en ascenso"),
        RankTier("oro", "Oro", 350L, 0xFFFFD54F, "Control sólido y buena puntería"),
        RankTier("platino", "Platino", 600L, 0xFF38BDF8, "Jugador táctico de alto nivel"),
        RankTier("diamante", "Diamante", 900L, 0xFF00E5FF, "Élite veloz de la clasificación"),
        RankTier("maestro", "Maestro", 1300L, 0xFFB54CFF, "Dominador indiscutible del duelo"),
        RankTier("leyenda", "Cyber Leyenda", 1800L, 0xFFFF2E4D, "La cima del ranking mensual")
    )

    fun currentMonthKey(nowMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
        return sdf.format(Date(nowMs))
    }

    fun formatMonthSpanish(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val year = parts[0]
        val monthName = when (parts[1]) {
            "01" -> "Enero"
            "02" -> "Febrero"
            "03" -> "Marzo"
            "04" -> "Abril"
            "05" -> "Mayo"
            "06" -> "Junio"
            "07" -> "Julio"
            "08" -> "Agosto"
            "09" -> "Septiembre"
            "10" -> "Octubre"
            "11" -> "Noviembre"
            "12" -> "Diciembre"
            else -> parts[1]
        }
        return "$monthName $year"
    }

    fun rankFor(points: Long): RankTier {
        val safe = points.coerceAtLeast(0L)
        return tiers.lastOrNull { safe >= it.minPoints } ?: tiers.first()
    }

    fun progressFor(points: Long): RankProgress {
        val safe = points.coerceAtLeast(0L)
        val idx = tiers.indexOfLast { safe >= it.minPoints }.coerceAtLeast(0)
        val current = tiers[idx]
        val next = tiers.getOrNull(idx + 1)
        if (next == null) {
            return RankProgress(
                current = current,
                next = null,
                points = safe,
                progressToNext = 1f,
                pointsNeededForNext = 0L
            )
        }
        val span = (next.minPoints - current.minPoints).coerceAtLeast(1L)
        val gained = (safe - current.minPoints).coerceAtLeast(0L)
        val needed = (next.minPoints - safe).coerceAtLeast(0L)
        return RankProgress(
            current = current,
            next = next,
            points = safe,
            progressToNext = (gained.toFloat() / span.toFloat()).coerceIn(0f, 1f),
            pointsNeededForNext = needed
        )
    }

    fun rankPointsForMatch(won: Boolean, isDraw: Boolean, eliminations: Int): Long {
        val base = when {
            won -> 35L
            isDraw -> 12L
            else -> 4L
        }
        val elimBonus = eliminations.coerceIn(0, 6).toLong() * 3L
        return base + elimBonus
    }
}
