package org.physicsai.core

import kotlinx.serialization.Serializable
import java.util.Random
import kotlin.math.*

/** SI units. The origin is the bottom-left of the 10 by 6 metre arena. */
@Serializable
data class Disk(
    val x: Double, val y: Double, val vx: Double, val vy: Double = 0.0,
    val mass: Double = 1.0, val radius: Double = .5, val spin: Double = 0.0
) {
    init {
        require(mass in 0.25..5.0 && radius in 0.25..0.75)
        require(x in radius..(Arena.WIDTH - radius) && y in radius..(Arena.HEIGHT - radius))
        require(vx in -8.0..8.0 && vy in -8.0..8.0 && spin in -16.0..16.0)
    }
    val inertia get() = mass * radius * radius / 2.0
}

@Serializable
data class Arena(
    val a: Disk = Disk(2.0, 3.0, 3.0),
    val b: Disk = Disk(8.0, 3.0, -1.5),
    val gravity: Double = 0.0, val restitution: Double = 1.0, val friction: Double = 0.0,
    val hz: Int = 120, val seconds: Int = 6, val seed: Int? = null,
    val model: String = MODEL
) {
    init {
        require(gravity in 0.0..20.0 && restitution in 0.0..1.0 && friction in 0.0..1.0)
        require(hz in listOf(60, 120, 240) && seconds in 1..12)
        require(hypot(b.x - a.x, b.y - a.y) >= a.radius + b.radius)
    }

    companion object {
        const val WIDTH = 10.0
        const val HEIGHT = 6.0
        const val MODEL = "disk-impulse/1"

        fun restore(json: String) = kotlinx.serialization.json.Json.decodeFromString(serializer(), json)

        fun seeded(seed: Int): Arena {
            val rng = Random(seed.toLong())
            fun draw(min: Int, max: Int) = (min + rng.nextInt(max - min + 1)) / 10.0
            fun disk(right: Boolean) = Disk(
                if (right) draw(65, 90) else draw(10, 35), draw(10, 50),
                draw(15, 60) * if (right) -1 else 1, draw(-25, 25),
                draw(5, 30), draw(3, 7), draw(-60, 60)
            )
            return Arena(disk(false), disk(true), 9.81, .8, .25, seed = seed)
        }

        fun bounce() = Arena(Disk(2.0, 5.0, 1.5), Disk(7.0, 3.0, -.6, mass = 2.0),
            gravity = 9.81, restitution = .72, friction = .3)
    }

    fun snapshot() = kotlinx.serialization.json.Json.encodeToString(serializer(), this)
}

data class BodyState(
    val x: Double, val y: Double, val vx: Double, val vy: Double, val angle: Double, val spin: Double
) {
    val speed get() = hypot(vx, vy)
    fun energy(d: Disk, g: Double) = d.mass * ((vx * vx + vy * vy) / 2 + g * y) + d.inertia * spin * spin / 2
}

data class DiskFrame(val a: BodyState, val b: BodyState) {
    fun energy(c: Arena) = a.energy(c.a, c.gravity) + b.energy(c.b, c.gravity)
    fun px(c: Arena) = a.vx * c.a.mass + b.vx * c.b.mass
    fun py(c: Arena) = a.vy * c.a.mass + b.vy * c.b.mass
}

enum class Contact { DISKS, LEFT, RIGHT, FLOOR, CEILING }
data class Impact(val frame: Int, val seconds: Double, val contact: Contact, val disk: String, val normalImpulse: Double)
data class Trial(val config: Arena, val frames: List<DiskFrame>, val impacts: List<Impact>)

/** Deterministic two-disk solver with substeps, sequential contact impulses and Coulomb friction. */
object DiskLab {
    private const val REST_SPEED = .20
    private class Body(val spec: Disk, val label: String) {
        var x = spec.x
        var y = spec.y
        var vx = spec.vx
        var vy = spec.vy
        var spin = spec.spin
        var angle = 0.0
        val r = spec.radius
        val inv = 1 / spec.mass
        val invI = 1 / spec.inertia

        fun advance(dt: Double, g: Double) {
            x += vx * dt
            y += (vy - g * dt / 2) * dt
            vy -= g * dt
            angle += spin * dt
        }
        fun state() = BodyState(x, y, vx, vy, angle, spin)
    }

    fun simulate(config: Arena, checkCancelled: () -> Unit = {}): Trial {
        require(config.model == Arena.MODEL)
        val a = Body(config.a, "A")
        val b = Body(config.b, "B")
        val results = ArrayList<DiskFrame>(config.seconds * config.hz + 1)
        val events = mutableListOf<Impact>()
        results.add(DiskFrame(a.state(), b.state()))
        val solver = Solver(config, events)
        for (frame in 1..config.hz * config.seconds) {
            checkCancelled()
            val vmax = max(hypot(a.vx, a.vy), hypot(b.vx, b.vy)) + config.gravity / config.hz
            val substeps = ceil(vmax / (config.hz * min(a.r, b.r) * .10)).toInt().coerceIn(4, 128)
            val dt = 1.0 / (config.hz * substeps)
            solver.frame = frame
            for (part in 1..substeps) {
                solver.time = (frame - 1.0) / config.hz + part * dt
                a.advance(dt, config.gravity)
                b.advance(dt, config.gravity)
                for (pass in 1..8) {
                    val pair = solver.pair(a, b)
                    val edgeA = solver.walls(a)
                    val edgeB = solver.walls(b)
                    if (!pair && !edgeA && !edgeB) break
                }
            }
            results.add(DiskFrame(a.state(), b.state()))
        }
        return Trial(config, results, events)
    }

    private class Solver(val config: Arena, val events: MutableList<Impact>) {
        var frame = 0
        var time = 0.0

        fun pair(a: Body, b: Body): Boolean {
            val dx = b.x - a.x
            val dy = b.y - a.y
            val radius = a.r + b.r
            val d2 = dx * dx + dy * dy
            if (d2 > radius * radius) return false
            val d = sqrt(d2)
            check(d > 1e-10) { "Disk centers coincide." }
            return resolve(a, b, dx / d, dy / d, radius - d, Contact.DISKS)
        }

        fun walls(a: Body): Boolean {
            var hit = false
            if (a.x <= a.r) hit = resolve(a, null, -1.0, 0.0, a.r - a.x, Contact.LEFT)
            if (a.x >= Arena.WIDTH - a.r)
                hit = resolve(a, null, 1.0, 0.0, a.x + a.r - Arena.WIDTH, Contact.RIGHT)
            if (a.y <= a.r)
                hit = resolve(a, null, 0.0, -1.0, a.r - a.y, Contact.FLOOR) || hit
            if (a.y >= Arena.HEIGHT - a.r)
                hit = resolve(a, null, 0.0, 1.0, a.y + a.r - Arena.HEIGHT, Contact.CEILING) || hit
            return hit
        }

        // n points from A to B (or the wall), tangent t = (-ny, nx).
        private fun resolve(a: Body, b: Body?, nx: Double, ny: Double, depth: Double, type: Contact): Boolean {
            val sumInv = a.inv + (b?.inv ?: 0.0)
            if (depth > 0) {
                val shift = depth / sumInv
                a.x -= nx * shift * a.inv
                a.y -= ny * shift * a.inv
                if (b != null) {
                    b.x += nx * shift * b.inv
                    b.y += ny * shift * b.inv
                }
            }
            val dx = (b?.vx ?: 0.0) - a.vx
            val dy = (b?.vy ?: 0.0) - a.vy
            val vn = dx * nx + dy * ny
            if (vn >= -1e-10) return depth > 1e-9
            val resting = config.gravity > 0 && -vn < REST_SPEED
            val bounce = if (resting) 0.0 else config.restitution
            val normal = -(1 + bounce) * vn / sumInv
            val slip = -dx * ny + dy * nx - a.spin * a.r - (b?.let { it.spin * it.r } ?: 0.0)
            val tangentInv = sumInv + a.r * a.r * a.invI + (b?.let { it.r * it.r * it.invI } ?: 0.0)
            val limit = config.friction * normal
            val tangent = (-slip / tangentInv).coerceIn(-limit, limit)
            val jx = normal * nx - tangent * ny
            val jy = normal * ny + tangent * nx
            a.vx -= jx * a.inv
            a.vy -= jy * a.inv
            a.spin -= tangent * a.r * a.invI
            if (b != null) {
                b.vx += jx * b.inv
                b.vy += jy * b.inv
                b.spin -= tangent * b.r * b.invI
            }
            if (!resting) events.add(Impact(frame, time, type, if (b == null) a.label else "A+B", normal))
            return true
        }
    }
}
