package com.autoexpert.db

import com.autoexpert.engine.Aspiration
import com.autoexpert.engine.FuelType
import com.autoexpert.engine.InjectionType
import com.autoexpert.engine.VehicleProfile

fun VehicleEntity.toProfile(): VehicleProfile = VehicleProfile(
    make = make,
    model = model,
    year = year,
    fuel = fuel?.let { runCatching { FuelType.valueOf(it) }.getOrNull() },
    aspiration = aspiration?.let { runCatching { Aspiration.valueOf(it) }.getOrNull() },
    injection = runCatching { InjectionType.valueOf(injection) }.getOrDefault(InjectionType.UNKNOWN),
    engineCode = engineCode,
    displacementCc = displacementCc,
    powerKw = powerKw,
    vin = vin,
    mileageKm = mileageKm,
)

fun VehicleProfile.toEntity(id: Long = 0, label: String, createdAt: Long): VehicleEntity = VehicleEntity(
    id = id,
    label = label,
    make = make,
    model = model,
    year = year,
    fuel = fuel?.name,
    aspiration = aspiration?.name,
    injection = injection.name,
    engineCode = engineCode,
    displacementCc = displacementCc,
    powerKw = powerKw,
    vin = vin,
    mileageKm = mileageKm,
    createdAt = createdAt,
)
