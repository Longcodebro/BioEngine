package com.bioengine.core.math

import kotlin.math.max
import kotlin.math.min

object NumericSafety {
    fun requireFinite(value: Double, name: String): Double {
        require(value.isFinite()) { "$name must be finite, got $value" }
        return if (value == 0.0) 0.0 else value
    }

    fun safeFinite(value: Double, fallback: Double = 0.0): Double {
        if (!value.isFinite()) return fallback
        return if (value == 0.0) 0.0 else value
    }

    fun clip(value: Double, lo: Double, hi: Double): Double {
        require(lo <= hi) { "Invalid clip range [$lo, $hi]" }
        val safe = requireFinite(value, "value")
        return min(hi, max(lo, safe))
    }

    fun safeClip(value: Double, lo: Double, hi: Double, fallback: Double = lo): Double {
        require(lo <= hi) { "Invalid clip range [$lo, $hi]" }
        val safe = safeFinite(value, fallback)
        return min(hi, max(lo, safe))
    }
}
