package org.physicsai.core

import kotlinx.serialization.Serializable
import java.util.Random
import kotlin.math.*

/** SI units. The origin is the bottom-left of the 10 by 6 metre arena. */
@Serializable
data class Disk(
    val x: Double, val y: Double, val vx: Double, val vy: Double = 0.0,
    val mass: Double = 1.0, val radius: Double = .5, val spin: Double = 0.0,
    val forceX: Double = 0.0, val forceY: Double = 0.0, val torque: Double = 0.0
) {
    init {
        require(mass in 0.25..5.0 && radius in 0.25..0.75)
        require(x in radius..(Arena.WIDTH - radius) && y in radius..(Arena.HEIGHT - radius))
        require(vx in -8.0..8.0 && vy in -8.0..8.0 && spin in -16.0..16.0)
        require(forceX in -4.0..4.0 && forceY in -4.0..4.0 && torque in -.15.. .15)
    }
    val inertia get() = mass * radius * radius / 2.0
}

@Serializable
data class Arena(
    val a: Disk = Disk(2.0, 3.0, 3.0),
    val b: Disk = Disk(8.0, 3.0, -1.5),
    val gravity: Double = 0.0, val restitution: Double = 1.0, val friction: Double = 0.0,
    val hz: Int = 120, val seconds: Int = 6, val seed: Int? = null,
    val model: String = MODEL, val extra: List<Disk> = emptyList(),
    val minSteps: Int = 4, val passes: Int = 8
) {
    val disks get() = listOf(a, b) + extra
    val supported get() = model == MODEL || model == LEGACY
    init {
        require(gravity in 0.0..20.0 && restitution in 0.0..1.0 && friction in 0.0..1.0)
        require(hz in listOf(60, 120, 240) && seconds in 1..12)
        require(extra.size <= MAX_DISKS - 2 && minSteps in listOf(4, 8, 16) && passes in listOf(8, 16, 32))
        val bodies = disks
        if (model == LEGACY) require(extra.isEmpty() && minSteps == 4 && passes == 8 &&
            bodies.all { it.forceX == 0.0 && it.forceY == 0.0 && it.torque == 0.0 })
        for (i in bodies.indices) for (j in 0 until i) {
            val p = bodies[i]
            val q = bodies[j]
            require(hypot(q.x - p.x, q.y - p.y) >= p.radius + q.radius)
        }
    }

    companion object {
        const val WIDTH = 10.0
        const val HEIGHT = 6.0
        const val LEGACY = "disk-impulse/1"
        const val MODEL = "disk-impulse/2"
        const val MAX_DISKS = 6
        const val PULSE_SECONDS = .5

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

        fun relay() = Arena(Disk(1.0, 3.0, 4.0), Disk(3.0, 3.0, 0.0),
            extra = List(3) { Disk(4.5 + 1.5 * it, 3.0, 0.0) }, seconds = 3)

        fun stack() = Arena(Disk(5.0, .5, 0.0), Disk(5.0, 1.5, 0.0), gravity = 9.81,
            friction = .4, restitution = .3, extra = listOf(Disk(5.0, 2.5, 0.0),
                Disk(1.0, .5, 4.0)), passes = 32, minSteps = 8)
    }

    /** Reject invalid edits atomically. This also guards placement from touch input. */
    fun edit(index: Int, transform: (Disk) -> Disk): Arena? {
        if (index !in disks.indices) return null
        return try {
            val d = transform(disks[index])
            when (index) {
                0 -> copy(a = d, seed = null)
                1 -> copy(b = d, seed = null)
                else -> copy(extra = extra.toMutableList().apply { set(index - 2, d) }, seed = null)
            }
        } catch (_: IllegalArgumentException) { null }
    }

    fun addDisk(): Arena? {
        if (extra.size >= MAX_DISKS - 2 || model != MODEL) return null
        for (y in 5 downTo 1) for (x in 1..9) {
            if (disks.all { hypot(it.x - x, it.y - y) >= it.radius + .5 }) {
                return copy(extra = extra + Disk(x.toDouble(), y.toDouble(), 0.0), seed = null)
            }
        }
        return null
    }

    fun snapshot() = kotlinx.serialization.json.Json.encodeToString(serializer(), this)
}

data class BodyState(
    val x: Double, val y: Double, val vx: Double, val vy: Double, val angle: Double, val spin: Double
) {
    val speed get() = hypot(vx, vy)
    fun energy(d: Disk, g: Double) = d.mass * ((vx * vx + vy * vy) / 2 + g * y) + d.inertia * spin * spin / 2
}

data class DiskFrame(val a: BodyState, val b: BodyState, val extra: List<BodyState> = emptyList()) {
    operator fun get(i: Int) = when (i) { 0 -> a; 1 -> b; else -> extra[i - 2] }
    fun energy(c: Arena) = a.energy(c.a, c.gravity) + b.energy(c.b, c.gravity) +
        extra.indices.sumOf { extra[it].energy(c.extra[it], c.gravity) }
    fun px(c: Arena) = a.vx * c.a.mass + b.vx * c.b.mass + extra.indices.sumOf { extra[it].vx * c.extra[it].mass }
    fun py(c: Arena) = a.vy * c.a.mass + b.vy * c.b.mass + extra.indices.sumOf { extra[it].vy * c.extra[it].mass }
}

enum class Contact { DISKS, LEFT, RIGHT, FLOOR, CEILING }
data class Impact(val frame: Int, val seconds: Double, val contact: Contact, val disk: String, val normalImpulse: Double)
data class Trial(val config: Arena, val frames: List<DiskFrame>, val impacts: List<Impact>)

/** Sequential contact impulses. Stable pair order preserves the v1 two-body replay. */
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

        fun advance(dt: Double, g: Double, driven: Boolean) {
            if (driven) {
                val ax = spec.forceX * inv
                val ay = spec.forceY * inv - g
                val alpha = spec.torque * invI
                x += (vx + ax * dt / 2) * dt
                y += (vy + ay * dt / 2) * dt
                angle += (spin + alpha * dt / 2) * dt
                vx += ax * dt
                vy += ay * dt
                spin += alpha * dt
                return
            }
            x += vx * dt
            y += (vy - g * dt / 2) * dt
            vy -= g * dt
            angle += spin * dt
        }
        fun state() = BodyState(x, y, vx, vy, angle, spin)
    }

    fun simulate(config: Arena, checkCancelled: () -> Unit = {}): Trial {
        require(config.supported)
        val specs = config.disks
        val bodies = specs.mapIndexed { i, d -> Body(d, ('A' + i).toString()) }
        val smallest = specs.minOf { it.radius }
        val maxAcceleration = specs.maxOf { hypot(it.forceX, it.forceY) / it.mass }
        val hasPulse = maxAcceleration > 0 || specs.any { it.torque != 0.0 }
        fun snapshot() = DiskFrame(bodies[0].state(), bodies[1].state(),
            List(bodies.size - 2) { bodies[it + 2].state() })
        val results = ArrayList<DiskFrame>(config.seconds * config.hz + 1)
        val events = mutableListOf<Impact>()
        results.add(snapshot())
        val solver = Solver(config, events)
        for (frame in 1..config.hz * config.seconds) {
            checkCancelled()
            val driven = hasPulse && frame <= config.hz * Arena.PULSE_SECONDS
            val acceleration = config.gravity + if (driven) maxAcceleration else 0.0
            val vmax = bodies.maxOf { hypot(it.vx, it.vy) } + acceleration / config.hz
            val substeps = ceil(vmax / (config.hz * smallest * .10)).toInt().coerceIn(config.minSteps, 128)
            val dt = 1.0 / (config.hz * substeps)
            solver.frame = frame
            for (part in 1..substeps) {
                solver.time = (frame - 1.0) / config.hz + part * dt
                for (i in bodies.indices) bodies[i].advance(dt, config.gravity, driven)
                for (pass in 1..config.passes) {
                    var hit = false
                    for (i in bodies.indices) for (j in i + 1 until bodies.size) {
                        if (solver.pair(bodies[i], bodies[j])) hit = true
                    }
                    for (i in bodies.indices) if (solver.walls(bodies[i])) hit = true
                    if (!hit) break
                }
            }
            results.add(snapshot())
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
            if (!resting) {
                check(events.size < 20_000) { "Contact budget exceeded" }
                events.add(Impact(frame, time, type, if (b == null) a.label else "${a.label}+${b.label}", normal))
            }
            return true
        }
    }
}
