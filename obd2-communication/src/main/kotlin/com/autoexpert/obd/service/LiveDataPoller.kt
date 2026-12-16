package com.autoexpert.obd.service

import com.autoexpert.obd.analysis.Sample
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive

/**
 * Polls the selected PIDs in a loop and emits each decoded value. PIDs the ECU does not
 * report as supported are skipped up front, so no value is ever invented.
 */
class LiveDataPoller(private val service: ObdService) {

    suspend fun availablePids(requested: List<Int>): List<Int> {
        val supported = service.supportedPids().values.flatten().toSet()
        return requested.filter { it in supported }
    }

    fun poll(pids: List<Int>, minCycleMs: Long = 0): Flow<Sample> = flow {
        while (currentCoroutineContext().isActive) {
            val start = System.currentTimeMillis()
            for (pid in pids) {
                val readings = service.readPid(pid)
                val primary = readings.firstOrNull() ?: continue
                primary.values.forEach { emit(Sample(it.channel.key, it.value, primary.timestampMs)) }
            }
            val elapsed = System.currentTimeMillis() - start
            if (elapsed < minCycleMs) delay(minCycleMs - elapsed)
            if (pids.isEmpty()) delay(500)
        }
    }
}
