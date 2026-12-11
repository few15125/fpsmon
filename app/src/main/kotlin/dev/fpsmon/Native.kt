package dev.fpsmon

object Native {
    init { System.loadLibrary("fpscore") }
    external fun calcFps(timestampsNs: LongArray): Double
}
