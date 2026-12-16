package com.autoexpert.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ManufacturerEntity::class, ModelEntity::class, EngineEntity::class, EngineCodeEntity::class, VehicleEntity::class,
        KnowledgePackEntity::class, DtcCodeEntity::class, DtcCauseEntity::class, SymptomEntity::class, DiagnosticTestEntity::class,
        RepairProcedureEntity::class, ReferenceValueEntity::class, ElectricalFaultEntity::class, MechanicalFaultEntity::class,
        PartEntity::class, KnowledgeRuleEntity::class, DiagnosticSessionEntity::class, RepairEntity::class,
        ObdSessionEntity::class, ObdSampleEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vehicles(): VehicleDao
    abstract fun knowledge(): KnowledgeDao
    abstract fun sessions(): SessionDao

    companion object {
        const val NAME = "auto_expert.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME).build()

        fun inMemory(context: Context): AppDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, AppDatabase::class.java).allowMainThreadQueries().build()
    }
}
