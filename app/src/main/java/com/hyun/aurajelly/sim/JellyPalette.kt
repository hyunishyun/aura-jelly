package com.hyun.aurajelly.sim

enum class JellyPaletteId(val label: String) {
    ORCHID("Ice → Rose"),
    CYAN("Electric Cyan"),
    CRYSTAL("Crystal Silver")
}

data class JellyPalette(
    val head: FloatArray,
    val mid: FloatArray,
    val tail: FloatArray,
    val core: FloatArray
) {
    companion object {
        private val ORCHID = JellyPalette(
            head = floatArrayOf(0.80f, 0.96f, 1.00f),
            mid = floatArrayOf(0.68f, 0.64f, 0.98f),
            tail = floatArrayOf(0.92f, 0.36f, 0.74f),
            core = floatArrayOf(0.76f, 0.92f, 1.00f)
        )
        private val CYAN = JellyPalette(
            head = floatArrayOf(0.58f, 0.96f, 1.00f),
            mid = floatArrayOf(0.14f, 0.80f, 0.98f),
            tail = floatArrayOf(0.06f, 0.48f, 0.92f),
            core = floatArrayOf(0.78f, 0.98f, 1.00f)
        )
        private val CRYSTAL = JellyPalette(
            head = floatArrayOf(0.95f, 0.97f, 1.00f),
            mid = floatArrayOf(0.80f, 0.86f, 0.98f),
            tail = floatArrayOf(0.62f, 0.70f, 0.92f),
            core = floatArrayOf(0.98f, 0.99f, 1.00f)
        )

        fun of(id: JellyPaletteId): JellyPalette = when (id) {
            JellyPaletteId.ORCHID -> ORCHID
            JellyPaletteId.CYAN -> CYAN
            JellyPaletteId.CRYSTAL -> CRYSTAL
        }
    }
}
