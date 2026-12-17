package org.physicsai.core

/**
 * Reconstruct a reference using information available before each lock.
 * Room row order guards against backdated entries. Reveal time excludes
 * outcomes entered after the current prediction, even for older locks.
 * Only aggregate matching pairs. Never use this reference as a model input.
 */
data class DiceComparison(
    val pairs: Int,
    val model: DiceScore,
    val frequency: DiceScore,
    val unique: Int,
    val modelHits: Int,
    val startingFaceHits: Int
) {
    companion object {
        fun of(rows: List<Pair<Long, DiceTrial>>): DiceComparison? {
            val retained = rows.filter { it.second.measured && it.second.result != null }
            val scores = mutableListOf<Pair<DiceScore, DiceScore>>()
            var unique = 0
            var modelHits = 0
            var startingFaceHits = 0
            for ((id, trial) in retained) {
                val model = trial.score ?: continue
                val counts = IntArray(6)
                for ((otherId, prior) in retained) {
                    if (otherId < id && requireNotNull(prior.revealedMs) < trial.lockedMs) {
                        counts[requireNotNull(prior.result) - 1]++
                    }
                }
                val n = counts.sum()
                if (n == 0) continue
                val actual = requireNotNull(trial.result)
                val frequencies = counts.map { (it + 0.5) / (n + 3.0) }
                scores += model to DiceTrial.score(frequencies, actual)
                trial.forecast.leader?.let { face ->
                    unique++
                    if (face == actual) modelHits++
                    if (trial.forecast.config.pose.top == actual) startingFaceHits++
                }
            }
            if (scores.isEmpty()) return null
            fun mean(values: List<DiceScore>) = DiceScore(
                values.map { it.brier }.average(), values.map { it.logLoss }.average()
            )
            return DiceComparison(scores.size, mean(scores.map { it.first }), mean(scores.map { it.second }),
                unique, modelHits, startingFaceHits)
        }
    }
}
