package com.autoexpert.diagnostic.ui.wiring

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.ui.LocalLang
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.AppScaffold
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.components.EmptyState
import com.autoexpert.diagnostic.ui.tr
import com.autoexpert.engine.Txt
import com.autoexpert.wiring.Circuit
import com.autoexpert.wiring.ConnectorKind
import com.autoexpert.wiring.DiagramNode
import com.autoexpert.wiring.Endpoint
import com.autoexpert.wiring.EndpointKind
import com.autoexpert.wiring.Wire
import com.autoexpert.wiring.WireColors
import com.autoexpert.wiring.WiringDiagram
import com.autoexpert.wiring.WiringLibrary
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Pre-computed geometry of a diagram, in diagram units. */
private class Geometry(val lib: WiringLibrary, val d: WiringDiagram) {
    val nodes: Map<String, DiagramNode> = d.nodes.associateBy { "${it.kind}:${it.ref}" }
    val wires: List<Wire> = d.wires.mapNotNull { lib.wires[it] }
    val paths: Map<String, List<Offset>> = wires.mapNotNull { w -> polyline(w)?.let { w.id to it } }.toMap()
    val bounds: Rect = if (d.nodes.isEmpty()) Rect(0f, 0f, 100f, 100f) else Rect(
        d.nodes.minOf { it.x } - 20f, d.nodes.minOf { it.y } - 30f, d.nodes.maxOf { it.x + it.w } + 20f, d.nodes.maxOf { it.y + it.h } + 20f,
    )

    fun nodeOf(e: Endpoint): DiagramNode? = nodes["${e.kind}:${e.ref}"]

    /** Pin positions along the node height, in their documented order. */
    fun pinsOf(n: DiagramNode): List<String> = when (n.kind) {
        EndpointKind.PIN -> lib.connectors[n.ref]?.orderedPins.orEmpty()
        EndpointKind.RELAY -> lib.relays[n.ref]?.terminals?.keys?.toList().orEmpty()
        else -> emptyList()
    }

    fun anchor(e: Endpoint, towards: DiagramNode?): Offset? {
        val n = nodeOf(e) ?: return null
        val pins = pinsOf(n)
        val idx = pins.indexOf(e.pin)
        val y = if (idx >= 0) n.y + (idx + 1) * n.h / (pins.size + 1) else n.y + n.h / 2
        val right = towards != null && towards.x + towards.w / 2 > n.x + n.w / 2
        val x = when (n.kind) {
            EndpointKind.SPLICE, EndpointKind.GROUND -> n.x + n.w / 2
            else -> if (right) n.x + n.w else n.x
        }
        return Offset(x, if (n.kind == EndpointKind.GROUND) n.y else y)
    }

    private fun polyline(w: Wire): List<Offset>? {
        val a = anchor(w.from, nodeOf(w.to)) ?: return null
        val b = anchor(w.to, nodeOf(w.from)) ?: return null
        val mx = (a.x + b.x) / 2
        return listOf(a, Offset(mx, a.y), Offset(mx, b.y), b)
    }

    fun nodeAt(p: Offset): DiagramNode? = d.nodes.lastOrNull { Rect(it.x, it.y, it.x + it.w, it.y + it.h).contains(p) }

    fun wireAt(p: Offset, tolerance: Float, hidden: Set<String>): Wire? {
        var best: Wire? = null
        var bestDist = tolerance
        wires.filter { it.circuit !in hidden }.forEach { w ->
            val pts = paths[w.id] ?: return@forEach
            for (i in 0 until pts.size - 1) {
                val dist = segmentDistance(p, pts[i], pts[i + 1])
                if (dist < bestDist) { bestDist = dist; best = w }
            }
        }
        return best
    }

    private fun segmentDistance(p: Offset, a: Offset, b: Offset): Float {
        val ab = b - a
        val len2 = ab.x * ab.x + ab.y * ab.y
        val t = if (len2 == 0f) 0f else (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
        val proj = Offset(a.x + ab.x * t, a.y + ab.y * t)
        val dx = p.x - proj.x
        val dy = p.y - proj.y
        return sqrt(dx * dx + dy * dy)
    }
}

/** Fixed drawing colours: the schematic looks the same in light and dark themes. */
private object Ink {
    val paper = Color(0xFFFAFAF7)
    val line = Color(0xFF1C1C1C)
    val ecu = Color(0xFFDCE6F2)
    val inline = Color(0xFFEDE7F6)
    val component = Color(0xFFE8F5E9)
    val fuse = Color(0xFFFFF3E0)
    val relay = Color(0xFFFFFDE7)
    val highlight = Color(0xFFFFC400)
}

fun endpointName(lib: WiringLibrary, e: Endpoint, lang: String): String = when (e.kind) {
    EndpointKind.PIN -> (lib.connectors[e.ref]?.name?.get(lang) ?: e.ref) + " – PIN ${e.pin}"
    EndpointKind.SPLICE -> lib.splices[e.ref]?.name ?: e.ref
    EndpointKind.GROUND -> (lib.grounds[e.ref]?.name ?: e.ref)
    EndpointKind.FUSE -> lib.fuses[e.ref]?.let { f -> f.name + (f.ratingA?.let { " ($it A)" } ?: "") } ?: e.ref
    EndpointKind.RELAY -> (lib.relays[e.ref]?.name ?: e.ref) + if (e.pin.isNotBlank()) " – ${e.pin}" else ""
}

@Composable
fun DiagramViewerScreen(container: AppContainer, id: String, go: (String) -> Unit, back: () -> Unit) {
    val lib by container.wiring.library.collectAsState()
    val lang = LocalLang.current
    val d = lib.diagrams[id]
    AppScaffold(d?.title?.get(lang) ?: tr("Schéma", "Diagram", "مخطط"), back) { pad ->
        if (d == null) {
            Box(Modifier.padding(pad)) { EmptyState(tr("Schéma introuvable.", "Diagram not found.", "المخطط غير موجود.")) }
            return@AppScaffold
        }
        val geom = remember(lib, d) { Geometry(lib, d) }
        var scale by remember(d.id) { mutableFloatStateOf(1f) }
        var offset by remember(d.id) { mutableStateOf(Offset.Zero) }
        var viewSize by remember { mutableStateOf(IntSize.Zero) }
        var selectedWire by remember(d.id) { mutableStateOf<String?>(null) }
        var selectedNode by remember(d.id) { mutableStateOf<String?>(null) }
        var trace by remember(d.id) { mutableStateOf<WiringLibrary.TraceResult?>(null) }
        var hidden by remember(d.id) { mutableStateOf(setOf<String>()) }
        var showLegend by remember { mutableStateOf(false) }
        val measurer = rememberTextMeasurer()
        val titleStyle = remember { TextStyle(color = Ink.line, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        val pinStyle = remember { TextStyle(color = Ink.line, fontSize = 9.sp) }
        val circuits: List<Circuit> = d.circuits.ifEmpty { geom.wires.map { it.circuit }.distinct().filter { it.isNotBlank() }.map { Circuit(it, Txt(it, it, it)) } }

        fun fit() {
            if (viewSize.width == 0) return
            val b = geom.bounds
            val s = min(viewSize.width / b.width, viewSize.height / b.height).coerceIn(0.2f, 4f)
            scale = s
            offset = Offset((viewSize.width - b.width * s) / 2 - b.left * s, (viewSize.height - b.height * s) / 2 - b.top * s)
        }

        Column(Modifier.fillMaxSize().padding(pad)) {
            if (d.scope.isUnrestricted) Banner(
                tr("Schéma de principe générique : il montre le type de liaison, pas le câblage réel d'un véhicule. Couleurs et numéros de broches : selon votre documentation.",
                    "Generic principle diagram: it shows the kind of circuit, not a real vehicle harness. Colours and pin numbers: per your documentation.",
                    "مخطط مبدئي عام وليس أسلاك مركبة حقيقية."),
                BannerKind.WARNING, Modifier.padding(8.dp),
            )
            Box(
                Modifier.fillMaxWidth().weight(1f).background(Ink.paper).testTag("diagram_canvas")
                    .onSizeChanged { viewSize = it; if (scale == 1f && offset == Offset.Zero) fit() }
                    .pointerInput(d.id) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            val ns = (scale * zoom).coerceIn(0.2f, 6f)
                            offset = (offset - centroid) * (ns / scale) + centroid + pan
                            scale = ns
                        }
                    }
                    .pointerInput(geom, hidden) {
                        detectTapGestures { p ->
                            val w = (p - offset) / scale
                            val wire = geom.wireAt(w, 14f / scale, hidden)
                            if (wire != null) {
                                selectedWire = wire.id; selectedNode = null
                                if (trace?.wires?.none { it.id == wire.id } != false) trace = null
                            } else {
                                val n = geom.nodeAt(w)
                                selectedNode = n?.let { "${it.kind}:${it.ref}" }
                                selectedWire = null
                                trace = null
                            }
                        }
                    },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    withTransform({
                        translate(offset.x, offset.y)
                        scale(scale, scale, Offset.Zero)
                    }) {
                        val traced = trace?.wires?.map { it.id }?.toSet()
                        geom.wires.filter { it.circuit !in hidden }.forEach { w ->
                            val pts = geom.paths[w.id] ?: return@forEach
                            val focus = w.id == selectedWire || (traced != null && w.id in traced)
                            val alpha = if (traced != null && w.id !in traced) 0.2f else 1f
                            drawWire(pts, w.color, focus, alpha)
                        }
                        d.nodes.forEach { n -> drawNode(n, geom, "${n.kind}:${n.ref}" == selectedNode) }
                        // Text is measured without width constraint: the diagram is larger than the
                        // canvas and drawText(measurer, String) would derive a negative max width.
                        d.nodes.forEach { n ->
                            val label = n.label.ifBlank { nodeTitle(lib, n, lang) }
                            drawText(measurer.measure(label, titleStyle), topLeft = Offset(n.x, n.y - 18f))
                            val pins = geom.pinsOf(n)
                            pins.forEachIndexed { i, pin ->
                                val y = n.y + (i + 1) * n.h / (pins.size + 1) - 7f
                                drawText(measurer.measure(pin, pinStyle), topLeft = Offset(n.x + 4f, y))
                            }
                        }
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = 280.dp).background(MaterialTheme.colorScheme.surface).verticalScroll(rememberScrollState()).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { scale = (scale * 1.25f).coerceAtMost(6f) }) { Text("+") }
                    OutlinedButton(onClick = { scale = (scale / 1.25f).coerceAtLeast(0.2f) }) { Text("−") }
                    OutlinedButton(onClick = { fit() }) { Text(tr("Ajuster", "Fit", "ملاءمة")) }
                    OutlinedButton(
                        onClick = { selectedWire?.let { lib.wires[it] }?.let { trace = lib.trace(it.from) } },
                        enabled = selectedWire != null,
                        modifier = Modifier.testTag("follow_wire"),
                    ) { Text(tr("Suivre le fil", "Follow the wire", "تتبع السلك")) }
                    TextButton(onClick = { showLegend = !showLegend }) { Text(tr("Légende", "Legend", "الدليل")) }
                }
                if (circuits.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    circuits.forEach { c ->
                        FilterChip(selected = c.id !in hidden, onClick = { hidden = if (c.id in hidden) hidden - c.id else hidden + c.id }, label = { Text(c.name.get(lang)) })
                    }
                }
                if (showLegend) ColorLegend(geom.wires.mapNotNull { it.color }.ifEmpty { null })
                val wire = selectedWire?.let { lib.wires[it] }
                val node = selectedNode?.let { geom.nodes[it] }
                when {
                    wire != null -> WireDetails(lib, wire, trace, lang, go)
                    node != null -> NodeDetails(lib, node, lang, go)
                    else -> Text(tr("Touchez un fil pour voir sa couleur, sa section et ses extrémités ; touchez un élément pour voir ses broches. Pincez pour zoomer.",
                        "Tap a wire to see its colour, section and ends; tap an element to see its pins. Pinch to zoom.", "المس سلكا أو عنصرا."),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun nodeTitle(lib: WiringLibrary, n: DiagramNode, lang: String): String = when (n.kind) {
    EndpointKind.PIN -> lib.connectors[n.ref]?.name?.get(lang) ?: n.ref
    EndpointKind.SPLICE -> lib.splices[n.ref]?.name ?: n.ref
    EndpointKind.GROUND -> lib.grounds[n.ref]?.name ?: n.ref
    EndpointKind.FUSE -> lib.fuses[n.ref]?.name ?: n.ref
    EndpointKind.RELAY -> lib.relays[n.ref]?.name ?: n.ref
}

private fun DrawScope.drawWire(pts: List<Offset>, color: String?, focus: Boolean, alpha: Float) {
    val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
    val spec = WireColors.parse(color)
    val width = if (focus) 6f else 4f
    if (focus) drawPath(path, Ink.highlight, style = Stroke(width = width + 8f))
    drawPath(path, Ink.line.copy(alpha = alpha), style = Stroke(width = width + 2f))
    if (spec == null) {
        drawPath(path, UNDOCUMENTED_WIRE.copy(alpha = alpha), style = Stroke(width = width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))))
    } else {
        drawPath(path, Color(spec.base.argb).copy(alpha = alpha), style = Stroke(width = width))
        spec.stripes.forEach { s ->
            drawPath(path, Color(s.argb).copy(alpha = alpha), style = Stroke(width = width / 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
        }
    }
}

private fun DrawScope.drawNode(n: DiagramNode, geom: Geometry, selected: Boolean) {
    val border = if (selected) Ink.highlight else Ink.line
    val bw = if (selected) 4f else 2f
    when (n.kind) {
        EndpointKind.SPLICE -> {
            drawCircle(Ink.line, radius = max(6f, n.w / 4), center = Offset(n.x + n.w / 2, n.y + n.h / 2))
            if (selected) drawCircle(Ink.highlight, radius = max(10f, n.w / 2), center = Offset(n.x + n.w / 2, n.y + n.h / 2), style = Stroke(3f))
        }
        EndpointKind.GROUND -> {
            val cx = n.x + n.w / 2
            val top = n.y + n.h / 3
            drawLine(border, Offset(cx, n.y), Offset(cx, top), strokeWidth = bw)
            listOf(1f, 0.65f, 0.3f).forEachIndexed { i, f ->
                val half = n.w / 2 * f
                val y = top + i * 7f
                drawLine(border, Offset(cx - half, y), Offset(cx + half, y), strokeWidth = bw)
            }
        }
        else -> {
            val fill = when (n.kind) {
                EndpointKind.FUSE -> Ink.fuse
                EndpointKind.RELAY -> Ink.relay
                else -> when (geom.lib.connectors[n.ref]?.kind) {
                    ConnectorKind.ECU -> Ink.ecu
                    ConnectorKind.INLINE -> Ink.inline
                    else -> Ink.component
                }
            }
            drawRect(fill, Offset(n.x, n.y), Size(n.w, n.h))
            drawRect(border, Offset(n.x, n.y), Size(n.w, n.h), style = Stroke(bw))
            if (n.kind == EndpointKind.FUSE) {
                val cy = n.y + n.h / 2
                drawLine(Ink.line, Offset(n.x + n.w * 0.3f, cy), Offset(n.x + n.w * 0.7f, cy), strokeWidth = 2f)
            }
        }
    }
}

@Composable
private fun WireDetails(lib: WiringLibrary, w: Wire, trace: WiringLibrary.TraceResult?, lang: String, go: (String) -> Unit) {
    Text(w.label.get(lang).ifBlank { tr("Fil", "Wire", "سلك") + " ${w.id}" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    WireColorText(w.color)
    Text(tr("Section : ", "Section: ", "المقطع: ") + (w.sectionMm2?.let { "$it mm²" } ?: tr("selon véhicule", "depends on vehicle", "حسب المركبة")), style = MaterialTheme.typography.bodySmall)
    Text(tr("De : ", "From: ", "من: ") + endpointName(lib, w.from, lang), style = MaterialTheme.typography.bodySmall)
    Text(tr("Vers : ", "To: ", "إلى: ") + endpointName(lib, w.to, lang), style = MaterialTheme.typography.bodySmall)
    listOf(w.from, w.to).firstNotNullOfOrNull { e -> if (e.kind == EndpointKind.PIN) lib.pins["${e.ref}#${e.pin}"] else null }?.let { p ->
        Text(tr("Tension / signal attendu : ", "Expected voltage / signal: ", "الجهد المتوقع: ") + expectedText(p, lang), style = MaterialTheme.typography.bodySmall)
    }
    ProvenanceBlock(w.provenance, null, lib)
    if (trace != null) {
        Text(tr("Parcours du fil", "Wire path", "مسار السلك"), fontWeight = FontWeight.SemiBold)
        Text("${trace.wires.size} " + tr("tronçon(s)", "segment(s)", "مقطع"), style = MaterialTheme.typography.bodySmall)
        if (trace.passedThrough.isNotEmpty()) Text(tr("Passe par : ", "Goes through: ", "يمر عبر: ") + trace.passedThrough.joinToString(", ") { endpointName(lib, it, lang) }, style = MaterialTheme.typography.bodySmall)
        Text(tr("Aboutit à : ", "Ends at: ", "ينتهي عند: ") + trace.ends.joinToString(", ") { endpointName(lib, it, lang) }, style = MaterialTheme.typography.bodySmall)
        val protections = trace.ends.filter { it.kind == EndpointKind.FUSE || it.kind == EndpointKind.RELAY }
        if (protections.isNotEmpty()) Text(tr("Fusible / relais : ", "Fuse / relay: ", "الفيوز / المرحل: ") + protections.joinToString(", ") { endpointName(lib, it, lang) }, style = MaterialTheme.typography.bodySmall)
        val firstPin = (listOf(trace.start) + trace.ends).firstOrNull { it.kind == EndpointKind.PIN }
        if (firstPin != null) OutlinedButton(onClick = { go(Routes.wiringMeasure(firstPin.ref, firstPin.pin)) }) { Text(tr("Mesurer à cette extrémité", "Measure at this end", "القياس عند هذا الطرف")) }
    }
}

@Composable
private fun NodeDetails(lib: WiringLibrary, n: DiagramNode, lang: String, go: (String) -> Unit) {
    Text(nodeTitle(lib, n, lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    when (n.kind) {
        EndpointKind.PIN -> {
            val c = lib.connectors[n.ref] ?: return
            Text(tr("Touchez une broche pour la mesurer :", "Tap a pin to measure it:", "المس طرفا لقياسه:"), style = MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                c.orderedPins.forEach { pin ->
                    val p = lib.pins["${c.id}#$pin"]
                    OutlinedButton(onClick = { go(Routes.wiringMeasure(c.id, pin)) }) { Text(pin + (p?.let { " " + it.function.get(lang).take(14) } ?: "")) }
                }
            }
            TextButton(onClick = { go(Routes.wiringConnector(c.id)) }) { Text(tr("Vue du connecteur et tableau des broches", "Connector view and pin table", "عرض الموصل")) }
            c.componentId?.let { cid -> TextButton(onClick = { go(Routes.wiringComponent(cid)) }) { Text(tr("Fiche composant", "Component sheet", "بطاقة المكون")) } }
        }
        EndpointKind.FUSE -> lib.fuses[n.ref]?.let { f ->
            Text(listOfNotNull(f.ratingA?.let { "$it A" }, f.location.get(lang).ifBlank { null }, f.feeds.get(lang).ifBlank { null }).joinToString(" • ").ifBlank { tr("Calibre et emplacement selon véhicule", "Rating and location depend on vehicle", "حسب المركبة") }, style = MaterialTheme.typography.bodySmall)
        }
        EndpointKind.RELAY -> lib.relays[n.ref]?.let { r -> r.terminals.forEach { (k, v) -> Text("$k : ${v.get(lang)}", style = MaterialTheme.typography.bodySmall) } }
        EndpointKind.GROUND -> lib.grounds[n.ref]?.let { g -> Text(g.location.get(lang).ifBlank { tr("Emplacement selon véhicule", "Location depends on vehicle", "حسب المركبة") }, style = MaterialTheme.typography.bodySmall) }
        EndpointKind.SPLICE -> lib.splices[n.ref]?.let { s -> Text(s.location.get(lang).ifBlank { tr("Épissure : jonction de plusieurs fils dans le faisceau", "Splice: junction of several wires in the harness", "وصلة") }, style = MaterialTheme.typography.bodySmall) }
    }
}
