package com.example.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class CollisionPoint(val x: Float, val z: Float, val hit: Boolean)

/**
 * Collision resolver fixing wall snagging, corner clipping, and high-speed bolt tunneling.
 */
object CollisionEngine {

    /**
     * Resolves player circle against arena walls and every AABB obstacle using iterative push-out
     * so diagonal movement slides smoothly along cover edges.
     */
    fun resolveCirclePosition(
        x: Float,
        z: Float,
        radius: Float = ArenaConfig.PLAYER_RADIUS,
        obstacles: List<ArenaObstacle> = ArenaLayout.standardObstacles,
        arenaHalfSize: Float = ArenaConfig.ARENA_HALF_SIZE
    ): Pair<Float, Float> {
        var rx = if (x.isFinite()) x else 0f
        var rz = if (z.isFinite()) z else 0f
        val maxCoord = max(0.5f, arenaHalfSize - radius)

        // Two passes handle corner intersections where two obstacles or obstacle + wall overlap
        repeat(2) {
            rx = rx.coerceIn(-maxCoord, maxCoord)
            rz = rz.coerceIn(-maxCoord, maxCoord)

            for (obs in obstacles) {
                val closestX = rx.coerceIn(obs.minX, obs.maxX)
                val closestZ = rz.coerceIn(obs.minZ, obs.maxZ)
                val dx = rx - closestX
                val dz = rz - closestZ
                val distSq = dx * dx + dz * dz

                if (distSq < radius * radius) {
                    if (distSq > 1e-6f) {
                        val dist = sqrt(distSq)
                        val overlap = radius - dist
                        rx += (dx / dist) * overlap
                        rz += (dz / dist) * overlap
                    } else {
                        // Circle center is inside the box; push out along minimum penetration axis
                        val penLeft = abs(rx - obs.minX)
                        val penRight = abs(obs.maxX - rx)
                        val penTop = abs(rz - obs.minZ)
                        val penBottom = abs(obs.maxZ - rz)
                        val minPen = min(min(penLeft, penRight), min(penTop, penBottom))
                        when (minPen) {
                            penLeft -> rx = obs.minX - radius
                            penRight -> rx = obs.maxX + radius
                            penTop -> rz = obs.minZ - radius
                            else -> rz = obs.maxZ + radius
                        }
                    }
                }
            }
        }

        return Pair(rx.coerceIn(-maxCoord, maxCoord), rz.coerceIn(-maxCoord, maxCoord))
    }

    /**
     * Prevents two combatants from overlapping inside the same space.
     */
    fun resolveActorSeparation(
        ax: Float,
        az: Float,
        bx: Float,
        bz: Float,
        radius: Float = ArenaConfig.PLAYER_RADIUS
    ): Pair<Pair<Float, Float>, Pair<Float, Float>> {
        val minDist = radius * 2f
        val dx = bx - ax
        val dz = bz - az
        val distSq = dx * dx + dz * dz
        if (distSq >= minDist * minDist) {
            return Pair(Pair(ax, az), Pair(bx, bz))
        }
        val dist = if (distSq > 1e-6f) sqrt(distSq) else 0f
        val nx = if (dist > 1e-6f) dx / dist else 0f
        val nz = if (dist > 1e-6f) dz / dist else -1f
        val halfPush = (minDist - dist) * 0.5f
        return Pair(
            resolveCirclePosition(ax - nx * halfPush, az - nz * halfPush),
            resolveCirclePosition(bx + nx * halfPush, bz + nz * halfPush)
        )
    }

    /**
     * Swept segment-vs-AABB slab intersection returning entry t in [0, 1], or null if no hit.
     * Eliminates projectile tunneling through thin cover walls at low frame rates.
     */
    fun segmentIntersectsAabb(
        x0: Float,
        z0: Float,
        x1: Float,
        z1: Float,
        obs: ArenaObstacle,
        expandRadius: Float = ArenaConfig.PROJECTILE_RADIUS
    ): Float? {
        val minX = obs.minX - expandRadius
        val maxX = obs.maxX + expandRadius
        val minZ = obs.minZ - expandRadius
        val maxZ = obs.maxZ + expandRadius
        val dx = x1 - x0
        val dz = z1 - z0

        var tMin = 0f
        var tMax = 1f

        if (abs(dx) < 1e-6f) {
            if (x0 < minX || x0 > maxX) return null
        } else {
            val invD = 1f / dx
            var t1 = (minX - x0) * invD
            var t2 = (maxX - x0) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        if (abs(dz) < 1e-6f) {
            if (z0 < minZ || z0 > maxZ) return null
        } else {
            val invD = 1f / dz
            var t1 = (minZ - z0) * invD
            var t2 = (maxZ - z0) * invD
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
            tMin = max(tMin, t1)
            tMax = min(tMax, t2)
            if (tMin > tMax) return null
        }

        return tMin.coerceIn(0f, 1f)
    }

    /**
     * Swept segment-vs-circle intersection returning earliest t in [0, 1], or null if no hit.
     */
    fun segmentIntersectsCircle(
        x0: Float,
        z0: Float,
        x1: Float,
        z1: Float,
        cx: Float,
        cz: Float,
        radius: Float
    ): Float? {
        val dx = x1 - x0
        val dz = z1 - z0
        val fx = x0 - cx
        val fz = z0 - cz

        val a = dx * dx + dz * dz
        if (a < 1e-6f) {
            return if (fx * fx + fz * fz <= radius * radius) 0f else null
        }
        val b = 2f * (fx * dx + fz * dz)
        val c = fx * fx + fz * fz - radius * radius
        var discriminant = b * b - 4f * a * c
        if (discriminant < 0f) return null

        discriminant = sqrt(discriminant)
        val t1 = (-b - discriminant) / (2f * a)
        val t2 = (-b + discriminant) / (2f * a)
        return when {
            t1 in 0f..1f -> t1
            t2 in 0f..1f && c <= 0f -> 0f
            else -> null
        }
    }

    /**
     * Finds the earliest obstacle or arena wall impact along the segment (x0,z0)->(x1,z1).
     */
    fun traceEnvironment(
        x0: Float,
        z0: Float,
        x1: Float,
        z1: Float,
        obstacles: List<ArenaObstacle> = ArenaLayout.standardObstacles,
        arenaHalfSize: Float = ArenaConfig.ARENA_HALF_SIZE
    ): Pair<Float, CollisionPoint>? {
        var bestT = Float.POSITIVE_INFINITY

        for (obs in obstacles) {
            val t = segmentIntersectsAabb(x0, z0, x1, z1, obs)
            if (t != null && t < bestT) bestT = t
        }

        // Check outer arena bounds
        val dx = x1 - x0
        val dz = z1 - z0
        val limit = arenaHalfSize - ArenaConfig.PROJECTILE_RADIUS
        if (abs(dx) > 1e-6f) {
            val txNeg = (-limit - x0) / dx
            val txPos = (limit - x0) / dx
            if (txNeg in 0f..1f && txNeg < bestT) bestT = txNeg
            if (txPos in 0f..1f && txPos < bestT) bestT = txPos
        }
        if (abs(dz) > 1e-6f) {
            val tzNeg = (-limit - z0) / dz
            val tzPos = (limit - z0) / dz
            if (tzNeg in 0f..1f && tzNeg < bestT) bestT = tzNeg
            if (tzPos in 0f..1f && tzPos < bestT) bestT = tzPos
        }

        if (!bestT.isFinite()) return null
        return Pair(bestT, CollisionPoint(x0 + dx * bestT, z0 + dz * bestT, true))
    }

    /**
     * Checks clear line of sight between two points for AI decision-making and fairness.
     */
    fun hasLineOfSight(
        x0: Float,
        z0: Float,
        x1: Float,
        z1: Float,
        obstacles: List<ArenaObstacle> = ArenaLayout.standardObstacles
    ): Boolean {
        for (obs in obstacles) {
            if (segmentIntersectsAabb(x0, z0, x1, z1, obs, expandRadius = 0.05f) != null) {
                return false
            }
        }
        return true
    }

    fun isPointClearOfObstacles(
        x: Float,
        z: Float,
        radius: Float = ArenaConfig.PLAYER_RADIUS,
        obstacles: List<ArenaObstacle> = ArenaLayout.standardObstacles
    ): Boolean {
        if (abs(x) > ArenaConfig.ARENA_HALF_SIZE - radius) return false
        if (abs(z) > ArenaConfig.ARENA_HALF_SIZE - radius) return false
        for (obs in obstacles) {
            val cx = x.coerceIn(obs.minX, obs.maxX)
            val cz = z.coerceIn(obs.minZ, obs.maxZ)
            val dx = x - cx
            val dz = z - cz
            if (dx * dx + dz * dz < radius * radius) return false
        }
        return true
    }
}
