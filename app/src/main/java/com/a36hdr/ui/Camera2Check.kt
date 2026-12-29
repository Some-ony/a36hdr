package com.a36hdr.ui

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private data class Lens(
    val id: String,
    val public: Boolean,
    val front: Boolean,
    val focal: Float?,
    val level: Int?,
    val raw: Boolean,
    val manual: Boolean,
)

/** Ids seen on the A36 besides the public ones; a refused or missing id is simply skipped. */
private val EXTRA_IDS = listOf("4", "23", "56", "58", "60")

private fun lenses(context: Context): List<Lens> {
    val manager = context.getSystemService(CameraManager::class.java)
    val public = runCatching { manager.cameraIdList.toList() }.getOrDefault(emptyList())
    return (public + EXTRA_IDS).distinct().mapNotNull { id ->
        runCatching {
            val c = manager.getCameraCharacteristics(id)
            val caps = c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
            Lens(
                id = id,
                public = id in public,
                front = c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT,
                focal = c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull(),
                level = c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL),
                raw = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW in caps,
                manual = CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR in caps,
            )
        }.getOrNull()
    }
}

private fun levelName(level: Int?) = when (level) {
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
    else -> "?"
}

/** What Camera2 reports for every lens this app is allowed to query. Read only, needs no permission. */
@Composable
fun Camera2Section() {
    val context = LocalContext.current
    var list by remember { mutableStateOf<List<Lens>?>(null) }
    LaunchedEffect(Unit) { list = withContext(Dispatchers.IO) { lenses(context) } }
    Section(tr("فحص Camera2", "Camera2 check")) {
        val found = list
        if (found == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
        else if (found.isEmpty()) InfoRow("Camera2", tr("تعذرت قراءة الكاميرات", "Could not read the cameras"))
        found?.forEach { lens ->
            val side = if (lens.front) tr("أمامية", "Front") else tr("خلفية", "Back")
            val focal = lens.focal?.let { String.format(Locale.US, " %.2f mm", it) } ?: ""
            val visible = if (lens.public) tr("ظاهرة للتطبيقات", "Visible to apps") else tr("مخفية عن التطبيقات", "Hidden from apps")
            val yes = tr("نعم", "yes")
            val no = tr("لا", "no")
            InfoRow(
                "ID ${lens.id} · $side$focal",
                "${levelName(lens.level)} · RAW: ${if (lens.raw) yes else no} · " +
                    tr("يدوي: ", "Manual: ") + (if (lens.manual) yes else no) + " · " + visible,
            )
        }
    }
}
