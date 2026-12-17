package com.autoexpert.diagnostic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.autoexpert.diagnostic.AppContainer
import com.autoexpert.diagnostic.core.AppSettings
import com.autoexpert.diagnostic.obd.ObdManager
import com.autoexpert.diagnostic.ui.Routes
import com.autoexpert.diagnostic.ui.components.Banner
import com.autoexpert.diagnostic.ui.components.BannerKind
import com.autoexpert.diagnostic.ui.theme.Palette
import com.autoexpert.diagnostic.ui.tr

private data class Tile(val title: String, val subtitle: String, val icon: ImageVector, val route: String)

@Composable
fun HomeScreen(container: AppContainer, settings: AppSettings, go: (String) -> Unit) {
    val ready by container.ready.collectAsState()
    val initError by container.initError.collectAsState()
    val obd by container.obd.state.collectAsState()
    val vehicle by produceState<String?>(null, settings.activeVehicleId, ready) {
        value = settings.activeVehicleId?.let { container.db.vehicles().get(it)?.label }
    }
    val tiles = listOf(
        Tile(tr("SCHÉMAS & CÂBLAGE", "WIRING & DIAGRAMS", "المخططات والأسلاك"), tr("Connecteurs, PIN, multimètre", "Connectors, pins, multimeter", "الموصلات والقياس"), Icons.Filled.Cable, Routes.WIRING),
        Tile(tr("ATELIER VIRTUEL", "VIRTUAL WORKSHOP", "الورشة الافتراضية"), tr("Panne cachée, multimètre, oscilloscope (simulation)", "Hidden fault, meter, scope (simulation)", "عطل مخفي، قياس، راسم (محاكاة)"), Icons.Filled.Engineering, Routes.SIM),
        Tile(tr("Diagnostic rapide", "Quick diagnosis", "تشخيص سريع"), tr("Symptôme → causes", "Symptom → causes", "عرض → أسباب"), Icons.Filled.FlashOn, Routes.setup("quick")),
        Tile(tr("Nouveau véhicule", "New vehicle", "مركبة جديدة"), tr("Identification, VIN", "Identification, VIN", "التعريف، VIN"), Icons.Filled.DirectionsCar, Routes.vehicleEdit(0)),
        Tile(tr("Scanner OBD2", "OBD2 scanner", "ماسح OBD2"), tr("ELM327 BT / BLE / Wi-Fi", "ELM327 BT / BLE / Wi-Fi", "ELM327"), Icons.Filled.Bluetooth, Routes.OBD),
        Tile(tr("Diagnostic manuel", "Manual diagnosis", "تشخيص يدوي"), tr("Questions guidées", "Guided questions", "أسئلة موجهة"), Icons.Filled.Psychology, Routes.setup("manual")),
        Tile(tr("Recherche DTC", "DTC lookup", "بحث عن رمز"), tr("Codes génériques SAE", "Generic SAE codes", "رموز SAE العامة"), Icons.Filled.Search, Routes.dtc()),
        Tile(tr("Moteur essence", "Petrol engine", "محرك البنزين"), tr("Injection, allumage…", "Injection, ignition…", "الحقن، الإشعال…"), Icons.Filled.LocalGasStation, Routes.library("petrol")),
        Tile(tr("Moteur diesel", "Diesel engine", "محرك الديزل"), tr("Common rail, FAP, turbo…", "Common rail, DPF, turbo…", "السكة المشتركة، الفلتر…"), Icons.Filled.Speed, Routes.library("diesel")),
        Tile(tr("Électricité automobile", "Automotive electrics", "كهرباء السيارات"), tr("Atelier multimètre", "Multimeter workshop", "ورشة المقياس"), Icons.Filled.ElectricalServices, Routes.ELECTRICAL),
        Tile(tr("Boîte de vitesses", "Gearbox", "علبة السرعات"), tr("Transmission et châssis", "Driveline and chassis", "النقل والهيكل"), Icons.Filled.SettingsSuggest, Routes.library("transmission")),
        Tile(tr("Historique", "History", "السجل"), tr("Par véhicule", "Per vehicle", "حسب المركبة"), Icons.Filled.History, Routes.HISTORY),
        Tile(tr("Base technique", "Technical library", "المكتبة التقنية"), tr("Pannes, tests, valeurs", "Faults, tests, values", "أعطال، اختبارات"), Icons.AutoMirrored.Filled.MenuBook, Routes.library("all")),
        Tile(tr("Paramètres", "Settings", "الإعدادات"), tr("Langue, thème, sauvegarde", "Language, theme, backup", "اللغة، المظهر"), Icons.Filled.Settings, Routes.SETTINGS),
        Tile(tr("Diagnostic visuel", "Visual diagnosis", "تشخيص بالصورة"), tr("Photo de code / voyants", "Code photo / warning lights", "صورة الرمز / الأضواء"), Icons.Filled.CameraAlt, Routes.VISUAL),
    )
    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("home_grid"),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(Palette.Anthracite, Color(0xFF1E3A5F))))
                    .padding(18.dp),
            ) {
                Text("AUTO EXPERT", color = Palette.BlueLight, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text("Diagnostic AI", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(tr("100 % hors ligne • moteur de règles local", "100% offline • local rule engine", "دون اتصال 100% • محرك قواعد محلي"),
                    color = Color(0xFFB9C1CC), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { go(Routes.VEHICLES) }) {
                    Icon(Icons.Filled.DirectionsCar, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(vehicle ?: tr("Aucun véhicule actif – choisir", "No active vehicle – choose", "لا توجد مركبة نشطة – اختر"), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
                if (obd.status == ObdManager.Status.CONNECTED) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { go(Routes.OBD) }) {
                        Icon(Icons.Filled.Tune, null, tint = Palette.Ok, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("OBD2 : ${obd.transport}${if (obd.simulated) " (SIMULATION)" else ""}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (!ready || initError != null) item(span = { GridItemSpan(maxLineSpan) }) {
            if (initError != null) Banner(tr("Erreur de chargement de la base : ", "Knowledge base load error: ", "خطأ في تحميل القاعدة: ") + initError, BannerKind.DANGER)
            else Banner(tr("Chargement de la base technique…", "Loading the technical base…", "جارٍ تحميل القاعدة التقنية…"))
        }
        items(tiles) { t ->
            Card(
                onClick = { go(t.route) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.height(124.dp),
            ) {
                Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(t.icon, null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column {
                        Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Text(t.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            }
        }
    }
}
