package com.papershield.eyecare.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.CameraFront
import androidx.compose.material.icons.filled.FilterFrames
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.papershield.eyecare.engine.ForegroundAppMonitor
import com.papershield.eyecare.model.EyeCareSettings
import com.papershield.eyecare.model.LiveEngineStatus
import com.papershield.eyecare.ui.theme.PaperShieldTheme
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val viewModel: EyeCareViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PaperShieldTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val direction = if (settings.appLanguage == "fa") LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    PaperShieldScreen(viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaperShieldScreen(viewModel: EyeCareViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val liveStatus by viewModel.liveStatus.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val str = remember(settings.appLanguage) { appStrings(settings.appLanguage) }

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasUsagePermission by remember { mutableStateOf(ForegroundAppMonitor.hasUsageStatsPermission(context)) }
    var hasWriteSettings by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                hasUsagePermission = ForegroundAppMonitor.hasUsageStatsPermission(context)
                hasWriteSettings = Settings.System.canWrite(context)
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            viewModel.updateSettings { it.copy(distanceGuardEnabled = true) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("PaperShield", fontWeight = FontWeight.Bold)
                        Text(
                            str.appSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            val nextLang = if (settings.appLanguage == "fa") "en" else "fa"
                            viewModel.updateSettings { it.copy(appLanguage = nextLang) }
                        }
                    ) {
                        Text(str.langToggleLabel, fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MasterControlCard(
                str = str,
                settings = settings,
                liveStatus = liveStatus,
                hasOverlayPermission = hasOverlayPermission,
                accessibilityConnected = accessibilityConnected,
                onRefreshPermissions = {
                    hasOverlayPermission = Settings.canDrawOverlays(context)
                    hasUsagePermission = ForegroundAppMonitor.hasUsageStatsPermission(context)
                    hasWriteSettings = Settings.System.canWrite(context)
                },
                onRequestOverlay = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                    context.startActivity(intent)
                },
                onRequestAccessibility = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
                onToggleMaster = { enabled ->
                    hasOverlayPermission = Settings.canDrawOverlays(context)
                    if (!hasOverlayPermission && !accessibilityConnected) {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    } else {
                        viewModel.setMasterEnabled(enabled)
                    }
                },
                onToggleBoot = { checked ->
                    viewModel.updateSettings { it.copy(autoStartOnBoot = checked) }
                },
                onToggleAutoHidePrompts = { checked ->
                    viewModel.updateSettings { it.copy(autoHideOnSensitivePrompts = checked) }
                }
            )

            // 1. Dynamic Blue Light Filter
            FeatureToggleCard(
                icon = Icons.Default.WbSunny,
                title = str.blueLightTitle,
                subtitle = str.blueLightSubtitle,
                checked = settings.blueLightEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(blueLightEnabled = v) } }
            ) {
                InlineSwitchRow(
                    label = str.dynamicCurveLabel,
                    checked = settings.dynamicScheduleEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(dynamicScheduleEnabled = v) } }
                )

                if (settings.dynamicScheduleEnabled) {
                    LabeledSlider(
                        label = str.minDayIntensity,
                        valueText = "${(settings.minBlueLightIntensity * 100).roundToInt()}%",
                        value = settings.minBlueLightIntensity,
                        valueRange = 0f..0.50f,
                        onValueChange = { v ->
                            viewModel.updateSettings {
                                it.copy(
                                    minBlueLightIntensity = v,
                                    maxBlueLightIntensity = maxOf(it.maxBlueLightIntensity, v)
                                )
                            }
                        }
                    )
                    LabeledSlider(
                        label = str.maxNightIntensity,
                        valueText = "${(settings.maxBlueLightIntensity * 100).roundToInt()}%",
                        value = settings.maxBlueLightIntensity,
                        valueRange = 0.05f..0.85f,
                        onValueChange = { v ->
                            viewModel.updateSettings {
                                it.copy(
                                    maxBlueLightIntensity = v,
                                    minBlueLightIntensity = minOf(it.minBlueLightIntensity, v)
                                )
                            }
                        }
                    )
                    LabeledSlider(
                        label = str.rampStartHour,
                        valueText = "${settings.rampStartHour}:00",
                        value = settings.rampStartHour.toFloat(),
                        valueRange = 14f..21f,
                        steps = 6,
                        onValueChange = { v ->
                            val newStart = v.roundToInt()
                            viewModel.updateSettings {
                                it.copy(
                                    rampStartHour = newStart,
                                    rampPeakHour = maxOf(it.rampPeakHour, newStart + 1).coerceAtMost(23)
                                )
                            }
                        }
                    )
                    LabeledSlider(
                        label = str.rampPeakHour,
                        valueText = "${settings.rampPeakHour}:00",
                        value = settings.rampPeakHour.toFloat(),
                        valueRange = 19f..23f,
                        steps = 3,
                        onValueChange = { v ->
                            val newPeak = v.roundToInt()
                            viewModel.updateSettings {
                                it.copy(
                                    rampPeakHour = newPeak,
                                    rampStartHour = minOf(it.rampStartHour, newPeak - 1).coerceAtLeast(14)
                                )
                            }
                        }
                    )
                    LabeledSlider(
                        label = str.morningResetHour,
                        valueText = "${settings.morningResetHour}:00",
                        value = settings.morningResetHour.toFloat(),
                        valueRange = 4f..10f,
                        steps = 5,
                        onValueChange = { v ->
                            viewModel.updateSettings { it.copy(morningResetHour = v.roundToInt()) }
                        }
                    )
                } else {
                    LabeledSlider(
                        label = str.manualIntensity,
                        valueText = "${(settings.manualBlueLightIntensity * 100).roundToInt()}%",
                        value = settings.manualBlueLightIntensity,
                        valueRange = 0f..0.85f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(manualBlueLightIntensity = v) } }
                    )
                }

                LabeledSlider(
                    label = str.nightKelvin,
                    valueText = "${settings.colorTemperatureKelvin}K",
                    value = settings.colorTemperatureKelvin.toFloat(),
                    valueRange = 1800f..5000f,
                    onValueChange = { v ->
                        val rounded = (v / 100f).roundToInt() * 100
                        viewModel.updateSettings { it.copy(colorTemperatureKelvin = rounded) }
                    }
                )

                LabeledSlider(
                    label = str.amberRednessLabel,
                    valueText = "${(settings.amberRednessBias * 100).roundToInt()}%",
                    value = settings.amberRednessBias,
                    valueRange = 0f..1f,
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(amberRednessBias = v) }
                    }
                )
            }

            // 2. Paper-Like Mode
            FeatureToggleCard(
                icon = Icons.Default.FilterFrames,
                title = str.paperTitle,
                subtitle = str.paperSubtitle,
                checked = settings.paperModeEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(paperModeEnabled = v) } }
            ) {
                InlineSwitchRow(
                    label = str.paperDynamicBoost,
                    checked = settings.paperDynamicBoost,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(paperDynamicBoost = v) } }
                )
                LabeledSlider(
                    label = str.paperGrainLabel,
                    valueText = "${(settings.paperGrainIntensity * 100).roundToInt()}%",
                    value = settings.paperGrainIntensity,
                    valueRange = 0f..1f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(paperGrainIntensity = v) } }
                )
                LabeledSlider(
                    label = str.paperMatteLabel,
                    valueText = "${(settings.paperMatteSoftness * 100).roundToInt()}%",
                    value = settings.paperMatteSoftness,
                    valueRange = 0f..0.60f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(paperMatteSoftness = v) } }
                )
            }

            // 3. Software DC Dimming / Anti-Flicker
            FeatureToggleCard(
                icon = Icons.Default.Brightness4,
                title = str.dcDimTitle,
                subtitle = str.dcDimSubtitle,
                checked = settings.dcDimmingEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(dcDimmingEnabled = v) } }
            ) {
                LabeledSlider(
                    label = str.extraDimLabel,
                    valueText = "${(settings.extraDimIntensity * 100).roundToInt()}%",
                    value = settings.extraDimIntensity,
                    valueRange = 0f..0.75f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(extraDimIntensity = v) } }
                )
                InlineSwitchRow(
                    label = str.lockHwFloor,
                    checked = settings.lockHardwareBrightnessFloor,
                    onCheckedChange = { v ->
                        hasWriteSettings = Settings.System.canWrite(context)
                        if (v && !hasWriteSettings) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        } else {
                            viewModel.updateSettings { it.copy(lockHardwareBrightnessFloor = v) }
                        }
                    }
                )
                if (settings.lockHardwareBrightnessFloor) {
                    LabeledSlider(
                        label = str.hwFloorLabel,
                        valueText = "${(settings.hardwareBrightnessFloor * 100).roundToInt()}%",
                        value = settings.hardwareBrightnessFloor,
                        valueRange = 0.25f..0.75f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(hardwareBrightnessFloor = v) } }
                    )
                }
            }

            // 4. Adaptive Ambient Light
            FeatureToggleCard(
                icon = Icons.Default.AutoAwesome,
                title = str.ambientTitle,
                subtitle = str.ambientSubtitle,
                checked = settings.ambientAdaptiveEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(ambientAdaptiveEnabled = v) } }
            ) {
                LabeledSlider(
                    label = str.darkRoomBoost,
                    valueText = "+${(settings.darkRoomBoost * 100).roundToInt()}%",
                    value = settings.darkRoomBoost,
                    valueRange = 0f..0.40f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(darkRoomBoost = v) } }
                )
                InlineSwitchRow(
                    label = str.brightSunEase,
                    checked = settings.brightSunEaseOff,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(brightSunEaseOff = v) } }
                )
            }

            // 5. Subtle Blink Cue
            FeatureToggleCard(
                icon = Icons.Default.RemoveRedEye,
                title = str.blinkTitle,
                subtitle = str.blinkSubtitle,
                checked = settings.blinkCueEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(blinkCueEnabled = v) } }
            ) {
                LabeledSlider(
                    label = str.blinkInterval,
                    valueText = str.secondsUnit(settings.blinkIntervalSeconds),
                    value = settings.blinkIntervalSeconds.toFloat(),
                    valueRange = 4f..15f,
                    steps = 10,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(blinkIntervalSeconds = v.roundToInt()) } }
                )
                LabeledSlider(
                    label = str.blinkOpacity,
                    valueText = "${(settings.blinkCueOpacity * 100).roundToInt()}%",
                    value = settings.blinkCueOpacity,
                    valueRange = 0.10f..0.75f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(blinkCueOpacity = v) } }
                )
            }

            // 6. 20-20-20 Micro-Break
            FeatureToggleCard(
                icon = Icons.Default.Timer,
                title = str.breakTitle,
                subtitle = str.breakSubtitle,
                checked = settings.microBreakEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(microBreakEnabled = v) } }
            ) {
                LabeledSlider(
                    label = str.workMinutesLabel,
                    valueText = str.minutesUnit(settings.microBreakWorkMinutes),
                    value = settings.microBreakWorkMinutes.toFloat(),
                    valueRange = 10f..45f,
                    steps = 6,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(microBreakWorkMinutes = v.roundToInt()) } }
                )
                LabeledSlider(
                    label = str.breakDurationLabel,
                    valueText = str.secondsUnit(settings.microBreakDurationSeconds),
                    value = settings.microBreakDurationSeconds.toFloat(),
                    valueRange = 15f..60f,
                    steps = 8,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(microBreakDurationSeconds = v.roundToInt()) } }
                )
                OutlinedButton(
                    onClick = { viewModel.resetMicroBreak() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(str.resetBreakBtn(liveStatus.screenOnMinutes))
                }
            }

            // 7. Per-App Auto-Pause
            FeatureToggleCard(
                icon = Icons.Default.PauseCircleOutline,
                title = str.perAppTitle,
                subtitle = str.perAppSubtitle,
                checked = settings.perAppAutoPauseEnabled,
                onCheckedChange = { v ->
                    hasUsagePermission = ForegroundAppMonitor.hasUsageStatsPermission(context)
                    if (v && !hasUsagePermission) {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    } else {
                        viewModel.updateSettings { it.copy(perAppAutoPauseEnabled = v) }
                    }
                }
            ) {
                if (!hasUsagePermission) {
                    FilledTonalButton(
                        onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(str.grantUsageBtn)
                    }
                }
                var pkgText by remember(settings.excludedPackages) {
                    mutableStateOf(settings.excludedPackages.joinToString(", "))
                }
                OutlinedTextField(
                    value = pkgText,
                    onValueChange = { pkgText = it },
                    label = { Text(str.excludedPackagesLabel) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        val parsed = pkgText.split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .toSet()
                        viewModel.updateSettings { it.copy(excludedPackages = parsed) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(str.savePackagesBtn)
                }
            }

            // 8. Smart Distance Guard
            FeatureToggleCard(
                icon = Icons.Default.CameraFront,
                title = str.distanceTitle,
                subtitle = str.distanceSubtitle,
                checked = settings.distanceGuardEnabled,
                onCheckedChange = { v ->
                    if (v && !hasCameraPermission) {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    } else {
                        viewModel.updateSettings { it.copy(distanceGuardEnabled = v) }
                    }
                }
            ) {
                LabeledSlider(
                    label = str.distanceIntervalLabel,
                    valueText = str.secondsUnit(settings.distanceCheckIntervalSeconds),
                    value = settings.distanceCheckIntervalSeconds.toFloat(),
                    valueRange = 15f..180f,
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(distanceCheckIntervalSeconds = v.roundToInt()) }
                    }
                )
                LabeledSlider(
                    label = str.distanceSensitivityLabel,
                    valueText = "${(settings.distanceFaceWidthThreshold * 100).roundToInt()}%",
                    value = settings.distanceFaceWidthThreshold,
                    valueRange = 0.28f..0.58f,
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(distanceFaceWidthThreshold = v) }
                    }
                )
            }

            // Quick Settings & Xiaomi Tip Footer
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        str.xiaomiTipTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        str.xiaomiTipBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MasterControlCard(
    str: AppStrings,
    settings: EyeCareSettings,
    liveStatus: LiveEngineStatus,
    hasOverlayPermission: Boolean,
    accessibilityConnected: Boolean,
    onRefreshPermissions: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onToggleBoot: (Boolean) -> Unit,
    onToggleAutoHidePrompts: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (liveStatus.serviceRunning) str.statusActive else str.statusOff,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (liveStatus.pausedForApp != null) {
                            "${str.pausedForPrefix}${liveStatus.pausedForApp}"
                        } else {
                            str.liveTempAndIntensity(
                                liveStatus.effectiveKelvin,
                                (liveStatus.effectiveBlueLightAlpha * 100).roundToInt()
                            )
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = liveStatus.serviceRunning || settings.masterEnabled,
                    onCheckedChange = onToggleMaster
                )
            }

            if (!hasOverlayPermission && !accessibilityConnected) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRequestOverlay, modifier = Modifier.weight(1f)) {
                        Text(str.grantOverlayBtn)
                    }
                    OutlinedButton(onClick = onRefreshPermissions) {
                        Text(str.refreshBtn)
                    }
                }
            }

            if (!accessibilityConnected) {
                FilledTonalButton(
                    onClick = onRequestAccessibility,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(str.enableAccessibilityBtn)
                }
                Text(
                    str.xiaomiRestrictedHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else {
                Text(
                    str.accessibilityActiveBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (liveStatus.serviceRunning) {
                val luxText = liveStatus.ambientLux?.let { "${it.roundToInt()} Lux" } ?: "—"
                val paperPct = (liveStatus.effectivePaperGrain * 100).roundToInt()
                Text(
                    str.liveStatsLine(paperPct, luxText, liveStatus.screenOnMinutes),
                    style = MaterialTheme.typography.labelMedium
                )
            }

            InlineSwitchRow(
                label = str.autoHidePromptsLabel,
                checked = settings.autoHideOnSensitivePrompts,
                onCheckedChange = onToggleAutoHidePrompts
            )

            InlineSwitchRow(
                label = str.autoStartBoot,
                checked = settings.autoStartOnBoot,
                onCheckedChange = onToggleBoot
            )
        }
    }
}

@Composable
private fun FeatureToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(checked = checked, onCheckedChange = onCheckedChange)
            }

            AnimatedVisibility(visible = checked) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun InlineSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
    }
}
