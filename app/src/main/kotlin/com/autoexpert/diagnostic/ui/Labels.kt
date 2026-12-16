package com.autoexpert.diagnostic.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.engine.Aspiration
import com.autoexpert.engine.Confidence
import com.autoexpert.engine.DataScope
import com.autoexpert.engine.FuelType
import com.autoexpert.engine.InjectionType
import com.autoexpert.engine.SafetyLevel
import com.autoexpert.engine.Strength
import com.autoexpert.engine.Txt
import com.autoexpert.engine.VehicleProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Labels shared by several screens. Kept as Txt so they also work outside composition. */
object L {
    fun fuel(f: FuelType?): Txt = when (f) {
        FuelType.PETROL -> Txt("Essence", "Petrol", "بنزين")
        FuelType.DIESEL -> Txt("Diesel", "Diesel", "ديزل")
        FuelType.HYBRID -> Txt("Hybride", "Hybrid", "هجين")
        FuelType.ELECTRIC -> Txt("Électrique", "Electric", "كهربائي")
        FuelType.LPG -> Txt("GPL", "LPG", "غاز مسال")
        null -> Txt("Non renseigné", "Not specified", "غير محدد")
    }

    fun aspiration(a: Aspiration?): Txt = when (a) {
        Aspiration.NATURAL -> Txt("Atmosphérique", "Naturally aspirated", "تنفس طبيعي")
        Aspiration.TURBO -> Txt("Turbo", "Turbo", "توربو")
        null -> Txt("Non renseigné", "Not specified", "غير محدد")
    }

    fun injection(i: InjectionType): Txt = when (i) {
        InjectionType.INDIRECT -> Txt("Injection indirecte", "Port injection", "حقن غير مباشر")
        InjectionType.DIRECT -> Txt("Injection directe essence", "Gasoline direct injection", "حقن مباشر بنزين")
        InjectionType.COMMON_RAIL -> Txt("Common rail", "Common rail", "سكة مشتركة")
        InjectionType.UNIT_INJECTOR -> Txt("Injecteur-pompe", "Unit injector", "حاقن مضخة")
        InjectionType.DISTRIBUTOR_PUMP -> Txt("Pompe distributrice", "Distributor pump", "مضخة موزعة")
        InjectionType.CARBURETOR -> Txt("Carburateur", "Carburettor", "مكربن")
        InjectionType.UNKNOWN -> Txt("Non renseigné", "Not specified", "غير محدد")
    }

    fun confidence(c: Confidence): Txt = when (c) {
        Confidence.LOW -> Txt("Confiance faible", "Low confidence", "ثقة ضعيفة")
        Confidence.MEDIUM -> Txt("Confiance moyenne", "Medium confidence", "ثقة متوسطة")
        Confidence.HIGH -> Txt("Confiance élevée", "High confidence", "ثقة عالية")
    }

    fun confidenceColor(c: Confidence): Color = when (c) {
        Confidence.LOW -> Palette.Warn
        Confidence.MEDIUM -> Palette.BlueLight
        Confidence.HIGH -> Palette.Ok
    }

    fun strength(s: Strength): Txt = when (s) {
        Strength.EXCLUDES -> Txt("exclut", "excludes", "يستبعد")
        Strength.STRONG_AGAINST -> Txt("fortement contre", "strongly against", "ضد بقوة")
        Strength.MODERATE_AGAINST -> Txt("plutôt contre", "moderately against", "ضد نوعا ما")
        Strength.WEAK_AGAINST -> Txt("légèrement contre", "slightly against", "ضد قليلا")
        Strength.WEAK_FOR -> Txt("légèrement pour", "slightly for", "مع قليلا")
        Strength.MODERATE_FOR -> Txt("plutôt pour", "moderately for", "مع نوعا ما")
        Strength.STRONG_FOR -> Txt("fortement pour", "strongly for", "مع بقوة")
        Strength.CONFIRMS -> Txt("confirme", "confirms", "يؤكد")
    }

    fun safety(s: SafetyLevel): Txt = when (s) {
        SafetyLevel.NONE -> Txt("")
        SafetyLevel.CAUTION -> Txt("Prudence", "Caution", "حذر")
        SafetyLevel.DO_NOT_DRIVE -> Txt("Ne pas rouler", "Do not drive", "لا تقد السيارة")
        SafetyLevel.HIGH_VOLTAGE -> Txt("Haute tension", "High voltage", "جهد عالٍ")
        SafetyLevel.AIRBAG -> Txt("Airbag / pyrotechnie", "Airbag / pyrotechnics", "الوسائد الهوائية")
    }

    fun scope(s: DataScope): Txt = when (s) {
        DataScope.GENERIC -> Txt("Donnée générique", "Generic data", "بيانات عامة")
        DataScope.ENGINE_SPECIFIC -> Txt("Spécifique moteur – à vérifier", "Engine-specific – verify", "خاص بالمحرك – للتحقق")
        DataScope.MANUFACTURER -> Txt("Spécifique constructeur – à vérifier", "Manufacturer-specific – verify", "خاص بالصانع – للتحقق")
    }

    fun vehicleSummary(v: VehicleProfile, lang: String): String = listOfNotNull(
        "${v.make} ${v.model}".trim().ifBlank { null },
        v.year?.toString(),
        v.fuel?.let { fuel(it).get(lang) },
        v.engineCode.ifBlank { null },
    ).joinToString(" • ")

    private val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
    fun date(t: Long): String = synchronized(dateFmt) { dateFmt.format(Date(t)) }

    fun pct(p: Double): String = "%.0f %%".format(Locale.US, p * 100)

    fun num(v: Double): String = if (kotlin.math.abs(v) >= 100) "%.0f".format(Locale.US, v) else "%.2f".format(Locale.US, v).trimEnd('0').trimEnd('.')
}

@Composable
@ReadOnlyComposable
fun lang(): String = LocalLang.current
