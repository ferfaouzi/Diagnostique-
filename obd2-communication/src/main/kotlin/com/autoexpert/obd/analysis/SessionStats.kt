package com.autoexpert.obd.analysis

/** One recorded sample of a live data channel. */
data class Sample(val key: String, val value: Double, val timestampMs: Long)

data class ChannelStats(val key: String, val count: Int, val min: Double, val max: Double, val mean: Double)

data class ChannelComparison(val key: String, val before: ChannelStats?, val after: ChannelStats?) {
    val meanDelta: Double? get() = if (before != null && after != null) after.mean - before.mean else null
}

object SessionStats {
    fun stats(samples: List<Sample>): Map<String, ChannelStats> =
        samples.groupBy { it.key }.mapValues { (k, list) ->
            val v = list.map { it.value }
            ChannelStats(k, v.size, v.min(), v.max(), v.average())
        }

    /** Compares two recorded sessions channel by channel (e.g. before and after a repair). */
    fun compare(before: List<Sample>, after: List<Sample>): List<ChannelComparison> {
        val a = stats(before)
        val b = stats(after)
        return (a.keys + b.keys).sorted().map { ChannelComparison(it, a[it], b[it]) }
    }

    /** Averages of the latest values, used as a snapshot for the diagnostic rules. */
    fun snapshot(samples: List<Sample>, windowMs: Long = 10_000): Map<String, Double> {
        if (samples.isEmpty()) return emptyMap()
        val end = samples.maxOf { it.timestampMs }
        return samples.filter { it.timestampMs >= end - windowMs }.groupBy { it.key }.mapValues { (_, l) -> l.map { it.value }.average() }
    }
}
