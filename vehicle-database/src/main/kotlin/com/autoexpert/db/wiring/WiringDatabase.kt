package com.autoexpert.db.wiring

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Separate database for the wiring module: installing it never touches the diagnostic database. */
@Database(
    entities = [
        WiringPackEntity::class,
        WiringDiagramRow::class,
        WireColorRow::class,
        WireSectionRow::class,
        ConnectorRow::class,
        ConnectorPinRow::class,
        PinFunctionRow::class,
        ElectricalSpecificationRow::class,
        ComponentRow::class,
        ComponentReferenceRow::class,
        GearboxRow::class,
        GearboxSensorRow::class,
        EcuConnectionRow::class,
        FuseRow::class,
        RelayRow::class,
        GroundPointRow::class,
        CircuitPathRow::class,
        VehicleImageRow::class,
        TechnicalSourceRow::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class WiringDatabase : RoomDatabase() {
    abstract fun wiring(): WiringDao

    companion object {
        const val NAME = "wiring.db"

        /** The 18 projection tables, in the order of the specification. */
        val TABLES = listOf("WiringDiagrams", "WireColors", "WireSections", "Connectors", "ConnectorPins", "PinFunctions", "ElectricalSpecifications", "Components", "ComponentReferences", "Gearboxes", "GearboxSensors", "ECUConnections", "Fuses", "Relays", "GroundPoints", "CircuitPaths", "VehicleImages", "TechnicalSources")

        fun build(context: Context): WiringDatabase =
            Room.databaseBuilder(context.applicationContext, WiringDatabase::class.java, NAME).build()

        fun inMemory(context: Context): WiringDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, WiringDatabase::class.java).allowMainThreadQueries().build()
    }
}
