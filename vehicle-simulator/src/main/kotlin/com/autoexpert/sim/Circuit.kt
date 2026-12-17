package com.autoexpert.sim

import kotlin.math.abs

/**
 * Small DC circuit solver (nodal analysis) used by the virtual workshop. Sources are Thevenin
 * equivalents (EMF + internal resistance); switches are resistors that are present or not.
 * Everything computed here is a SIMULATION for training, never a measurement of a real vehicle.
 */
const val GND = "GND"

sealed class Element {
    abstract val id: String
    abstract val a: String
    abstract val b: String

    /** Resistance between a and b (ohms). */
    data class Resistor(override val id: String, override val a: String, override val b: String, val ohms: Double) : Element()

    /** Source with + on a and − on b: EMF in volts, internal resistance in ohms. */
    data class Source(override val id: String, override val a: String, override val b: String, val emf: Double, val rint: Double) : Element()
}

class Netlist(val nodes: List<String>, val elements: List<Element>) {
    fun withoutSources(): Netlist = Netlist(nodes, elements.map { e ->
        if (e is Element.Source) Element.Resistor(e.id, e.a, e.b, OPEN) else e
    })

    companion object {
        /** Value used for an open circuit (an absent element). */
        const val OPEN = 1e12
    }
}

class Solution(val voltages: Map<String, Double>, private val net: Netlist) {
    fun v(node: String): Double = voltages[node] ?: 0.0

    /** Current through an element from a to b (A). */
    fun current(elementId: String): Double {
        val e = net.elements.firstOrNull { it.id == elementId } ?: return 0.0
        return when (e) {
            is Element.Resistor -> (v(e.a) - v(e.b)) / e.ohms
            is Element.Source -> (e.emf - (v(e.a) - v(e.b))) / e.rint
        }
    }
}

object Solver {
    /** Leakage of every node to ground, so that a floating node has a defined (0 V) potential. */
    private const val LEAK = 1e-9

    fun solve(net: Netlist, injected: Map<String, Double> = emptyMap()): Solution {
        val nodes = net.nodes.filter { it != GND }
        val idx = nodes.withIndex().associate { it.value to it.index }
        val n = nodes.size
        val g = Array(n) { DoubleArray(n) }
        val i = DoubleArray(n)
        for (k in 0 until n) g[k][k] += LEAK
        fun stamp(a: String, b: String, cond: Double) {
            val ia = idx[a]; val ib = idx[b]
            if (ia != null) g[ia][ia] += cond
            if (ib != null) g[ib][ib] += cond
            if (ia != null && ib != null) { g[ia][ib] -= cond; g[ib][ia] -= cond }
        }
        for (e in net.elements) when (e) {
            is Element.Resistor -> stamp(e.a, e.b, 1.0 / e.ohms.coerceAtLeast(1e-6))
            is Element.Source -> {
                val cond = 1.0 / e.rint.coerceAtLeast(1e-6)
                stamp(e.a, e.b, cond)
                val cur = e.emf * cond
                idx[e.a]?.let { i[it] += cur }
                idx[e.b]?.let { i[it] -= cur }
            }
        }
        injected.forEach { (node, cur) -> idx[node]?.let { i[it] += cur } }
        val x = gauss(g, i)
        return Solution(nodes.withIndex().associate { it.value to x[it.index] } + (GND to 0.0), net)
    }

    private fun gauss(a: Array<DoubleArray>, b: DoubleArray): DoubleArray {
        val n = b.size
        for (col in 0 until n) {
            var piv = col
            for (r in col + 1 until n) if (abs(a[r][col]) > abs(a[piv][col])) piv = r
            val tmp = a[col]; a[col] = a[piv]; a[piv] = tmp
            val tb = b[col]; b[col] = b[piv]; b[piv] = tb
            val p = a[col][col]
            if (abs(p) < 1e-30) continue
            for (r in col + 1 until n) {
                val f = a[r][col] / p
                if (f == 0.0) continue
                for (c in col until n) a[r][c] -= f * a[col][c]
                b[r] -= f * b[col]
            }
        }
        val x = DoubleArray(n)
        for (r in n - 1 downTo 0) {
            var s = b[r]
            for (c in r + 1 until n) s -= a[r][c] * x[c]
            x[r] = if (abs(a[r][r]) < 1e-30) 0.0 else s / a[r][r]
        }
        return x
    }

    /** Resistance between two nodes of an unpowered netlist (1 mA test current). */
    fun resistance(net: Netlist, red: String, black: String): Double {
        if (red == black) return 0.0
        val test = 1e-3
        val s = solve(net.withoutSources(), mapOf(red to test, black to -test))
        return abs(s.v(red) - s.v(black)) / test
    }
}
