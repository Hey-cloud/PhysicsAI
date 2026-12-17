package org.physicsai.core

import java.util.Random
import kotlin.math.*
import kotlinx.serialization.Serializable

enum class PathMode { COAST, BRAKE, TURN_UP, TURN_DOWN }
enum class EvidenceSource { SYNTHETIC, TRACK, SEARCH }

/** A prefix only. A return observation is a separate argument to update(), never an input to predict(). */
@Serializable
data class GapInput(
    val visible: List<Observation>, val width: Int, val height: Int,
    val durationNs: Long, val source: EvidenceSource, val seed: Int = 42,
    val count: Int = 400, val sigmaPx: Double = 3.0, val walls: Boolean = false,
    val model: String = Occlusion.MODEL
) {
    init {
        require(width in 1..32768 && height in 1..32768)
        require(visible.size in 1..600 && visible.all { it.phone == null && it.gyro == null })
        require(durationNs in 1L..1_500_000_000L && count in listOf(200,400,800))
        require(sigmaPx in 1.0..12.0)
    }
    val seconds get() = durationNs * 1e-9
    val diagonal get() = hypot(width.toDouble(), height.toDouble())
    fun contains(p: Point) = p.x in 0.0..width.toDouble() && p.y in 0.0..height.toDouble()
}

@Serializable
data class GapSummary(
    val radius90: Double, val inView: Double, val location: Point?, val reason: String?,
    val weights: List<Double>?, val effectiveCount: Double?, val updateIssue: String?
)

@Serializable
data class GapStudy(
    val input: GapInput, val returned: Observation?, val summary: GapSummary,
    val followUps: List<Observation> = emptyList(), val sequenceModel: String = Occlusion.SEQUENCE
) {
    init {
        require(returned?.phone == null && returned?.gyro == null)
        require(followUps.size <= 8 && (followUps.isEmpty() || returned != null))
        require(followUps.all { it.phone == null && it.gyro == null })
        require((listOfNotNull(returned) + followUps).zipWithNext().all { (a,b) -> b.ns - a.ns in 1..1_500_000_000L })
    }
}

data class ReturnStep(val observation: Observation, val forecast: Cloud, val update: Update)

data class Particle(val point: Point, val vx: Double, val vy: Double, val mode: PathMode)
data class Cloud(
    val seconds: Double, val particles: List<Particle>, val center: Point,
    val radius90: Double, val inView: Double, val centers: List<Point>, val reason: String?
)
data class Update(
    val weights: List<Double>?, val effectiveCount: Double?, val issue: String?,
    val posterior: List<Particle> = emptyList(), val continuation: Cloud? = null
)
sealed interface GapResult {
    data class Unavailable(val reason: String) : GapResult
    data class Prediction(val input: GapInput, val history: List<Cloud>, val noise: Double) : GapResult {
        val end get() = history.last()
        fun study(returned: Observation?, update: Update?): GapStudy {
            require((returned == null) == (update == null))
            return GapStudy(input, returned, GapSummary(end.radius90, end.inView,
                end.center.takeIf { end.reason == null }, end.reason, update?.weights, update?.effectiveCount, update?.issue))
        }
    }
}

/** One short missing interval in image coordinates. No probabilities of target identity. */
object Occlusion {
    const val MODEL = "planar-gap/1"
    const val SEQUENCE = "planar-returns/1"
    private const val TURN = 1.8
    private const val DECAY = 3.0

    private fun step(s: Particle, dt: Double): Particle {
        val omega = when (s.mode) {
            PathMode.TURN_UP -> -TURN
            PathMode.TURN_DOWN -> TURN
            else -> 0.0
        }
        val angle = omega * dt
        val decay = if (s.mode == PathMode.BRAKE) exp(-DECAY * dt) else 1.0
        val along = when {
            omega != 0.0 -> sin(angle) / omega
            s.mode == PathMode.BRAKE -> (1 - decay) / DECAY
            else -> dt
        }
        val across = if (omega == 0.0) 0.0 else (1 - cos(angle)) / omega
        return Particle(Point(s.point.x + s.vx * along - s.vy * across, s.point.y + s.vy * along + s.vx * across),
            (s.vx * cos(angle) - s.vy * sin(angle)) * decay,
            (s.vy * cos(angle) + s.vx * sin(angle)) * decay, s.mode)
    }

    fun searchCenters(start: Point, fit: Estimate.Forecast, seconds: Double): List<Point> =
        PathMode.entries.map { step(Particle(start, fit.vx, fit.vy, it), seconds).point }

    private fun reflect(v: Double, extent: Int): Pair<Double, Double> {
        val period = 2.0 * extent
        val t = ((v % period) + period) % period
        return if (t > extent) period - t to -1.0 else t to 1.0
    }

    private fun bounded(input: GapInput, p: Particle): Particle {
        if (!input.walls || input.contains(p.point)) return p
        val x = reflect(p.point.x, input.width)
        val y = reflect(p.point.y, input.height)
        return Particle(Point(x.first, y.first), p.vx * x.second, p.vy * y.second, p.mode)
    }

    private fun advance(input: GapInput, p: Particle, dt: Double, random: Random): Particle {
        val next = step(p, dt)
        val diffusion = .016 * input.diagonal * sqrt(dt)
        return bounded(input, next.copy(vx = next.vx + diffusion * random.nextGaussian(),
            vy = next.vy + diffusion * random.nextGaussian()))
    }

    private fun cloud(input: GapInput, elapsed: Double, particles: List<Particle>): Cloud {
        fun mean(group: List<Particle>) = Point(group.sumOf { it.point.x } / group.size,
            group.sumOf { it.point.y } / group.size)
        val center = mean(particles)
        val distances = DoubleArray(particles.size) { particles[it].point.distance(center) }.apply { sort() }
        val radius = distances[particles.size * 9 / 10 - 1]
        val fraction = particles.count { input.contains(it.point) }.toDouble() / particles.size
        val centers = PathMode.entries.map { mode ->
            val group = particles.filter { it.mode == mode }
            if (group.isEmpty()) center else mean(group)
        }
        val issue = when {
            fraction < .8 || !input.contains(center) -> "Too many paths leave the preview."
            radius > input.diagonal * .20 -> "The predicted region is too wide."
            radius > input.diagonal * .06 -> "The alternatives are too far apart for a single location."
            else -> null
        }
        return Cloud(elapsed, particles, center, radius, fraction, centers, issue)
    }

    fun predict(input: GapInput, check: () -> Unit = {}): GapResult {
        if (input.model != MODEL) return GapResult.Unavailable("Unsupported motion model.")
        val observations = input.visible
        if (observations.any { !input.contains(it.position) })
            return GapResult.Unavailable("The visible track leaves the preview.")
        val fit = Motion.fit(observations)
        if (fit is Estimate.Withheld) return GapResult.Unavailable(fit.reason)
        fit as Estimate.Forecast
        if (fit.speed > 2 * input.diagonal) return GapResult.Unavailable("Motion is too fast for this model.")
        val rng = Random(input.seed.toLong())
        val origin = observations.last().position
        val sigma = max(input.sigmaPx, fit.rmsPx / sqrt(2.0))
        val velocityNoise = sigma * sqrt(12.0 / fit.count) / fit.spanS
        var particles = List(input.count) { i ->
            bounded(input, Particle(Point(origin.x + sigma * rng.nextGaussian(), origin.y + sigma * rng.nextGaussian()),
                fit.vx + velocityNoise * rng.nextGaussian(), fit.vy + velocityNoise * rng.nextGaussian(),
                PathMode.entries[i % PathMode.entries.size]))
        }
        val steps = ((input.durationNs + 49_999_999L) / 50_000_000L).toInt()
        val dt = input.seconds / steps
        val history = mutableListOf(cloud(input, 0.0, particles))
        for (n in 1..steps) {
            check()
            particles = particles.map { advance(input, it, dt, rng) }
            history += cloud(input, n * dt, particles)
        }
        return GapResult.Prediction(input, history, sigma)
    }

    /** Update with ONE independently supplied, time-aligned return. Reject unsupported associations. */
    fun update(prior: GapResult.Prediction, observation: Observation): Update {
        val input = prior.input
        if (observation.ns - input.visible.last().ns != input.durationNs ||
            !input.contains(observation.position) || observation.correlation !in Motion.MIN_MATCH..1.0)
            return Update(null, null, "Return time, location or match quality is invalid.")
        return condition(input, prior.end, prior.noise, observation, input.seed.toLong() xor 0x64ef1a27L)
    }

    /** Recondition a posterior on later samples. Never smooth backwards or bridge a rejected association. */
    fun sequence(prior: GapResult.Prediction, returns: List<Observation>, check: () -> Unit = {}): List<ReturnStep> {
        require(returns.size in 1..9)
        val input = prior.input
        val steps = mutableListOf(ReturnStep(returns.first(), prior.end, update(prior, returns.first())))
        for (i in 1..returns.lastIndex) {
            val before = steps.last()
            if (before.update.issue != null) break
            val obs = returns[i]
            val ns = obs.ns - before.observation.ns
            require(ns in 1..1_500_000_000L)
            val n = ((ns + 49_999_999L) / 50_000_000L).toInt()
            val dt = ns * 1e-9 / n
            val rng = Random(input.seed.toLong() + i * 100003L)
            var particles = before.update.posterior
            repeat(n) {
                check()
                particles = particles.map { advance(input, it, dt, rng) }
            }
            val predicted = cloud(input, (obs.ns - input.visible.last().ns) * 1e-9, particles)
            steps += ReturnStep(obs, predicted, condition(input, predicted, prior.noise, obs, rng.nextLong()))
        }
        return steps
    }

    private fun condition(input: GapInput, forecast: Cloud, noise: Double, observation: Observation, seed: Long): Update {
        if (!input.contains(observation.position) || observation.correlation !in Motion.MIN_MATCH..1.0)
            return Update(null, null, "Invalid return position or match quality.")
        val particles = forecast.particles
        val weights = DoubleArray(particles.size) { i ->
            val p = particles[i].point
            val z = p.distance(observation.position) / noise
            if (input.contains(p) && z <= 4.0) exp(-.5 * z * z) else 0.0
        }
        val total = weights.sum()
        if (total <= 0.0) return Update(null, null, "The return lies outside the sampled support.")
        val ess = total * total / weights.sumOf { it * it }
        if (ess < 5.0) return Update(null, ess, "Too few supported paths to associate this return.")
        val modeWeight = DoubleArray(PathMode.entries.size)
        for (i in weights.indices) {
            weights[i] /= total
            modeWeight[particles[i].mode.ordinal] += weights[i]
        }
        // Systematic resampling. Keep the unrounded posterior mass for each mode before pruning.
        val rng = Random(seed)
        val offset = rng.nextDouble()
        var j = 0
        var sum = weights[0]
        val posterior = List(particles.size) { i ->
            val u = (i + offset) / particles.size
            while (j < particles.lastIndex && u >= sum) sum += weights[++j]
            particles[j]
        }
        var next = posterior
        repeat(5) { next = next.map { advance(input, it, .05, rng) } }
        return Update(modeWeight.toList(), ess, null, posterior, cloud(input, forecast.seconds + .25, next))
    }
}
