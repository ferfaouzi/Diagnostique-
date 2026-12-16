package com.autoexpert.diagnostic.core

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import com.autoexpert.db.wiring.WiringRepository
import com.autoexpert.engine.Txt
import com.autoexpert.wiring.DataStatus
import com.autoexpert.wiring.ImageKind
import com.autoexpert.wiring.Provenance
import com.autoexpert.wiring.TechnicalSource
import com.autoexpert.wiring.VehicleImage
import com.autoexpert.wiring.VehicleScope
import com.autoexpert.wiring.WiringIssue
import com.autoexpert.wiring.WiringUserData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * The user's own technical documents (PDF, SVG, PNG, JPG), copied into the app's private storage and
 * filed by vehicle and component. They are always marked "non vérifié": the app cannot check them.
 */
class WiringDocuments(private val context: Context, private val repo: WiringRepository) {
    val dir: File get() = File(context.filesDir, "wiring_docs").apply { mkdirs() }

    data class Meta(
        val caption: String,
        val kind: ImageKind,
        val componentId: String?,
        val scope: VehicleScope,
        val exactVehicle: Boolean,
        val sourceTitle: String,
        val license: String,
    )

    companion object {
        val SUPPORTED = mapOf(
            "application/pdf" to "pdf",
            "image/svg+xml" to "svg",
            "image/png" to "png",
            "image/jpeg" to "jpg",
        )

        fun mimeFromName(name: String): String? = when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            else -> null
        }
    }

    fun displayName(uri: Uri): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()

    fun mimeOf(uri: Uri): String? {
        val t = context.contentResolver.getType(uri)
        return if (t != null && t in SUPPORTED) t else mimeFromName(displayName(uri))
    }

    fun fileOf(img: VehicleImage): File = File(dir, img.file)

    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private suspend fun register(fileName: String, mime: String, meta: Meta): List<WiringIssue> {
        val id = "doc_" + UUID.randomUUID().toString().take(8)
        val sourceId = meta.sourceTitle.takeIf { it.isNotBlank() }?.let { "src_$id" }
        val image = VehicleImage(
            id = id,
            file = fileName,
            mime = mime,
            kind = meta.kind,
            componentId = meta.componentId,
            caption = Txt(meta.caption.ifBlank { fileName }),
            exactVehicle = meta.exactVehicle && !meta.scope.isUnrestricted,
            scope = meta.scope,
            provenance = Provenance(DataStatus.UNVERIFIED, sourceId, today(), 0),
        )
        return repo.updateUserPack { p ->
            val withSource = if (sourceId != null) WiringUserData.upsertSource(p, TechnicalSource(sourceId, meta.sourceTitle, license = meta.license)) else p
            WiringUserData.addImage(withSource, image)
        }
    }

    /** Copies the picked file into private storage, then files it. Unsupported formats are refused. */
    suspend fun import(uri: Uri, meta: Meta): Result<List<WiringIssue>> = withContext(Dispatchers.IO) {
        val mime = mimeOf(uri) ?: return@withContext Result.failure(IllegalArgumentException("Format non pris en charge (PDF, SVG, PNG ou JPG)."))
        val name = UUID.randomUUID().toString() + "." + SUPPORTED.getValue(mime)
        val target = File(dir, name)
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } } ?: error("Fichier illisible")
        }.onFailure { return@withContext Result.failure(it) }
        val issues = register(name, mime, meta)
        if (issues.any { it.error }) target.delete()
        Result.success(issues)
    }

    suspend fun importBitmap(bitmap: Bitmap, meta: Meta): List<WiringIssue> = withContext(Dispatchers.IO) {
        val name = UUID.randomUUID().toString() + ".jpg"
        val target = File(dir, name)
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        register(name, "image/jpeg", meta).also { if (it.any { i -> i.error }) target.delete() }
    }

    suspend fun delete(img: VehicleImage): List<WiringIssue> {
        val issues = repo.updateUserPack { WiringUserData.removeImage(it, img.id) }
        if (issues.none { it.error }) withContext(Dispatchers.IO) { fileOf(img).delete() }
        return issues
    }
}
