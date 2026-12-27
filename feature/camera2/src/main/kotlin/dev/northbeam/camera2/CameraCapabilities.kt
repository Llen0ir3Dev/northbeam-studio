package dev.northbeam.camera2

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.util.Range

data class CameraInfo(
    val id: String,
    val facingLabel: String,
    val hardwareLevelLabel: String,
    val sensorOrientation: Int,
    val maxDigitalZoom: Float,
    val flashAvailable: Boolean,
    val hasContinuousAf: Boolean,
    val maxPreviewWidth: Int,
    val maxPreviewHeight: Int,
    val supports720p30: Boolean,
    val exposureRange: Range<Float>?,
)

data class CameraProbe(val cameras: List<CameraInfo>, val error: String? = null)

fun probeCameras(context: Context): CameraProbe {
    val manager = context.getSystemService(CameraManager::class.java)
        ?: return CameraProbe(emptyList(), "CameraManager unavailable")
    return runCatching {
        val list = manager.cameraIdList.mapNotNull { id ->
            val c = manager.getCameraCharacteristics(id)
            val facing = when (c.get(CameraCharacteristics.LENS_FACING)) {
                CameraCharacteristics.LENS_FACING_FRONT -> "Front"
                CameraCharacteristics.LENS_FACING_BACK -> "Back"
                else -> "External"
            }
            val level = when (c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                else -> "UNKNOWN"
            }
            val stream = c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val previewSizes = stream?.getOutputSizes(SurfaceTexture::class.java) ?: emptyArray()
            val maxSize = previewSizes.maxByOrNull { it.width.toLong() * it.height }
            val afModes = c.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
            val fpsRanges = c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES) ?: emptyArray()
            CameraInfo(
                id = id,
                facingLabel = facing,
                hardwareLevelLabel = level,
                sensorOrientation = c.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0,
                maxDigitalZoom = c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f,
                flashAvailable = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false,
                hasContinuousAf = CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE in afModes ||
                    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO in afModes,
                maxPreviewWidth = maxSize?.width ?: 0,
                maxPreviewHeight = maxSize?.height ?: 0,
                supports720p30 = previewSizes.any { it.width >= 1280 || it.height >= 720 } &&
                    fpsRanges.any { it.lower <= 30 && it.upper >= 30 },
                exposureRange = c.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE),
            )
        }
        CameraProbe(list)
    }.getOrElse { CameraProbe(emptyList(), it.message ?: "Camera probe failed") }
}
