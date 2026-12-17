package org.physicsai.core

import kotlin.math.*

data class Launch(val speed: Double, val degrees: Double, val height: Double, val gravity: Double) {
    init {
        require(speed in 0.0..100.0 && degrees in 0.0..90.0)
        require(height in 0.0..100.0 && gravity in 0.1..30.0)
    }
    val vx = if (degrees == 90.0) 0.0 else speed * cos(Math.toRadians(degrees))
    val vy = speed * sin(Math.toRadians(degrees))
    val flight = (vy + sqrt(vy * vy + 2 * gravity * height)) / gravity
    val range = vx * flight
    val peak = height + vy * vy / (2 * gravity)
    fun at(seconds: Double): Point {
        require(seconds in 0.0..flight)
        val y = if (seconds == flight) 0.0 else height + seconds * (vy - gravity * seconds / 2)
        return Point(seconds * vx, max(0.0, y))
    }
    companion object { const val MODEL = "vacuum-projectile/1" }
}
