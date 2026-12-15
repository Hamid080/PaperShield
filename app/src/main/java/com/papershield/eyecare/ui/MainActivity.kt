package com.papershield.eyecare.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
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

    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasUsagePermission by remember { mutableStateOf(ForegroundAppMonitor.hasUsageStatsPermission(context)) }
    var hasWriteSettings by remember { mutableStateOf(Settings.System.canWrite(context)) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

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
                            "فیلتر هوشمند و حالت کاغذی محافظ چشم",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
            // Master Control & Live Status Card
            MasterControlCard(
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
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        viewModel.setMasterEnabled(enabled)
                    }
                },
                onToggleBoot = { checked ->
                    viewModel.updateSettings { it.copy(autoStartOnBoot = checked) }
                }
            )

            // 1. Dynamic Blue Light Filter
            FeatureToggleCard(
                icon = Icons.Default.WbSunny,
                title = "فیلتر نور آبی داینامیک (Circadian Blue Light)",
                subtitle = "شروع از حداقل روزانه و افزایش نرم با نزدیک شدن به شب",
                checked = settings.blueLightEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(blueLightEnabled = v) } }
            ) {
                InlineSwitchRow(
                    label = "حالت داینامیک شبانه‌روزی (Dynamic Curve)",
                    checked = settings.dynamicScheduleEnabled,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(dynamicScheduleEnabled = v) } }
                )

                if (settings.dynamicScheduleEnabled) {
                    LabeledSlider(
                        label = "حداقل شدت روزانه (Baseline)",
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
                        label = "حداکثر شدت شبانه (Night Peak)",
                        valueText = "${(settings.maxBlueLightIntensity * 100).roundToInt()}%",
                        value = settings.maxBlueLightIntensity,
                        valueRange = 0.15f..0.85f,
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
                        label = "ساعت شروع افزایش فیلتر",
                        valueText = "${settings.rampStartHour}:00",
                        value = settings.rampStartHour.toFloat(),
                        valueRange = 14f..21f,
                        steps = 6,
                        onValueChange = { v ->
                            viewModel.updateSettings { it.copy(rampStartHour = v.roundToInt()) }
                        }
                    )
                    LabeledSlider(
                        label = "ساعت اوج شبانه",
                        valueText = "${settings.rampPeakHour}:00",
                        value = settings.rampPeakHour.toFloat(),
                        valueRange = 20f..23f,
                        steps = 2,
                        onValueChange = { v ->
                            viewModel.updateSettings { it.copy(rampPeakHour = v.roundToInt()) }
                        }
                    )
                } else {
                    LabeledSlider(
                        label = "شدت دستی (Manual Override)",
                        valueText = "${(settings.manualBlueLightIntensity * 100).roundToInt()}%",
                        value = settings.manualBlueLightIntensity,
                        valueRange = 0f..0.85f,
                        onValueChange = { v -> viewModel.updateSettings { it.copy(manualBlueLightIntensity = v) } }
                    )
                }

                LabeledSlider(
                    label = "دمای رنگ شب (Kelvin)",
                    valueText = "${settings.colorTemperatureKelvin}K",
                    value = settings.colorTemperatureKelvin.toFloat(),
                    valueRange = 1800f..5000f,
                    onValueChange = { v ->
                        val rounded = (v / 100f).roundToInt() * 100
                        viewModel.updateSettings { it.copy(colorTemperatureKelvin = rounded) }
                    }
                )

                LabeledSlider(
                    label = "تناژ قرمزی / کهربایی (شبیه شیائومی)",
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
                title = "حالت کاغذی (Paper-like Context)",
                subtitle = "بافت ریز کاغذ + نرم کردن کنتراست سفید خالص",
                checked = settings.paperModeEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(paperModeEnabled = v) } }
            ) {
                InlineSwitchRow(
                    label = "تقویت خودکار بافت کاغذی در شب",
                    checked = settings.paperDynamicBoost,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(paperDynamicBoost = v) } }
                )
                LabeledSlider(
                    label = "بافت ریز کاغذ (Paper Grain)",
                    valueText = "${(settings.paperGrainIntensity * 100).roundToInt()}%",
                    value = settings.paperGrainIntensity,
                    valueRange = 0f..1f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(paperGrainIntensity = v) } }
                )
                LabeledSlider(
                    label = "نرمی کنتراست و رنگ کرم (Matte Sepia)",
                    valueText = "${(settings.paperMatteSoftness * 100).roundToInt()}%",
                    value = settings.paperMatteSoftness,
                    valueRange = 0f..0.60f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(paperMatteSoftness = v) } }
                )
            }

            // 3. Software DC Dimming / Anti-Flicker
            FeatureToggleCard(
                icon = Icons.Default.Brightness4,
                title = "تاریک‌سازی نرم‌افزاری / Anti-Flicker",
                subtitle = "کاهش نور فراتر از حداقل گوشی و کاهش سوسو (مناسب شب و AMOLED)",
                checked = settings.dcDimmingEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(dcDimmingEnabled = v) } }
            ) {
                LabeledSlider(
                    label = "شدت تاریک‌سازی نرم‌افزاری (Extra Dim)",
                    valueText = "${(settings.extraDimIntensity * 100).roundToInt()}%",
                    value = settings.extraDimIntensity,
                    valueRange = 0f..0.75f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(extraDimIntensity = v) } }
                )
                InlineSwitchRow(
                    label = "قفل کف روشنایی سخت‌افزاری (DC Floor)",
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
                        label = "کف روشنایی سیستم",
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
                title = "تطبیق با سنسور نور محیط (Ambient Sensor)",
                subtitle = "تقویت ملایم در اتاق تاریک و کاهش خودکار زیر نور آفتاب",
                checked = settings.ambientAdaptiveEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(ambientAdaptiveEnabled = v) } }
            ) {
                LabeledSlider(
                    label = "تقویت در محیط تاریک (< 35 Lux)",
                    valueText = "+${(settings.darkRoomBoost * 100).roundToInt()}%",
                    value = settings.darkRoomBoost,
                    valueRange = 0f..0.40f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(darkRoomBoost = v) } }
                )
                InlineSwitchRow(
                    label = "کاهش خودکار زیر نور مستقیم آفتاب",
                    checked = settings.brightSunEaseOff,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(brightSunEaseOff = v) } }
                )
            }

            // 5. Subtle Blink Cue
            FeatureToggleCard(
                icon = Icons.Default.RemoveRedEye,
                title = "یادآور نامحسوس پلک زدن (Blink Cue)",
                subtitle = "پالس بسیار ملایم در لبه بالای صفحه برای جلوگیری از خشکی چشم",
                checked = settings.blinkCueEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(blinkCueEnabled = v) } }
            ) {
                LabeledSlider(
                    label = "فاصله بین هر پالس",
                    valueText = "${settings.blinkIntervalSeconds} ثانیه",
                    value = settings.blinkIntervalSeconds.toFloat(),
                    valueRange = 4f..15f,
                    steps = 10,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(blinkIntervalSeconds = v.roundToInt()) } }
                )
                LabeledSlider(
                    label = "شفافیت پالس",
                    valueText = "${(settings.blinkCueOpacity * 100).roundToInt()}%",
                    value = settings.blinkCueOpacity,
                    valueRange = 0.10f..0.75f,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(blinkCueOpacity = v) } }
                )
            }

            // 6. 20-20-20 Micro-Break
            FeatureToggleCard(
                icon = Icons.Default.Timer,
                title = "یادآور قانون ۲۰-۲۰-۲۰ (Micro-Break)",
                subtitle = "هاله سبز ملایم دور صفحه برای نگاه به فاصله ۶ متری",
                checked = settings.microBreakEnabled,
                onCheckedChange = { v -> viewModel.updateSettings { it.copy(microBreakEnabled = v) } }
            ) {
                LabeledSlider(
                    label = "زمان کار مداوم قبل از استراحت",
                    valueText = "${settings.microBreakWorkMinutes} دقیقه",
                    value = settings.microBreakWorkMinutes.toFloat(),
                    valueRange = 10f..45f,
                    steps = 6,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(microBreakWorkMinutes = v.roundToInt()) } }
                )
                LabeledSlider(
                    label = "مدت استراحت نگاه به دور",
                    valueText = "${settings.microBreakDurationSeconds} ثانیه",
                    value = settings.microBreakDurationSeconds.toFloat(),
                    valueRange = 15f..60f,
                    steps = 8,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(microBreakDurationSeconds = v.roundToInt()) } }
                )
                OutlinedButton(
                    onClick = { viewModel.resetMicroBreak() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("ریست تایمر استراحت (فعلی: ${liveStatus.screenOnMinutes} دقیقه)")
                }
            }

            // 7. Per-App Auto-Pause
            FeatureToggleCard(
                icon = Icons.Default.PauseCircleOutline,
                title = "توقف خودکار در اپ‌های خاص (Per-App Pause)",
                subtitle = "محو نرم فیلتر هنگام باز کردن گالری، دوربین یا یوتیوب",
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
                        Text("دادن دسترسی Usage Access")
                    }
                }
                var pkgText by remember(settings.excludedPackages) {
                    mutableStateOf(settings.excludedPackages.joinToString(", "))
                }
                OutlinedTextField(
                    value = pkgText,
                    onValueChange = { pkgText = it },
                    label = { Text("نام پکیج اپ‌های مستثنی (با کاما جدا کنید)") },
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
                    Text("ذخیره لیست اپ‌ها")
                }
            }

            // 8. Smart Distance Guard
            FeatureToggleCard(
                icon = Icons.Default.CameraFront,
                title = "نگهبان فاصله گوشی (Distance Guard)",
                subtitle = "بررسی دوره‌ای فاصله صورت با دوربین سلفی بدون ذخیره عکس",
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
                    label = "فاصله زمانی هر بررسی (برای مصرف کم باتری)",
                    valueText = "${settings.distanceCheckIntervalSeconds} ثانیه",
                    value = settings.distanceCheckIntervalSeconds.toFloat(),
                    valueRange = 15f..180f,
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(distanceCheckIntervalSeconds = v.roundToInt()) }
                    }
                )
                LabeledSlider(
                    label = "حساسیت نزدیکی صورت",
                    valueText = "${(settings.distanceFaceWidthThreshold * 100).roundToInt()}%",
                    value = settings.distanceFaceWidthThreshold,
                    valueRange = 0.28f..0.58f,
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(distanceFaceWidthThreshold = v) }
                    }
                )
            }

            // Xiaomi MIUI Tip Footer
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        "نکته مخصوص گوشی‌های شیائومی (MIUI / HyperOS)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "برای اینکه سیستم سرویس پس‌زمینه را نبندد، در App Info گزینه Autostart را روشن و Battery Saver را روی No restrictions بگذارید. همچنین می‌توانید کاشی PaperShield را به نوار کنترل سنتر اضافه کنید.",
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
    settings: EyeCareSettings,
    liveStatus: LiveEngineStatus,
    hasOverlayPermission: Boolean,
    accessibilityConnected: Boolean,
    onRefreshPermissions: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onToggleBoot: (Boolean) -> Unit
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
                        if (liveStatus.serviceRunning) "محافظ چشم فعال است" else "محافظ چشم خاموش است",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        if (liveStatus.pausedForApp != null) {
                            "توقف موقت برای: ${liveStatus.pausedForApp}"
                        } else {
                            "دمای رنگ فعلی: ${liveStatus.effectiveKelvin}K | شدت: ${(liveStatus.effectiveBlueLightAlpha * 100).roundToInt()}%"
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
                        Text("فعال‌سازی مجوز Overlay")
                    }
                    OutlinedButton(onClick = onRefreshPermissions) {
                        Text("بررسی مجدد")
                    }
                }
            }

            if (!accessibilityConnected) {
                FilledTonalButton(
                    onClick = onRequestAccessibility,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("فعال‌سازی روی نوتیفیکیشن و همه اپ‌ها (Accessibility)")
                }
                Text(
                    "در اندروید ۱۳+ شیائومی اگر گزینه Accessibility قفل بود، در App Info گزینه Allow restricted settings را بزنید.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else {
                Text(
                    "حالت لایه: Accessibility (فعال روی نوتیفیکیشن، کنترل سنتر و همه اپ‌ها)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (liveStatus.serviceRunning) {
                val luxText = liveStatus.ambientLux?.let { "${it.roundToInt()} Lux" } ?: "—"
                val paperPct = (liveStatus.effectivePaperGrain * 100).roundToInt()
                Text(
                    "بافت کاغذی: $paperPct%  •  نور محیط: $luxText  •  زمان صفحه: ${liveStatus.screenOnMinutes} دقیقه",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            InlineSwitchRow(
                label = "شروع خودکار پس از روشن شدن گوشی (Auto-start)",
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
