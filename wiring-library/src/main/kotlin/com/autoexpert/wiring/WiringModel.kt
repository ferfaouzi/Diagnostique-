package com.autoexpert.wiring

import com.autoexpert.engine.FuelType
import com.autoexpert.engine.Txt
import com.autoexpert.engine.VehicleProfile
import kotlinx.serialization.Serializable

/**
 * Wiring library model. Every technical item carries its [Provenance]: where the data comes from,
 * for which vehicle, when it was checked and how reliable it is. Nothing is ever shown as
 * manufacturer data unless its status is [DataStatus.CONFIRMED] with a source and a vehicle scope.
 */
@Serializable
enum class DataStatus {
    /** Checked against a cited manufacturer or equivalent document for the given vehicle scope. */
    CONFIRMED,
    /** General engineering knowledge valid for a family of parts, not tied to a vehicle. */
    GENERIC,
    /** Entered by a user or taken from a secondary source and not checked. */
    UNVERIFIED,
}

@Serializable
data class TechnicalSource(
    val id: String,
    val title: String,
    val publisher: String = "",
    val reference: String = "",
    val url: String = "",
    /** Usage rights stated by the person who imported the data (e.g. "licence atelier"). */
    val license: String = "",
    val notes: String = "",
)

@Serializable
data class Provenance(
    val status: DataStatus = DataStatus.GENERIC,
    val sourceId: String? = null,
    /** ISO date (yyyy-MM-dd) of the last check against the source. */
    val verifiedOn: String? = null,
    /** 1 (weak) to 5 (manufacturer document checked on the vehicle). 0 = not rated. */
    val reliability: Int = 0,
) {
    companion object {
        val GENERIC = Provenance(DataStatus.GENERIC)
    }
}

/** Vehicles a technical item belongs to. Empty fields mean "not restricted". */
@Serializable
data class VehicleScope(
    val makes: Set<String> = emptySet(),
    val models: Set<String> = emptySet(),
    val yearFrom: Int? = null,
    val yearTo: Int? = null,
    val versions: Set<String> = emptySet(),
    val engineCodes: Set<String> = emptySet(),
    val fuels: Set<FuelType> = emptySet(),
    val displacementsCc: Set<Int> = emptySet(),
    val powersKw: Set<Int> = emptySet(),
    val ecuTypes: Set<String> = emptySet(),
) {
    val isUnrestricted: Boolean
        get() = makes.isEmpty() && models.isEmpty() && yearFrom == null && yearTo == null && versions.isEmpty() &&
            engineCodes.isEmpty() && fuels.isEmpty() && displacementsCc.isEmpty() && powersKw.isEmpty() && ecuTypes.isEmpty()

    /**
     * Exact matching used for vehicle-specific data: every restricted field must be known on the
     * vehicle and match. An unknown vehicle attribute does NOT match a restricted field, so a
     * schematic is never attributed to a vehicle whose version could not be established.
     */
    fun matchesExactly(v: VehicleProfile, version: String = "", ecuType: String = ""): Boolean {
        fun ci(set: Set<String>, value: String) = set.isEmpty() || (value.isNotBlank() && set.any { it.equals(value.trim(), ignoreCase = true) })
        if (!ci(makes, v.make) || !ci(models, v.model) || !ci(versions, version) || !ci(engineCodes, v.engineCode) || !ci(ecuTypes, ecuType)) return false
        if (yearFrom != null || yearTo != null) {
            val y = v.year ?: return false
            if (yearFrom != null && y < yearFrom) return false
            if (yearTo != null && y > yearTo) return false
        }
        if (fuels.isNotEmpty() && (v.fuel == null || v.fuel !in fuels)) return false
        if (displacementsCc.isNotEmpty() && (v.displacementCc == null || v.displacementCc !in displacementsCc)) return false
        if (powersKw.isNotEmpty() && (v.powerKw == null || v.powerKw !in powersKw)) return false
        return true
    }

    fun describe(): String = listOfNotNull(
        makes.joinToString("/").ifBlank { null },
        models.joinToString("/").ifBlank { null },
        when { yearFrom != null && yearTo != null -> "$yearFrom–$yearTo"; yearFrom != null -> "≥ $yearFrom"; yearTo != null -> "≤ $yearTo"; else -> null },
        versions.joinToString("/").ifBlank { null },
        engineCodes.joinToString("/").ifBlank { null },
        displacementsCc.joinToString("/") { "$it cm³" }.ifBlank { null },
        powersKw.joinToString("/") { "$it kW" }.ifBlank { null },
        ecuTypes.joinToString("/").ifBlank { null },
    ).joinToString(" • ")
}

@Serializable
enum class ComponentCategory { ENGINE, ELECTRICAL, TRANSMISSION, CHASSIS, BODY, CLIMATE }

/** Electrical role of a pin. Terminal numbers follow DIN 72552 where applicable. */
@Serializable
enum class PinRole {
    SUPPLY_PERMANENT, // 30
    SUPPLY_IGNITION, // 15
    SUPPLY_RELAY, // 87
    GROUND, // 31
    SENSOR_REFERENCE, // regulated reference, usually 5 V
    SENSOR_GROUND,
    SIGNAL_ANALOG,
    SIGNAL_FREQUENCY,
    SIGNAL_PWM,
    SIGNAL_DIGITAL,
    ACTUATOR_CONTROL, // switched by the ECU (often to ground)
    ACTUATOR_SUPPLY,
    CAN_HIGH,
    CAN_LOW,
    LIN,
    K_LINE,
    SHIELD,
    NOT_USED,
    OTHER,
}

@Serializable
enum class ConnectorKind { COMPONENT, ECU, INLINE, FUSE_BOX, RELAY_SOCKET, DIAGNOSTIC }

@Serializable
data class Component(
    val id: String,
    val name: Txt,
    val category: ComponentCategory,
    /** Submenu of the "Schémas & câblage" tab, e.g. "sensors", "injectors", "maf". */
    val menus: Set<String> = emptySet(),
    val description: Txt = Txt.EMPTY,
    val location: Txt = Txt.EMPTY,
    val operation: Txt = Txt.EMPTY,
    val diagnosis: List<Txt> = emptyList(),
    val relatedDtcs: List<String> = emptyList(),
    /** Generic connector layouts seen on this kind of part. Never imposed on a specific vehicle. */
    val typicalConnectors: List<String> = emptyList(),
    val safety: Txt? = null,
    /** Resistance/continuity measurements are refused on this component (airbag squibs, HV parts, ECUs). */
    val noResistanceMeasurement: Boolean = false,
    val scope: VehicleScope = VehicleScope(),
    val provenance: Provenance = Provenance.GENERIC,
)

@Serializable
data class ComponentReference(
    val id: String,
    val componentId: String,
    val partNumber: String,
    val supplier: String = "",
    val scope: VehicleScope = VehicleScope(),
    val connectorId: String? = null,
    val provenance: Provenance,
)

@Serializable
data class Connector(
    val id: String,
    val name: Txt,
    val kind: ConnectorKind = ConnectorKind.COMPONENT,
    val componentId: String? = null,
    val code: String = "",
    val pinCount: Int,
    /** Front-view layout: pins are drawn on `rows` rows, in `pinOrder` order (defaults to 1..pinCount). */
    val rows: Int = 1,
    val pinOrder: List<String> = emptyList(),
    val location: Txt = Txt.EMPTY,
    val viewNote: Txt = Txt.EMPTY,
    val scope: VehicleScope = VehicleScope(),
    val provenance: Provenance = Provenance.GENERIC,
) {
    val orderedPins: List<String> get() = pinOrder.ifEmpty { (1..pinCount).map { it.toString() } }
}

@Serializable
data class ConnectorPin(
    val connectorId: String,
    val pin: String,
    val role: PinRole,
    val function: Txt,
    /** Wire colour code(s) per DIN IEC 60757, e.g. "RD/BK". Null = not documented. */
    val color: String? = null,
    val sectionMm2: Double? = null,
    val nominalVoltage: String? = null,
    val expected: Txt? = null,
    val signal: Txt? = null,
    val currentA: String? = null,
    val provenance: Provenance = Provenance.GENERIC,
)

@Serializable
enum class EndpointKind { PIN, SPLICE, GROUND, FUSE, RELAY }

@Serializable
data class Endpoint(val kind: EndpointKind, val ref: String, val pin: String = "") {
    val key: String get() = "${kind.name}:$ref:$pin"
    companion object {
        fun pin(connectorId: String, pin: String) = Endpoint(EndpointKind.PIN, connectorId, pin)
    }
}

@Serializable
data class Wire(
    val id: String,
    val from: Endpoint,
    val to: Endpoint,
    val color: String? = null,
    val sectionMm2: Double? = null,
    val circuit: String = "",
    val label: Txt = Txt.EMPTY,
    val provenance: Provenance = Provenance.GENERIC,
)

@Serializable
data class Fuse(val id: String, val name: String, val ratingA: Double? = null, val location: Txt = Txt.EMPTY, val feeds: Txt = Txt.EMPTY, val provenance: Provenance = Provenance.GENERIC)

@Serializable
data class Relay(val id: String, val name: String, val location: Txt = Txt.EMPTY, val terminals: Map<String, Txt> = emptyMap(), val provenance: Provenance = Provenance.GENERIC)

@Serializable
data class GroundPoint(val id: String, val name: String, val location: Txt = Txt.EMPTY, val provenance: Provenance = Provenance.GENERIC)

@Serializable
data class Splice(val id: String, val name: String, val location: Txt = Txt.EMPTY, val provenance: Provenance = Provenance.GENERIC)

@Serializable
data class Circuit(val id: String, val name: Txt)

/** Position of an element on a schematic, in abstract units (the viewer scales them). */
@Serializable
data class DiagramNode(val kind: EndpointKind, val ref: String, val x: Float, val y: Float, val w: Float = 120f, val h: Float = 60f, val label: String = "")

@Serializable
data class WiringDiagram(
    val id: String,
    val title: Txt,
    val menus: Set<String> = emptySet(),
    val description: Txt = Txt.EMPTY,
    val nodes: List<DiagramNode>,
    val wires: List<String>,
    val circuits: List<Circuit> = emptyList(),
    val scope: VehicleScope = VehicleScope(),
    val provenance: Provenance = Provenance.GENERIC,
)

@Serializable
enum class GearboxType { MANUAL, AUTOMATIC, DCT, CVT, AMT }

@Serializable
data class GearboxSensor(val name: Txt, val kind: String, val signal: Txt = Txt.EMPTY, val check: Txt = Txt.EMPTY)

@Serializable
data class Gearbox(
    val id: String,
    val name: String,
    val family: String,
    val type: GearboxType,
    val gears: String = "",
    val manufacturerRef: String = "",
    val description: Txt = Txt.EMPTY,
    val controlUnit: Txt = Txt.EMPTY,
    val sensors: List<GearboxSensor> = emptyList(),
    val actuators: List<GearboxSensor> = emptyList(),
    val connectorIds: List<String> = emptyList(),
    val oilTemperature: Txt = Txt.EMPTY,
    val diagnosis: List<Txt> = emptyList(),
    val warning: Txt? = null,
    val scope: VehicleScope = VehicleScope(),
    val provenance: Provenance = Provenance.GENERIC,
)

@Serializable
data class ElectricalSpecification(
    val id: String,
    val componentId: String,
    val connectorId: String? = null,
    val pin: String? = null,
    val parameter: Txt,
    val min: Double? = null,
    val max: Double? = null,
    val unit: String,
    val conditions: Txt,
    val scope: VehicleScope = VehicleScope(),
    val provenance: Provenance = Provenance.GENERIC,
)

@Serializable
enum class ImageKind { PHOTO, ILLUSTRATION, CONNECTOR_VIEW, LOCATION, EXPLODED, SCHEMATIC_DOCUMENT }

@Serializable
data class VehicleImage(
    val id: String,
    /** File name inside the app's private storage (imported) or an asset path ("asset:..."). */
    val file: String,
    val mime: String,
    val kind: ImageKind,
    val componentId: String? = null,
    val caption: Txt = Txt.EMPTY,
    /** True only if the picture shows the exact part of the vehicle scope (not a lookalike). */
    val exactVehicle: Boolean = false,
    val scope: VehicleScope = VehicleScope(),
    val provenance: Provenance = Provenance(DataStatus.UNVERIFIED),
)

@Serializable
data class EcuConnection(
    val ecuConnectorId: String,
    val ecuPin: String,
    val componentId: String,
    val connectorId: String,
    val pin: String,
    val wireIds: List<String> = emptyList(),
    val provenance: Provenance = Provenance.GENERIC,
)

@Serializable
data class WiringPack(
    val packId: String,
    val version: Int,
    val title: Txt,
    val description: Txt = Txt.EMPTY,
    val sources: List<TechnicalSource> = emptyList(),
    val components: List<Component> = emptyList(),
    val references: List<ComponentReference> = emptyList(),
    val connectors: List<Connector> = emptyList(),
    val pins: List<ConnectorPin> = emptyList(),
    val wires: List<Wire> = emptyList(),
    val fuses: List<Fuse> = emptyList(),
    val relays: List<Relay> = emptyList(),
    val grounds: List<GroundPoint> = emptyList(),
    val splices: List<Splice> = emptyList(),
    val diagrams: List<WiringDiagram> = emptyList(),
    val gearboxes: List<Gearbox> = emptyList(),
    val specifications: List<ElectricalSpecification> = emptyList(),
    val images: List<VehicleImage> = emptyList(),
    val ecuConnections: List<EcuConnection> = emptyList(),
)
