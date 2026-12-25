package com.example.ui

import androidx.compose.runtime.Immutable
import org.json.JSONObject

enum class ConnectionStatus(val label: String, val colorHex: Long) {
    CONNECTING("CONECTANDO", 0xFFFFD54F),
    CONNECTED("CONECTADO", 0xFF26F7B2),
    DISCONNECTED("DESCONECTADO", 0xFFFF4D5A)
}

enum class HudControlId(val label: String) {
    JOYSTICK("Joystick Virtual"),
    FIRE("Disparo"),
    DASH("Dash"),
    ABILITY("Habilidad"),
    RELOAD("Recarga")
}

@Immutable
data class HudControlPlacement(
    val offsetXdp: Float = 0f,
    val offsetYdp: Float = 0f,
    val scale: Float = 1.0f,
    val alpha: Float = 0.95f
) {
    fun sanitized(): HudControlPlacement = HudControlPlacement(
        offsetXdp = offsetXdp.takeIf { it.isFinite() }?.coerceIn(MIN_OFFSET_X, MAX_OFFSET_X) ?: 0f,
        offsetYdp = offsetYdp.takeIf { it.isFinite() }?.coerceIn(MIN_OFFSET_Y, MAX_OFFSET_Y) ?: 0f,
        scale = scale.takeIf { it.isFinite() }?.coerceIn(MIN_SCALE, MAX_SCALE) ?: 1.0f,
        alpha = alpha.takeIf { it.isFinite() }?.coerceIn(MIN_ALPHA, MAX_ALPHA) ?: 0.95f
    )

    companion object {
        const val MIN_OFFSET_X = -320f
        const val MAX_OFFSET_X = 320f
        const val MIN_OFFSET_Y = -220f
        const val MAX_OFFSET_Y = 220f
        const val MIN_SCALE = 0.65f
        const val MAX_SCALE = 1.45f
        const val MIN_ALPHA = 0.35f
        const val MAX_ALPHA = 1.0f
    }
}

@Immutable
data class HudControlsLayout(
    val placements: Map<HudControlId, HudControlPlacement> = defaultPlacements()
) {
    fun get(id: HudControlId): HudControlPlacement =
        (placements[id] ?: HudControlPlacement()).sanitized()

    fun update(id: HudControlId, transform: (HudControlPlacement) -> HudControlPlacement): HudControlsLayout {
        val next = placements.toMutableMap()
        next[id] = transform(get(id)).sanitized()
        return copy(placements = next)
    }

    fun toJson(): String {
        val root = JSONObject()
        HudControlId.entries.forEach { id ->
            val p = get(id)
            root.put(
                id.name,
                JSONObject().apply {
                    put("ox", p.offsetXdp.toDouble())
                    put("oy", p.offsetYdp.toDouble())
                    put("s", p.scale.toDouble())
                    put("a", p.alpha.toDouble())
                }
            )
        }
        return root.toString()
    }

    companion object {
        private fun defaultPlacements(): Map<HudControlId, HudControlPlacement> =
            HudControlId.entries.associateWith { HudControlPlacement() }

        fun default(): HudControlsLayout = HudControlsLayout(defaultPlacements())

        fun fromJson(raw: String?): HudControlsLayout {
            if (raw.isNullOrBlank()) return default()
            return try {
                val root = JSONObject(raw)
                val map = HudControlId.entries.associateWith { id ->
                    val o = root.optJSONObject(id.name)
                    if (o == null) {
                        HudControlPlacement()
                    } else {
                        HudControlPlacement(
                            offsetXdp = o.optDouble("ox", 0.0).toFloat(),
                            offsetYdp = o.optDouble("oy", 0.0).toFloat(),
                            scale = o.optDouble("s", 1.0).toFloat(),
                            alpha = o.optDouble("a", 0.95).toFloat()
                        ).sanitized()
                    }
                }
                HudControlsLayout(map)
            } catch (_: Exception) {
                default()
            }
        }
    }
}
