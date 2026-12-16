package com.autoexpert.db.wiring

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface WiringDao {
    @Query("SELECT * FROM WiringPacks ORDER BY builtIn DESC, installedAt")
    fun packs(): List<WiringPackEntity>

    @Query("SELECT * FROM WiringPacks WHERE packId = :packId")
    fun pack(packId: String): WiringPackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun upsertPack(p: WiringPackEntity)

    @Query("DELETE FROM WiringPacks WHERE packId = :packId")
    fun deletePack(packId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertWiringDiagram(rows: List<WiringDiagramRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertWireColor(rows: List<WireColorRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertWireSection(rows: List<WireSectionRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertConnector(rows: List<ConnectorRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertConnectorPin(rows: List<ConnectorPinRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertPinFunction(rows: List<PinFunctionRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertElectricalSpecification(rows: List<ElectricalSpecificationRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertComponent(rows: List<ComponentRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertComponentReference(rows: List<ComponentReferenceRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertGearbox(rows: List<GearboxRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertGearboxSensor(rows: List<GearboxSensorRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertEcuConnection(rows: List<EcuConnectionRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertFuse(rows: List<FuseRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertRelay(rows: List<RelayRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertGroundPoint(rows: List<GroundPointRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertCircuitPath(rows: List<CircuitPathRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertVehicleImage(rows: List<VehicleImageRow>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun insertTechnicalSource(rows: List<TechnicalSourceRow>)
}
