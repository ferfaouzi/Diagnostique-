package com.autoexpert.wiring

import com.autoexpert.engine.Txt

/**
 * The user's own wiring data (manual sheets, filed documents, photos). Everything entered by hand
 * is stored as [DataStatus.UNVERIFIED]: the app never promotes a manual entry to "confirmed".
 */
object WiringUserData {
    const val USER_PACK_ID = "wiring-user"

    fun empty(): WiringPack = WiringPack(
        packId = USER_PACK_ID,
        version = 1,
        title = Txt("Mes données de câblage", "My wiring data", "بيانات الأسلاك الخاصة بي"),
        description = Txt("Fiches saisies et documents importés par l'utilisateur (non vérifiés).", "Sheets and documents entered by the user (unverified).", "بيانات أدخلها المستخدم (غير موثقة)."),
    )

    private fun unverified(p: Provenance) = p.copy(status = DataStatus.UNVERIFIED)

    fun upsertSource(pack: WiringPack, s: TechnicalSource): WiringPack =
        pack.copy(sources = pack.sources.filter { it.id != s.id } + s)

    fun addImage(pack: WiringPack, img: VehicleImage): WiringPack =
        pack.copy(images = pack.images.filter { it.id != img.id } + img.copy(provenance = unverified(img.provenance)))

    fun removeImage(pack: WiringPack, id: String): WiringPack = pack.copy(images = pack.images.filter { it.id != id })

    /**
     * Adds or replaces a hand-entered connector and its pins. A connector with documented wire
     * colours must be tied to a vehicle (make and model at least), otherwise it is refused.
     */
    fun upsertConnector(pack: WiringPack, connector: Connector, pins: List<ConnectorPin>): Result<WiringPack> {
        if (connector.scope.makes.isEmpty() || connector.scope.models.isEmpty()) {
            return Result.failure(IllegalArgumentException("Une fiche saisie doit être rattachée à un véhicule (marque et modèle au minimum)."))
        }
        val badColor = pins.firstOrNull { !it.color.isNullOrBlank() && WireColors.parse(it.color) == null }
        if (badColor != null) return Result.failure(IllegalArgumentException("Couleur de fil inconnue : ${badColor.color}"))
        val c = connector.copy(provenance = unverified(connector.provenance))
        val ps = pins.map { it.copy(connectorId = c.id, provenance = unverified(it.provenance), color = it.color?.trim()?.uppercase()?.ifBlank { null }) }
        return Result.success(
            pack.copy(
                connectors = pack.connectors.filter { it.id != c.id } + c,
                pins = pack.pins.filter { it.connectorId != c.id } + ps,
            ),
        )
    }

    fun removeConnector(pack: WiringPack, id: String): WiringPack =
        pack.copy(connectors = pack.connectors.filter { it.id != id }, pins = pack.pins.filter { it.connectorId != id })

    fun upsertReference(pack: WiringPack, r: ComponentReference): WiringPack =
        pack.copy(references = pack.references.filter { it.id != r.id } + r.copy(provenance = unverified(r.provenance)))

    fun removeReference(pack: WiringPack, id: String): WiringPack = pack.copy(references = pack.references.filter { it.id != id })
}
