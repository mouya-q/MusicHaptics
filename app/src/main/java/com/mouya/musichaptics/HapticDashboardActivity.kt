package com.mouya.musichaptics

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import android.app.Application
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.BackEventCompat
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.*
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntSize
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import com.mouya.musichaptics.ui.ConsoleLogState
import com.mouya.musichaptics.haptic.DeviceTuningRegistry
import com.mouya.musichaptics.hook.ConfigRefreshReceiver
import com.mouya.musichaptics.ui.rememberConsoleLogState
import com.mouya.musichaptics.ui.IOSConsole
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.isSystemInDarkTheme
import java.util.Locale
import kotlin.math.max


private object IOSColors {
    val blue = Color(0xFF007AFF)
    val purple = Color(0xFF5856D6)
    val green = Color(0xFF34C759)
    val red = Color(0xFFFF3B30)
    val orange = Color(0xFFFF9500)
    val pink = Color(0xFFFF2D92)
    val teal = Color(0xFF30B0C7)
    val indigo = Color(0xFF5E5CE6)
    val gray = Color(0xFF8E8E93)
    val lightBg = Color(0xFFF2F2F7)
    val lightCard = Color(0xFFFFFFFF)
    val lightCardAlt = Color(0xFFF2F2F7)
    val darkBg = Color(0xFF000000)
    val darkCard = Color(0xFF1C1C1E)
    val darkCardAlt = Color(0xFF2C2C2E)
    val glassLight = Color(0xFFFFFFFF).copy(alpha = 0.72f)
    val glassDark = Color(0xFF1C1C1E).copy(alpha = 0.72f)
    val lightTextPrimary = Color(0xFF000000)
    val lightTextSecondary = Color(0xFF3C3C43).copy(alpha = 0.6f)
    val lightTextTertiary = Color(0xFF3C3C43).copy(alpha = 0.3f)
    val darkTextPrimary = Color(0xFFFFFFFF)
    val darkTextSecondary = Color(0xFFEBEBF5).copy(alpha = 0.6f)
    val darkTextTertiary = Color(0xFFEBEBF5).copy(alpha = 0.3f)
}

@Composable private fun isDark() = isSystemInDarkTheme()
@Composable private fun bgPrimary() = if (isDark()) IOSColors.darkBg else IOSColors.lightBg
@Composable private fun cardColor() = if (isDark()) IOSColors.darkCard else IOSColors.lightCard
@Composable private fun glassColor() = if (isDark()) IOSColors.glassDark else IOSColors.glassLight
@Composable private fun textPrimary() = if (isDark()) IOSColors.darkTextPrimary else IOSColors.lightTextPrimary
@Composable private fun textSecondary() = if (isDark()) IOSColors.darkTextSecondary else IOSColors.lightTextSecondary
@Composable private fun textTertiary() = if (isDark()) IOSColors.darkTextTertiary else IOSColors.lightTextTertiary
@Composable private fun separatorColor() = if (isDark()) Color.White.copy(alpha = 0.10f) else Color(0xFFC6C6C8)

private val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun Modifier.liquidGlass(corner: Dp = 22.dp): Modifier {
    val backdrop = LocalLiquidGlassBackdrop.current
    val shape = RoundedCornerShape(corner)
    
    
    val glass = glassColor()
    val glassShadowAlpha = if (isDark()) 0.28f else 0.12f
    return if (backdrop != null) {
        this.then(Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(18.dp.toPx())
                lens(8f, 18f, depthEffect = true, chromaticAberration = false)
            },
            highlight = { Highlight.Default },
            // A soft, tight shadow. The previous 22 dp / 0.42 alpha drop shadow read as a dark
            // halo around every card, and doubled up wherever glass sat on glass.
            shadow = { Shadow(radius = 16.dp, alpha = glassShadowAlpha) },
            onDrawSurface = {
                drawRoundRect(glass, cornerRadius = CornerRadius(corner.toPx()))
            }
        ))
    } else {
        this.then(Modifier.clip(shape).background(glassColor()).border(0.5.dp, if (isDark()) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f), shape))
    }
}

/**
 * Surface for modal sheets and dialogs. It is opaque on purpose: the glass effect samples whatever is
 * behind it, and over a dimmed page that showed through as ghost text and a heavy halo. One soft
 * shadow and a hairline edge give the lift without either.
 */
@Composable
private fun Modifier.sheetSurface(corner: Dp = 28.dp): Modifier {
    val shape = RoundedCornerShape(corner)
    val dark = isDark()
    return this
        .shadow(
            elevation = 20.dp, shape = shape, clip = false,
            ambientColor = Color.Black.copy(alpha = if (dark) 0.40f else 0.08f),
            spotColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.14f),
        )
        .clip(shape)
        .background(if (dark) IOSColors.darkCard else IOSColors.lightCard)
        .border(0.5.dp, if (dark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f), shape)
}

@Composable
fun IOSToggle(
    checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier,
    onStyle: ((newChecked: Boolean) -> HapticFeedbackEngine.HapticStyle)? = null
) {
    val context = LocalContext.current
    val hapticEngine = remember { HapticFeedbackEngine.create(context) }
    val animatedBg by animateColorAsState(
        targetValue = if (checked) IOSColors.green else if (isDark()) Color(0xFF39393B) else Color(0xFFE9E9EA),
        animationSpec = PhysicsSpring.colorBounce(), label = "ToggleBg"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = PhysicsSpring.bouncyDp(),
        label = "ThumbOffset"
    )
    Box(
        modifier = modifier.width(52.dp).height(32.dp)
            .clip(RoundedCornerShape(16.dp)).background(animatedBg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                val style = onStyle?.invoke(!checked) ?: HapticFeedbackEngine.HapticStyle.KICK
                hapticEngine.perform(style)
                onToggle()
            }
    ) {
        Box(
            modifier = Modifier.offset(x = thumbOffset, y = 2.dp).size(28.dp)
                .clip(CircleShape).background(Color.White)
        )
    }
}

@Composable
fun <T> IOSSegmentedControl(
    items: List<T>, selected: T, onSelect: (T) -> Unit,
    label: (T) -> String, modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hapticEngine = remember { HapticFeedbackEngine.create(context) }
    
    var pressedItem by remember { mutableStateOf<T?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().height(36.dp)
            .liquidGlass(10.dp)
            .padding(2.dp)
    ) {
        val itemWidth = maxWidth / items.size
        val itemWidthPx = with(LocalDensity.current) { itemWidth.toPx() }
        
        val isInteracting = pressedItem != null || dragOffset != 0f
        
        val baseOffset = itemWidthPx * items.indexOf(selected)
        val lensOffsetPx by animateFloatAsState(
            targetValue = baseOffset + dragOffset,
            animationSpec = PhysicsSpring.elasticSelect(),  
            label = "LensOffset"
        )

        Box(
            modifier = Modifier
                .offset { androidx.compose.ui.unit.IntOffset(lensOffsetPx.toInt(), 0) }
                .width(itemWidth)
                .fillMaxHeight()
                
                .shadow(if (isInteracting) 6.dp else 0.dp, RoundedCornerShape(8.dp), ambientColor = IOSColors.blue.copy(alpha=0.4f), spotColor = IOSColors.blue.copy(alpha=0.3f))
                .clip(RoundedCornerShape(8.dp))
                .background(if (isDark()) Color(0xFF48484A) else Color.White)
        )
        
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight()
                        .pointerInput(item) {
                            detectDragGestures(
                                onDragStart = { pressedItem = item },
                                onDragEnd = {
                                    val totalOffset = baseOffset + dragOffset
                                    val targetIndex = (totalOffset / itemWidthPx).roundToInt().coerceIn(0, items.size - 1)
                                    val targetItem = items[targetIndex]
                                    if (targetItem != selected) {
                                        hapticEngine.perform(HapticFeedbackEngine.HapticStyle.SELECTION)  
                                        onSelect(targetItem)
                                    }
                                    pressedItem = null
                                    dragOffset = 0f
                                },
                                onDragCancel = {
                                    pressedItem = null
                                    dragOffset = 0f
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                dragOffset += dragAmount.x
                            }
                        }
                        .pointerInput(item, "tap") {
                            detectTapGestures(
                                onPress = {
                                    pressedItem = item
                                    tryAwaitRelease()
                                    pressedItem = null
                                },
                                onTap = {
                                    if (item != selected) {
                                        hapticEngine.perform(HapticFeedbackEngine.HapticStyle.SELECTION)
                                        onSelect(item)
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label(item), fontSize = 13.sp,
                        fontWeight = if (item == selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (item == selected) textPrimary() else textSecondary(),
                       
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassSliderTrack(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier
) {
    val progress = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (isDark()) Color(0xFF39393B) else Color(0xFFE8E8ED))
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress)
                .fillMaxHeight()
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(IOSColors.blue.copy(alpha = 0.85f), IOSColors.blue)
                    )
                )
        )
    }
}

@Composable
fun IOSSettingSliderRow(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    unit: String, onValueChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val hapticEngine = remember { HapticFeedbackEngine.create(context) }
    val thumbScale = remember { Animatable(1f) }
    val coroutineScope = rememberCoroutineScope()
    val normalizeValue: (Float) -> Float = { requested ->
        val bounded = requested.coerceIn(range)
        if (unit == "ms") bounded.roundToInt().toFloat() else bounded
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 15.sp, color = textPrimary())
            Text(
                // Milliseconds are whole numbers; "-0.1 ms" meant nothing to anyone.
                if (unit == "ms") "${value.roundToInt()} $unit" else "${String.format(Locale.ROOT, "%.1f", value)} $unit",
                fontSize = 15.sp, color = IOSColors.blue, fontWeight = FontWeight.Medium
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .semantics {
                    contentDescription = label
                    stateDescription = if (unit == "ms") "${value.roundToInt()} $unit" else "${String.format(Locale.ROOT, "%.1f", value)} $unit"
                    // Compose's Role enum has no Slider constant (only Button,
                    // Checkbox, DropdownList, Image, RadioButton, Switch, Tab), so
                    // the adjustable-range semantics below are what actually mark
                    // this node as a slider to accessibility services.
                    progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(range), range)
                    setProgress { requested ->
                        onValueChange(normalizeValue(requested))
                        true
                    }
                }
                .pointerInput(range) {
                    val widthPx = size.width.coerceAtLeast(1).toFloat()
                    fun xToValue(x: Float): Float {
                        val progress = (x / widthPx).coerceIn(0f, 1f)
                        val raw = range.start + progress * (range.endInclusive - range.start)
                        return if (unit == "ms") raw.roundToInt().toFloat() else raw
                    }
                    detectDragGestures(
                        onDragStart = { offset ->
                            coroutineScope.launch { thumbScale.animateTo(1.25f, PhysicsSpring.uiFast()) }  
                            val v = xToValue(offset.x)
                            onValueChange(v)
                            hapticEngine.perform(HapticFeedbackEngine.HapticStyle.CONTINUOUS_HUM)  
                        },
                        onDragEnd = {
                            coroutineScope.launch { thumbScale.animateTo(1f, PhysicsSpring.uiStandard()) }  
                            hapticEngine.perform(HapticFeedbackEngine.HapticStyle.KICK)  
                        },
                        onDragCancel = {
                            coroutineScope.launch { thumbScale.animateTo(1f, PhysicsSpring.uiStandard()) }  
                        }
                    ) { change, _ ->
                        change.consume()
                        val v = xToValue(change.position.x)
                        onValueChange(v)
                    }
                }
                .pointerInput(range) {
                    detectTapGestures(
                        onTap = { offset ->
                            val widthPx = size.width.coerceAtLeast(1).toFloat()
                            val progress = (offset.x / widthPx).coerceIn(0f, 1f)
                            val v = range.start + progress * (range.endInclusive - range.start)
                            onValueChange(normalizeValue(v))
                            hapticEngine.perform(HapticFeedbackEngine.HapticStyle.LIGHT_TICK)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val trackWidth = maxWidth
            val progress = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
            val thumbSize = 24.dp
            val thumbOffset = trackWidth * progress - thumbSize / 2

            LiquidGlassSliderTrack(value, range, Modifier.fillMaxWidth())
            Box(
                Modifier
                    .offset(x = thumbOffset)
                    .size(thumbSize)
                    .graphicsLayer {
                        scaleX = thumbScale.value
                        scaleY = thumbScale.value
                    }
                    .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = IOSColors.blue.copy(alpha = 0.15f))
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(0.5.dp, IOSColors.blue.copy(alpha = 0.2f), CircleShape)
            )
        }
    }
}

@Composable
fun IOSButton(
    label: String, isActive: Boolean, modifier: Modifier = Modifier,
    hapticStyle: HapticFeedbackEngine.HapticStyle? = null,
    onClick: () -> Unit
) {
    val scale = remember { Animatable(1f) }
    val bouncyPress = rememberBouncyPress()
    val context = LocalContext.current
    val hapticEngine = remember { HapticFeedbackEngine.create(context) }
    val bg by animateColorAsState(
        targetValue = when {
            isActive -> IOSColors.blue.copy(alpha = 0.15f)
            isDark() -> Color(0xFF2C2C2E)
            else -> Color(0xFFEFEFF2)
        },
        animationSpec = PhysicsSpring.colorBounce(), label = "BtnBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) IOSColors.blue else Color.Transparent,
        animationSpec = PhysicsSpring.colorBounce(), label = "BtnBorder"
    )
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(RoundedCornerShape(14.dp)).background(bg)
            .border(if (isActive) 1.dp else 0.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                bouncyPress.pressAndRelease(scale)
                hapticEngine.perform(hapticStyle ?: HapticFeedbackEngine.HapticStyle.IMPACT)
                onClick()
            }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (isActive) IOSColors.blue else textPrimary(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}


class HapticDashboardActivity : ComponentActivity() {

    private val logReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val msg = intent.getStringExtra(LogBroadcaster.EXTRA_LOG_MSG)
            if (!msg.isNullOrBlank()) ConsoleLogState.addGlobalLog(msg)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        // Appearance flags are set from the active Compose theme below so the
        // transparent system bars remain legible in both light and dark mode.

        val logFilter = IntentFilter(LogBroadcaster.ACTION_LOG)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU)
            registerReceiver(logReceiver, logFilter, ContextCompat.RECEIVER_EXPORTED)
        else
            registerReceiver(logReceiver, logFilter)

        // Start foreground keepalive service. Best effort by design: a rejection
        // here must not take the Dashboard down with it (see HapticForegroundService).
        runCatching { HapticForegroundService.start(this) }
            .onFailure { Log.w("HapticDashboard", "Keepalive start failed", it) }

        setContent {
            val darkTheme = isSystemInDarkTheme()
            SideEffect {
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            MaterialTheme { ReducedMotionProvider { HapticDashboard() } }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(logReceiver) } catch (_: Exception) {}
        runCatching { HapticForegroundService.stop(this) }
            .onFailure { Log.w("HapticDashboard", "Keepalive stop failed", it) }
    }
}


@Composable
fun HapticDashboard() {
    val consoleLogState = rememberConsoleLogState()
    var consoleExpanded by remember { mutableStateOf(false) }

    
    var heldPrimitiveType by remember { mutableStateOf("") }
    var heldPrimitiveSemantic by remember { mutableStateOf("") }
    var heldPrimitiveIntensity by remember { mutableStateOf(0) }
    var heldPrimitiveDuration by remember { mutableStateOf(0) }
    var lastPrimitiveTime by remember { mutableStateOf(0L) }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("haptics_config", Context.MODE_PRIVATE) }

    var isMasterSwitchOn by remember { mutableStateOf(prefs.getBoolean("master_switch", true)) }
    var selectedPreset by remember {
        val idx = prefs.getInt("selected_preset", Preset.HIGH.ordinal)
        mutableStateOf(Preset.entries.getOrElse(idx) { Preset.HIGH })
    }
    var showAdvancedSettings by remember { mutableStateOf(false) }
    
    
    // Do not infer DEFAULT_AMPLITUDE mode from a marketing model/device codename.
    // The HAL capability is queried at runtime by VibrateProxy; this compatibility
    // mode remains an explicit user override instead of silently disabling the
    // amplitude envelope on devices that can control it.
    var isForceDefaultAmpActive by remember {
        mutableStateOf(prefs.getBoolean("force_default_amplitude", false))
    }
    var customAmplitude by remember {
        mutableStateOf(prefs.getFloat("haptic_amplitude", 2.3f).let { if (it.isFinite()) it.coerceIn(0.5f, 3.5f) else 2.3f })
    }
    var customBassBoost by remember {
        mutableStateOf(prefs.getFloat("haptic_bass_boost", 1.6f).let { if (it.isFinite()) it.coerceIn(1.0f, 2.5f) else 1.6f })
    }
    // Light/heavy contrast: above 1 widens the gap between soft and hard hits.
    var dynamicsContrast by remember {
        mutableStateOf(prefs.getFloat("dynamics_contrast", 1.0f).let { if (it.isFinite()) it.coerceIn(0.5f, 2.0f) else 1.0f })
    }
    // Haptic lead (+) / lag (-) against the computed audible time, in ms.
    var syncOffsetMs by remember {
        mutableStateOf(prefs.getFloat("sync_offset_ms", 0f).let { if (it.isFinite()) it.coerceIn(-100f, 200f) else 0f })
    }
    
    var stylePreset by remember {
        mutableStateOf(StylePreset.fromKey(prefs.getString("style_preset", "balanced")))
    }
    

    var synthLraF0 by remember { mutableStateOf(prefs.getFloat("synth_lra_f0", HapticSynthesizer.LRA_F0)) }
    var synthLraQ by remember { mutableStateOf(prefs.getFloat("synth_lra_q", HapticSynthesizer.LRA_Q)) }
    var synthAttackImpact by remember { mutableStateOf(prefs.getFloat("synth_attack_impact", HapticSynthesizer.ATTACK_TAU_IMPACT)) }
    var synthDecayImpact by remember { mutableStateOf(prefs.getFloat("synth_decay_impact", HapticSynthesizer.DECAY_TAU_IMPACT)) }
    var synthAttackContinuous by remember { mutableStateOf(prefs.getFloat("synth_attack_continuous", HapticSynthesizer.ATTACK_TAU_CONTINUOUS)) }
    var synthDecayContinuous by remember { mutableStateOf(prefs.getFloat("synth_decay_continuous", HapticSynthesizer.DECAY_TAU_CONTINUOUS)) }
    var synthReleaseTau by remember { mutableStateOf(prefs.getFloat("synth_release", HapticSynthesizer.RELEASE_TAU)) }
    var synthSustainLevel by remember { mutableStateOf(prefs.getFloat("synth_sustain", HapticSynthesizer.SUSTAIN_LEVEL)) }
    var synthThermalWarn by remember { mutableStateOf(prefs.getFloat("synth_thermal_warn", HapticSynthesizer.THERMAL_WARN)) }
    var synthThermalCrit by remember { mutableStateOf(prefs.getFloat("synth_thermal_crit", HapticSynthesizer.THERMAL_CRIT)) }
    var synthThermalRth by remember { mutableStateOf(prefs.getFloat("synth_thermal_rth", HapticSynthesizer.THERMAL_RTH)) }
    var synthThermalCth by remember { mutableStateOf(prefs.getFloat("synth_thermal_cth", HapticSynthesizer.THERMAL_CTH)) }
    var synthImpactGain by remember { mutableStateOf(prefs.getFloat("synth_impact_gain", 1.0f)) }
    var synthContinuousGain by remember { mutableStateOf(prefs.getFloat("synth_continuous_gain", 1.0f)) }
    var synthTextureGain by remember { mutableStateOf(prefs.getFloat("synth_texture_gain", 1.0f)) }
    var synthMasterGain by remember { mutableStateOf(prefs.getFloat("synth_master_gain", 1.0f)) }
    var hardwareRootVerified by remember { mutableStateOf(prefs.getBoolean(RootHardwareProbe.PREF_ROOT_OK, false)) }
    var hardwareProfileId by remember { mutableStateOf(prefs.getString(RootHardwareProbe.PREF_PROFILE, "DEFAULT") ?: "DEFAULT") }
    var hardwareFingerprint by remember { mutableStateOf(prefs.getString(RootHardwareProbe.PREF_FINGERPRINT, "") ?: "") }
    var hardwareRefreshing by remember { mutableStateOf(false) }
    
    
    var hardwareCardExpanded by rememberSaveable { mutableStateOf(false) }
    var showRestartDialog by remember { mutableStateOf(false) }
    
    val scope = rememberCoroutineScope()
    var dashboardTab by rememberSaveable { mutableStateOf(DashboardTab.CONSOLE) }
    val liquidGlassBackdrop = rememberLayerBackdrop()
 
LaunchedEffect(isMasterSwitchOn, selectedPreset, customAmplitude, customBassBoost, syncOffsetMs, dynamicsContrast,
                  stylePreset,
                  isForceDefaultAmpActive,
                 synthLraF0, synthLraQ, synthAttackImpact, synthDecayImpact, synthAttackContinuous, synthDecayContinuous,
                 synthReleaseTau, synthSustainLevel, synthThermalWarn, synthThermalCrit, synthThermalRth, synthThermalCth,
                 synthImpactGain, synthContinuousGain, synthTextureGain, synthMasterGain) {
         // Slider drags can emit dozens of state changes per second. Compose
         // cancels this effect on each change, so only the settled value is
         // persisted and broadcast to hooked applications.
         delay(180)
         prefs.edit().apply {
             remove("synth_rate_hz")
             putBoolean("master_switch", isMasterSwitchOn)
             putBoolean("force_default_amplitude", isForceDefaultAmpActive)
             putInt("selected_preset", selectedPreset.ordinal)
             putFloat("haptic_amplitude", customAmplitude)
             putFloat("haptic_bass_boost", customBassBoost)
             putFloat("sync_offset_ms", syncOffsetMs)
             putFloat("dynamics_contrast", dynamicsContrast)
             putString("style_preset", stylePreset.key)
             putFloat("synth_lra_f0", synthLraF0)
             putFloat("synth_lra_q", synthLraQ)
             putFloat("synth_attack_impact", synthAttackImpact)
             putFloat("synth_decay_impact", synthDecayImpact)
             putFloat("synth_attack_continuous", synthAttackContinuous)
             putFloat("synth_decay_continuous", synthDecayContinuous)
             putFloat("synth_release", synthReleaseTau)
             putFloat("synth_sustain", synthSustainLevel)
             putFloat("synth_thermal_warn", synthThermalWarn)
             putFloat("synth_thermal_crit", synthThermalCrit)
             putFloat("synth_thermal_rth", synthThermalRth)
             putFloat("synth_thermal_cth", synthThermalCth)
             putFloat("synth_impact_gain", synthImpactGain)
             putFloat("synth_continuous_gain", synthContinuousGain)
             putFloat("synth_texture_gain", synthTextureGain)
             putFloat("synth_master_gain", synthMasterGain)
         }.apply()

         // P1: Deliver to whitelisted packages only; no global broadcast.
         runCatching {
             val wm = WhitelistManager()
             val snap = wm.snapshot()
             val targets = if (snap.mode == WhitelistManager.MODE_ALL) {
                 LsposedScopeState.packages.value
                     ?.filter { it != context.packageName && !LsposedScopeState.isFramework(it) }.orEmpty()
             } else {
                 snap.packages.toList()
             }
             ConfigRefreshReceiver.sendRefresh(context, targets)
         }.onFailure { Log.w("HapticDashboard", "refresh broadcast failed", it) }
     }

    CompositionLocalProvider(LocalLiquidGlassBackdrop provides liquidGlassBackdrop) {
    Box(modifier = Modifier
        .fillMaxSize()
        .background(bgPrimary())
        .statusBarsPadding()
        .navigationBarsPadding()
    ) {
        
        
        
        
        
        
        
        
        
        Box(
            modifier = Modifier
                .matchParentSize()
                .layerBackdrop(liquidGlassBackdrop)
        ) {
            
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                (bgPrimary()).copy(alpha = 1f),
                                (bgPrimary()).copy(alpha = 0.92f),
                            )
                        )
                    )
            )
        }
        AnimatedContent(
            targetState = dashboardTab,
            transitionSpec = {
                if (targetState.ordinal > initialState.ordinal) {
                    (slideInHorizontally { it / 6 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally { -it / 6 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally { -it / 6 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally { it / 6 } + fadeOut(tween(160)))
                }
            }, label = "DashboardTab"
        ) { tab ->
            if (tab == DashboardTab.CONSOLE) {
        val scrollState = rememberScrollState()
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()
                .verticalScroll(scrollState).padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            IOSHeaderCard(onRestartScopedApps = { showRestartDialog = true }, onShowAbout = { dashboardTab = DashboardTab.ABOUT })
            IOSHardwareProfileCard(
                rootVerified = hardwareRootVerified,
                profileId = hardwareProfileId,
                fingerprint = hardwareFingerprint,
                forceDefaultAmplitude = isForceDefaultAmpActive,
                refreshing = hardwareRefreshing,
                expanded = hardwareCardExpanded,
                onToggleExpanded = { hardwareCardExpanded = !hardwareCardExpanded },
                onRefresh = {
                    hardwareRefreshing = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) { RootHardwareProbe.probeAndPersist(context) }
                        hardwareRootVerified = result.rootGranted
                        hardwareProfileId = result.profileId
                        hardwareFingerprint = result.fingerprint
                        hardwareRefreshing = false
                    }
                }
            )
            
            
            IOSControlPanel(
                selectedPreset, { selectedPreset = it },
                showAdvancedSettings, { showAdvancedSettings = !showAdvancedSettings },
                customAmplitude, { customAmplitude = it },
                customBassBoost, { customBassBoost = it },
                synthLraF0, { synthLraF0 = it },
                synthLraQ, { synthLraQ = it },
                synthAttackImpact, { synthAttackImpact = it },
                synthDecayImpact, { synthDecayImpact = it },
                synthAttackContinuous, { synthAttackContinuous = it },
                synthDecayContinuous, { synthDecayContinuous = it },
                synthReleaseTau, { synthReleaseTau = it },
                synthSustainLevel, { synthSustainLevel = it },
                synthThermalWarn, { synthThermalWarn = it },
                synthThermalCrit, { synthThermalCrit = it },
                synthThermalRth, { synthThermalRth = it },
                synthThermalCth, { synthThermalCth = it },
                synthImpactGain, { synthImpactGain = it },
                synthContinuousGain, { synthContinuousGain = it },
                synthTextureGain, { synthTextureGain = it },
                synthMasterGain, { synthMasterGain = it },
                stylePreset, { stylePreset = it },

                isForceDefaultAmpActive, { isForceDefaultAmpActive = !isForceDefaultAmpActive },
                syncOffsetMs = syncOffsetMs, onSyncOffsetChange = { syncOffsetMs = it },
                dynamicsContrast = dynamicsContrast, onDynamicsContrastChange = { dynamicsContrast = it },
            )
            IOSConsole(
                modifier = Modifier.fillMaxWidth(), isExpanded = consoleExpanded,
                onToggle = { consoleExpanded = !consoleExpanded },
                onClear = { consoleLogState.clear() },
                onExport = {
                    consoleLogState.exportToDownloads()
                        .onSuccess { Toast.makeText(context, "日志已导出到 $it", Toast.LENGTH_LONG).show() }
                        .onFailure { Toast.makeText(context, "日志导出失败：${it.message ?: "未知错误"}", Toast.LENGTH_LONG).show() }
                },
                logs = consoleLogState.logs
            )
        }
        }

        
        
        
        ScopedAppsRestartDialog(
            show = showRestartDialog,
            onDismiss = { showRestartDialog = false },
            onConfirm = { selected ->
                val rootGranted = forceStopSelectedAppsWithRoot(selected)
                val message = if (rootGranted) {
                    "已通过 Root 重启 ${selected.size} 个 App"
                } else {
                    "未获取 Root 权限，请手动结束并重新打开已勾选 App，或授予 Root 权限后重试"
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                showRestartDialog = false
            }
            )
            } else if (tab == DashboardTab.APPS) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) { ScopedAppsScreen() }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                        AboutScreen(onBack = { dashboardTab = DashboardTab.CONSOLE })
                    }
                }
            }
        }
        LiquidGlassTabBar(
            selected = dashboardTab,
            onSelected = { dashboardTab = it },
            backdrop = liquidGlassBackdrop,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp)
        )
    }
    }
}

private enum class DashboardTab { CONSOLE, APPS, ABOUT }
private data class LaunchableApp(val packageName: String, val label: String, val icon: Drawable?)

@Composable
private fun LiquidGlassTabBar(
    selected: DashboardTab,
    onSelected: (DashboardTab) -> Unit,
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
) {
    
    
    
    val context = LocalContext.current
    val haptic = remember { HapticFeedbackEngine.create(context) }

    var pressedTab by remember { mutableStateOf<DashboardTab?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    val tabs = listOf(
        DashboardTab.CONSOLE to ("控制台" to Icons.Default.Tune),
        DashboardTab.APPS to ("应用" to Icons.Default.Apps),
        DashboardTab.ABOUT to ("关于" to Icons.Default.MusicNote),
    )
    val barShape = RoundedCornerShape(30.dp)
    val pillShape = RoundedCornerShape(22.dp)
    val barGlass = glassColor()

    Box(
        modifier
            .width(240.dp)
            .height(58.dp)
            .shadow(16.dp, barShape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.16f))
            .drawBackdrop(
                backdrop = backdrop,
                shape = { barShape },
                effects = {
                    vibrancy()
                    blur(20.dp.toPx())
                    lens(10f, 20f, depthEffect = true, chromaticAberration = false)
                },
                highlight = { Highlight.Default },
                shadow = { Shadow(radius = 20.dp, alpha = 0.42f) },
                onDrawSurface = { drawRoundRect(barGlass, cornerRadius = CornerRadius(30.dp.toPx())) }
            )
            .padding(4.dp)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val itemWidth = maxWidth / tabs.size
            val itemWidthPx = with(LocalDensity.current) { itemWidth.toPx() }
            val baseOffset = itemWidthPx * tabs.indexOfFirst { it.first == selected }
            val lensOffsetPx by animateFloatAsState(
                targetValue = baseOffset + dragOffset,
                animationSpec = PhysicsSpring.elasticSelect(),
                label = "DockLensOffset",
            )

            
            Box(
                Modifier
                    .offset { androidx.compose.ui.unit.IntOffset(lensOffsetPx.toInt(), 0) }
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(if (isDark()) Color(0xFF48484A) else Color.White)
            )

            Row(Modifier.fillMaxSize()) {
                tabs.forEach { (tab, meta) ->
                    val (title, icon) = meta
                    val active = selected == tab
                    val ink by animateColorAsState(
                        targetValue = if (active) IOSColors.blue else textSecondary(),
                        animationSpec = PhysicsSpring.colorBounce(),
                        label = "DockInk_$title",
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(tab) {
                                detectDragGestures(
                                    onDragStart = { pressedTab = tab },
                                    onDragEnd = {
                                        val targetIndex = ((baseOffset + dragOffset) / itemWidthPx)
                                            .roundToInt().coerceIn(0, tabs.size - 1)
                                        val target = tabs[targetIndex].first
                                        if (target != selected) {
                                            haptic.perform(HapticFeedbackEngine.HapticStyle.SELECTION)
                                            onSelected(target)
                                        }
                                        pressedTab = null
                                        dragOffset = 0f
                                    },
                                    onDragCancel = { pressedTab = null; dragOffset = 0f },
                                ) { change, amount ->
                                    change.consume()
                                    dragOffset += amount.x
                                }
                            }
                            .pointerInput(tab, "tap") {
                                detectTapGestures(
                                    onPress = {
                                        pressedTab = tab
                                        tryAwaitRelease()
                                        pressedTab = null
                                    },
                                    onTap = {
                                        if (!active) {
                                            haptic.perform(HapticFeedbackEngine.HapticStyle.SELECTION)
                                            onSelected(tab)
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = icon,
                                contentDescription = title,
                                tint = ink,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                title,
                                color = ink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun ScopedAppsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember { WhitelistManager() }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var whitelistMode by remember { mutableStateOf(manager.getMode()) }
    var enabledPackages by remember { mutableStateOf(manager.getWhitelist()) }
    var backProgress by remember { mutableFloatStateOf(0f) }
    var backFromLeft by remember { mutableStateOf(true) }
    PredictiveBackHandler(enabled = selected != null) { events ->
        try {
            events.collect { event: BackEventCompat ->
                backProgress = event.progress
                backFromLeft = event.swipeEdge == BackEventCompat.EDGE_LEFT
            }
            selected = null
            backProgress = 0f
        } catch (cancelled: CancellationException) {
            backProgress = 0f
            throw cancelled
        }
    }
    val scopedPackages by LsposedScopeState.packages
    val scopeSource by LsposedScopeState.source
    val frameworkLabel = stringResource(R.string.scope_framework_label)
    val frameworkNote = stringResource(R.string.scope_framework_note)
    val writeFailed = stringResource(R.string.whitelist_write_failed)
    var scopeRefreshing by remember { mutableStateOf(false) }
    val refreshScope: () -> Unit = {
        if (!scopeRefreshing) {
            scopeRefreshing = true
            scope.launch {
                withContext(Dispatchers.IO) {
                    (context.applicationContext as? Application)?.let { LsposedScopeState.refreshFromRoot(it) }
                }
                scopeRefreshing = false
            }
        }
    }
    // Re-read the real scope whenever this tab opens: it may have changed in LSPosed.
    LaunchedEffect(Unit) { refreshScope() }
    val apps by produceState<List<LaunchableApp>>(emptyList(), scopedPackages, context, frameworkLabel) {
        value = withContext(Dispatchers.IO) {
            scopedPackages.orEmpty().filter { it != context.packageName }.map { packageName ->
                if (LsposedScopeState.isFramework(packageName)) {
                    LaunchableApp(packageName, frameworkLabel, null)
                } else try {
                    val info = context.packageManager.getApplicationInfo(packageName, 0)
                    LaunchableApp(packageName, context.packageManager.getApplicationLabel(info).toString(), context.packageManager.getApplicationIcon(info))
                } catch (_: PackageManager.NameNotFoundException) {
                    // Still in the LSPosed scope (another user profile, or hidden from the
                    // package manager): show it by package name instead of dropping it.
                    LaunchableApp(packageName, packageName, null)
                }
            }.distinctBy { it.packageName }.sortedWith(
                compareBy<LaunchableApp> { LsposedScopeState.isFramework(it.packageName) }
                    .thenBy { it.label.lowercase(Locale.getDefault()) }
            )
        }
    }
    
    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp, 24.dp, 16.dp, 102.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(stringResource(R.string.app_haptics), color = textPrimary(), fontWeight = FontWeight.Bold, fontSize = 28.sp)
                Text(stringResource(R.string.scope_hint), color = textSecondary(), fontSize = 14.sp, modifier = Modifier.padding(top = 3.dp, bottom = 10.dp))
            }
            item {
                WhitelistPanel(
                    mode = whitelistMode,
                    enabledCount = enabledPackages.size,
                    onModeChange = { mode ->
                        val previous = whitelistMode
                        whitelistMode = mode
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) { manager.setMode(mode) }
                            if (!saved) {
                                whitelistMode = previous
                                Toast.makeText(context, writeFailed, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onClear = {
                        val previousMode = whitelistMode
                        val previousPackages = enabledPackages
                        whitelistMode = WhitelistManager.MODE_WHITELIST
                        enabledPackages = emptySet()
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) { manager.replacePackages(emptySet()) }
                            if (!saved) {
                                whitelistMode = previousMode
                                enabledPackages = previousPackages
                                Toast.makeText(context, writeFailed, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                )
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when (scopeSource) {
                            LsposedScopeState.Source.SERVICE -> stringResource(R.string.scope_source_service)
                            LsposedScopeState.Source.LSPOSED_DB -> stringResource(R.string.scope_source_db)
                            else -> stringResource(R.string.scope_source_fallback)
                        },
                        color = textSecondary(), fontSize = 12.sp, modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = refreshScope, enabled = !scopeRefreshing) { Text(stringResource(R.string.scope_refresh)) }
                }
            }
            if (scopedPackages == null) item { Text(stringResource(R.string.scope_not_found), color = textSecondary(), modifier = Modifier.padding(20.dp)) }
            else if (apps.isEmpty()) item { Text(stringResource(R.string.scope_empty), color = textSecondary(), modifier = Modifier.padding(20.dp)) }
            items(apps, key = { it.packageName }) { app ->
                if (LsposedScopeState.isFramework(app.packageName)) {
                    ScopedFrameworkRow(app.label, frameworkNote)
                    return@items
                }
                val whitelisted = whitelistMode == WhitelistManager.MODE_ALL || app.packageName in enabledPackages
                ScopedAppRow(app, whitelisted, onToggleWhitelist = { allowed ->
                    val previousPackages = enabledPackages
                    val previousMode = whitelistMode
                    enabledPackages = if (allowed) enabledPackages + app.packageName else enabledPackages - app.packageName
                    if (whitelistMode != WhitelistManager.MODE_WHITELIST) whitelistMode = WhitelistManager.MODE_WHITELIST
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) { manager.setPackageAllowed(app.packageName, allowed) }
                        if (!saved) {
                            // The root write failed: show the truth instead of a switch that
                            // would silently flip back the next time this page is opened.
                            enabledPackages = previousPackages
                            whitelistMode = previousMode
                            Toast.makeText(context, writeFailed, Toast.LENGTH_LONG).show()
                        }
                    }
                }) { selected = app.packageName }
            }
        }
        
        AnimatedVisibility(
            visible = selected != null,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(tween(220)),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(tween(180))
        ) {
            val packageName = selected ?: return@AnimatedVisibility
            val density = LocalDensity.current
            val direction = if (backFromLeft) 1f else -1f
            Box(
                Modifier.fillMaxSize().background(bgPrimary()).graphicsLayer {
                    translationX = with(density) { 56.dp.toPx() } * backProgress * direction
                    scaleX = 1f - (0.045f * backProgress)
                    scaleY = 1f - (0.045f * backProgress)
                    alpha = 1f - (0.16f * backProgress)
                    transformOrigin = TransformOrigin(if (backFromLeft) 0f else 1f, .5f)
                }
            ) {
                ScopedAppSettings(packageName = packageName, label = apps.firstOrNull { it.packageName == packageName }?.label ?: packageName, onBack = { selected = null })
            }
        }
    }
}

@Composable
private fun WhitelistPanel(
    mode: String,
    enabledCount: Int,
    onModeChange: (String) -> Unit,
    onClear: () -> Unit
) {
    val whitelistOnlyLabel = stringResource(R.string.whitelist_only)
    val allScopeLabel = stringResource(R.string.all_scope)
    val scopeAllDesc = stringResource(R.string.scope_all_desc)
    val scopeWhitelistDesc = stringResource(R.string.scope_whitelist_desc)
    Column(Modifier.fillMaxWidth().liquidGlass(20.dp).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.processing_scope), color = textPrimary(), fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text(
                    if (mode == WhitelistManager.MODE_ALL) scopeAllDesc else String.format(scopeWhitelistDesc, enabledCount),
                    color = textSecondary(), fontSize = 12.sp
                )
            }
            TextButton(onClick = onClear, enabled = enabledCount > 0) { Text(stringResource(R.string.clear)) }
        }
        Spacer(Modifier.height(10.dp))
        IOSSegmentedControl(
            items = listOf(WhitelistManager.MODE_WHITELIST, WhitelistManager.MODE_ALL),
            selected = mode,
            onSelect = onModeChange,
            label = { it -> if (it == WhitelistManager.MODE_WHITELIST) whitelistOnlyLabel else allScopeLabel }
        )
    }
}

@Composable private fun ScopedFrameworkRow(label: String, note: String) {
    Column(Modifier.fillMaxWidth().liquidGlass(20.dp).padding(14.dp)) {
        Text(label, color = textPrimary(), fontWeight = FontWeight.SemiBold)
        Text(note, color = textSecondary(), fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable private fun ScopedAppRow(app: LaunchableApp, whitelisted: Boolean, onToggleWhitelist: (Boolean) -> Unit, onClick: () -> Unit) {
    val initial = app.label.firstOrNull()?.uppercase() ?: "•"
    Row(Modifier.fillMaxWidth().liquidGlass(20.dp).clickable { onClick() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(IOSColors.indigo.copy(alpha=.10f)), contentAlignment = Alignment.Center) {
            if (app.icon != null) AndroidView(factory = { ImageView(it).apply { setImageDrawable(app.icon); scaleType = ImageView.ScaleType.CENTER_CROP } }, modifier = Modifier.fillMaxSize())
            else Text(initial, color=IOSColors.indigo, fontWeight=FontWeight.Bold, fontSize=19.sp)
        }
        Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text(app.label, color=textPrimary(), fontWeight=FontWeight.SemiBold); Text(app.packageName, color=textSecondary(), fontSize=12.sp, maxLines=1) }
        IOSToggle(checked = whitelisted, onToggle = { onToggleWhitelist(!whitelisted) })
        Spacer(Modifier.width(6.dp))
        Text("›", color=IOSColors.gray, fontSize=30.sp)
    }
}

@Composable private fun ScopedAppSettings(packageName: String, label: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scopedPrefs = remember(packageName) { context.getSharedPreferences("scoped_haptics_$packageName", Context.MODE_PRIVATE) }
    val global = remember { context.getSharedPreferences("haptics_config", Context.MODE_PRIVATE) }
    var enabled by remember(packageName) { mutableStateOf(scopedPrefs.getBoolean("master_switch", global.getBoolean("master_switch", true))) }
    var amp by remember(packageName) {
        mutableStateOf(scopedPrefs.getFloat("haptic_amplitude", global.getFloat("haptic_amplitude", 2.3f)).let { if (it.isFinite()) it.coerceIn(0.5f, 3.5f) else 2.3f })
    }
    var boost by remember(packageName) {
        mutableStateOf(scopedPrefs.getFloat("haptic_bass_boost", global.getFloat("haptic_bass_boost", 1.6f)).let { if (it.isFinite()) it.coerceIn(1.0f, 2.5f) else 1.6f })
    }
    var syncMs by remember(packageName) {
        mutableStateOf(scopedPrefs.getFloat("sync_offset_ms", global.getFloat("sync_offset_ms", 0f)).let { if (it.isFinite()) it.coerceIn(-100f, 200f) else 0f })
    }
    var contrast by remember(packageName) {
        mutableStateOf(scopedPrefs.getFloat("dynamics_contrast", global.getFloat("dynamics_contrast", 1.0f)).let { if (it.isFinite()) it.coerceIn(0.5f, 2.0f) else 1.0f })
    }
    LaunchedEffect(enabled, amp, boost, syncMs, contrast) {
        delay(160)
        scopedPrefs.edit().putBoolean("master_switch", enabled).putFloat("haptic_amplitude", amp).putFloat("haptic_bass_boost", boost).putFloat("sync_offset_ms", syncMs).putFloat("dynamics_contrast", contrast).apply()
        // P1: Deliver to current package only; no global broadcast.
        runCatching { ConfigRefreshReceiver.sendRefresh(context, listOf(packageName)) }
            .onFailure { Log.w("HapticDashboard", "scoped refresh failed", it) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 24.dp, 16.dp, 104.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "返回应用列表", tint = IOSColors.blue, modifier = Modifier.size(24.dp))
        }
        Text(label, color=textPrimary(), fontSize=27.sp, fontWeight=FontWeight.Bold)
        Text(packageName, color=textSecondary(), fontSize=13.sp)
        Text(stringResource(R.string.scoped_hint), color=textSecondary(), fontSize=13.sp, modifier=Modifier.liquidGlass(16.dp).padding(14.dp))
        Row(Modifier.fillMaxWidth().liquidGlass().padding(16.dp), verticalAlignment=Alignment.CenterVertically) { Text(stringResource(R.string.enable_haptic), Modifier.weight(1f), color=textPrimary(), fontWeight=FontWeight.Medium); IOSToggle(checked = enabled, onToggle = { enabled = !enabled }) }
        Column(Modifier.liquidGlass().padding(16.dp), verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.dedicated_intensity), color=textPrimary(), fontWeight=FontWeight.SemiBold)
            IOSSettingSliderRow(stringResource(R.string.total_intensity), amp, .5f..3.5f, "x") { amp = it }
            IOSSettingSliderRow(stringResource(R.string.bass_boost), boost, 1f..2.5f, "x") { boost = it }
            IOSSettingSliderRow("轻重对比", contrast, 0.5f..2.0f, "x") { contrast = it }
            IOSSettingSliderRow("同步补偿", syncMs, -100f..200f, "ms") { syncMs = it }
        }
    }
}


@Composable
fun IOSHeaderCard(
    onRestartScopedApps: () -> Unit = {},
    onShowAbout: () -> Unit = {}
) {
    val context = LocalContext.current
    val hapticEngine = remember { HapticFeedbackEngine.create(context) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("MusicHapticsX", color = textPrimary(), fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
                modifier = Modifier.clickable { onShowAbout() }
            )
            Text("实时音乐触觉", color = textSecondary(), fontSize = 13.sp, letterSpacing = 0.2.sp)
        }
        IconButton(onClick = {
            hapticEngine.perform(HapticFeedbackEngine.HapticStyle.KICK)
            onRestartScopedApps()
        }) {
            Icon(Icons.Default.Refresh, "重启作用域 App", tint = textPrimary(), modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
fun IOSHardwareProfileCard(
    rootVerified: Boolean,
    profileId: String,
    fingerprint: String,
    forceDefaultAmplitude: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
) {
    val profile = detectDeviceProfile(persistedProfileId = profileId)
    val tuning = remember(profile) { DeviceTuningRegistry.current(profile) }
    val hwContext = LocalContext.current
    val amplitudeControlAvailable = remember(hwContext) {
        runCatching {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                (hwContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                hwContext.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            vibrator?.hasAmplitudeControl() == true
        }.getOrDefault(false)
    }
    val hardwareHaptic = remember(hwContext) { HapticFeedbackEngine.create(hwContext) }
    // Root is an optional enhancement, not a requirement for Android's
    // framework vibrator path. Keep the non-root state neutral rather than red.
    val statusColor = if (rootVerified) IOSColors.green else IOSColors.blue
    val statusText = when {
        rootVerified && fingerprint.isNotBlank() -> "Root 已验证 · 板级信息已读取"
        rootVerified -> "Root 已验证 · 使用机型默认调校"
        else -> "Root 未验证 · 系统振动通道仍可用"
    }
    val compactFingerprint = fingerprint.lineSequence()
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString(" · ")
        .ifBlank { "尚未读取硬件指纹" }

    
    val dividerColor = separatorColor().copy(alpha = 0.55f)
    val headerShape = RoundedCornerShape(22.dp)
    val reducedMotion = LocalPrefersReducedMotion.current
    
    
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.9f, stiffness = 320f),
        label = "HardwareChevron",
    )
    
    
    
    val foldExpandSpec: FiniteAnimationSpec<IntSize> =
        if (reducedMotion) tween(160) else spring(dampingRatio = 0.9f, stiffness = 300f)
    val foldFadeSpec: FiniteAnimationSpec<Float> =
        if (reducedMotion) tween(160) else spring(dampingRatio = 1f, stiffness = 400f)
    val foldShrinkSpec: FiniteAnimationSpec<IntSize> =
        if (reducedMotion) tween(120) else spring(dampingRatio = 1f, stiffness = 400f)

    Column(
        Modifier.fillMaxWidth().liquidGlass().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(headerShape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp))
                .background(statusColor.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Security, null, tint = statusColor, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.hardware_haptic), color = textPrimary(), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(statusText, color = statusColor, fontSize = 12.sp)
            }
            IconButton(onClick = onRefresh, enabled = !refreshing) {
                if (refreshing) CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp, color = IOSColors.blue)
                else Icon(Icons.Default.Refresh, "重新检测硬件", tint = IOSColors.blue)
            }
            
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            
                            hardwareHaptic.perform(HapticFeedbackEngine.HapticStyle.SELECTION)
                            onToggleExpanded()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "收起硬件触觉适配详情" else "展开硬件触觉适配详情",
                    tint = if (expanded) IOSColors.blue else textSecondary(),
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }
        }
        
        
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = foldExpandSpec,
                expandFrom = Alignment.Top,
            ) + fadeIn(foldFadeSpec),
            exit = shrinkVertically(
                animationSpec = foldShrinkSpec,
                shrinkTowards = Alignment.Top,
            ) + fadeOut(tween(if (reducedMotion) 120 else 140)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = dividerColor)
                Text(profile.name, color = textPrimary(), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    "调校基线  ·  f₀ ${profile.actuator.resonanceFreq.toInt()} Hz  ·  Q ${"%.1f".format(Locale.ROOT, profile.actuator.qFactor)}  ·  上升 ${"%.1f".format(Locale.ROOT, profile.actuator.riseTimeMs)} ms",
                    color = textSecondary(), fontSize = 12.sp
                )
                Text(
                    "输出节奏  ·  最小间隔 ${tuning.minIntervalMs} ms  ·  机型策略上限 ${tuning.cappedAmplitude(profile)}/255",
                    color = textSecondary(), fontSize = 12.sp
                )
                Text(
                    when {
                        forceDefaultAmplitude -> "力度模式：已启用强制满驱动；幅度差异主要通过时长与节奏塑造"
                        tuning.preferDefaultAmplitude -> "力度模式：该机型策略优先系统默认幅度；实际强度由 ROM / 振动 HAL 决定"
                        amplitudeControlAvailable -> "力度模式：系统支持逐段幅度控制，可执行五段包络与设备限幅"
                        else -> "力度模式：系统未提供线性幅控；保留静音间隔，并按能力回退到原语或默认幅度波形"
                    },
                    color = textTertiary(), fontSize = 11.sp
                )
                Text(
                    "机型上限仅在可控幅度或已建立的直驱通道中可强制执行，系统默认幅度路径无法由 Android API 保证逐段限幅",
                    color = textTertiary(), fontSize = 11.sp
                )
                Text(
                    "频响与热参数为机型调校初始估算，不代表实时测量；设备上限仍以系统实际能力为准",
                    color = textTertiary(), fontSize = 11.sp
                )
                Text(compactFingerprint, color = textTertiary(), fontSize = 11.sp, maxLines = 2)
                Text(stringResource(R.string.recheck_hint), color = textTertiary(), fontSize = 11.sp)
            }
        }
    }
}
@Composable
private fun AdvancedSettingsSection(
    title: String,
    description: String,
    initiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable(title) { mutableStateOf(initiallyExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220),
        label = "advanced-section-chevron"
    )
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark()) IOSColors.darkCardAlt.copy(alpha = 0.68f) else IOSColors.lightCardAlt.copy(alpha = 0.76f))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(role = Role.Button) { expanded = !expanded }
                .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = textPrimary(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(description, color = textSecondary(), fontSize = 12.sp)
            }
            Icon(
                Icons.Default.ExpandMore,
                contentDescription = if (expanded) "收起 $title" else "展开 $title",
                tint = textSecondary(),
                modifier = Modifier.size(22.dp).rotate(chevronRotation)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240, easing = LinearOutSlowInEasing), Alignment.Top) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(200, easing = FastOutLinearInEasing), Alignment.Top) + fadeOut(tween(140))
        ) {
            Column(
                Modifier.fillMaxWidth().padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

@Composable
fun IOSControlPanel(
    selectedPreset: Preset, onPresetChange: (Preset) -> Unit,
    showAdvancedSettings: Boolean, onAdvancedSettingsToggle: () -> Unit,
    customAmplitude: Float, onAmplitudeChange: (Float) -> Unit,
    customBassBoost: Float, onBassBoostChange: (Float) -> Unit,
    synthLraF0: Float, onSynthLraF0Change: (Float) -> Unit,
    synthLraQ: Float, onSynthLraQChange: (Float) -> Unit,
    synthAttackImpact: Float, onSynthAttackImpactChange: (Float) -> Unit,
    synthDecayImpact: Float, onSynthDecayImpactChange: (Float) -> Unit,
    synthAttackContinuous: Float, onSynthAttackContinuousChange: (Float) -> Unit,
    synthDecayContinuous: Float, onSynthDecayContinuousChange: (Float) -> Unit,
    synthReleaseTau: Float, onSynthReleaseTauChange: (Float) -> Unit,
    synthSustainLevel: Float, onSynthSustainLevelChange: (Float) -> Unit,
    synthThermalWarn: Float, onSynthThermalWarnChange: (Float) -> Unit,
    synthThermalCrit: Float, onSynthThermalCritChange: (Float) -> Unit,
    synthThermalRth: Float, onSynthThermalRthChange: (Float) -> Unit,
    synthThermalCth: Float, onSynthThermalCthChange: (Float) -> Unit,
    synthImpactGain: Float, onSynthImpactGainChange: (Float) -> Unit,
    synthContinuousGain: Float, onSynthContinuousGainChange: (Float) -> Unit,
    synthTextureGain: Float, onSynthTextureGainChange: (Float) -> Unit,
    synthMasterGain: Float, onSynthMasterGainChange: (Float) -> Unit,
    
    
    stylePreset: StylePreset, onStylePresetChange: (StylePreset) -> Unit,
    isForceDefaultAmpActive: Boolean = false, onForceDefaultAmpClick: () -> Unit = {},
    syncOffsetMs: Float = 0f, onSyncOffsetChange: (Float) -> Unit = {},
    dynamicsContrast: Float = 1.0f, onDynamicsContrastChange: (Float) -> Unit = {},
) {
    val context = LocalContext.current
    val hapticEngine = remember { HapticFeedbackEngine.create(context) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().liquidGlass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            
            
            Text(stringResource(R.string.gain_level), color = textSecondary(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            IOSSegmentedControl(items = Preset.entries.toList(), selected = selectedPreset, onSelect = onPresetChange, label = { it.label })
            IOSSettingSliderRow("整体力度", customAmplitude, 0.5f..3.5f, "x", onAmplitudeChange)
            IOSSettingSliderRow("低频权重", customBassBoost, 1.0f..2.5f, "x", onBassBoostChange)
            IOSSettingSliderRow("轻重对比", dynamicsContrast, 0.5f..2.0f, "x", onDynamicsContrastChange)
            IOSSettingSliderRow("同步补偿", syncOffsetMs, -100f..200f, "ms", onSyncOffsetChange)
            Text(
                "力度采用软限幅保留强弱层次；风格预设控制起音、释放与频段；硬件上限按机型单独约束；" +
                    "轻重对比大于 1 时轻拍更轻、重拍更重；同步补偿为正时振动更早触发（振动慢于声音就调大），为负则更晚",
                color = textTertiary(), fontSize = 11.sp
            )
            
            
            
            

            
            
            Text(stringResource(R.string.style_preset), color = textSecondary(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StylePreset.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { preset ->
                            val isSelected = stylePreset == preset
                            Box(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) IOSColors.blue.copy(alpha = 0.12f) else Color.Transparent)
                                    .border(if (isSelected) 1.dp else 0.dp, if (isSelected) IOSColors.blue else Color.Transparent, RoundedCornerShape(12.dp))
                                    .clickable {
                                        if (!isSelected) {
                                            onStylePresetChange(preset)
                                            hapticEngine.perform(HapticFeedbackEngine.HapticStyle.SELECTION)
                                        }
                                    }.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(preset.label, color = if (isSelected) IOSColors.blue else textSecondary(), fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
                                    Text(preset.description, color = if (isSelected) IOSColors.blue.copy(alpha = 0.8f) else textSecondary(), fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            
            Text(
                "锐度 ${"%.2f".format(stylePreset.sharpness)} · 起音 x${"%.2f".format(stylePreset.attackScale)} · " +
                    "频段 ${stylePreset.lowCutHz.toInt()}-${stylePreset.highCutHz.toInt()}Hz · " +
                    "冷却 ${stylePreset.cooldownMs}ms · 增益 x${"%.2f".format(stylePreset.ampScale)}",
                color = textSecondary(), fontSize = 12.sp,
            )
        }

        AnimatedVisibility(
            visible = showAdvancedSettings,
            enter = expandVertically(tween(300, easing = LinearOutSlowInEasing), Alignment.Top) + fadeIn(tween(250)),
            exit = shrinkVertically(tween(260, easing = FastOutLinearInEasing), Alignment.Top) + fadeOut(tween(180))
        ) {
            Column(Modifier.fillMaxWidth().liquidGlass().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.advanced_settings), color = textPrimary(), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("按调校目的分组，展开后再调整参数", color = textSecondary(), fontSize = 12.sp)
                }

                AdvancedSettingsSection(
                    title = "执行器与驱动",
                    description = "驱动策略、LRA 谐振频率与品质因子",
                    initiallyExpanded = true
                ) {
                    IOSButton(
                        stringResource(R.string.force_full_drive), isForceDefaultAmpActive, Modifier.fillMaxWidth(),
                        hapticStyle = if (!isForceDefaultAmpActive) HapticFeedbackEngine.HapticStyle.KICK else HapticFeedbackEngine.HapticStyle.IMPACT
                    ) { onForceDefaultAmpClick() }
                    Text(stringResource(R.string.force_drive_hint), color = textSecondary(), fontSize = 12.sp)
                    IOSSettingSliderRow("LRA 谐振频率", synthLraF0, 150f..250f, "Hz", onSynthLraF0Change)
                    IOSSettingSliderRow("LRA 品质因子 Q", synthLraQ, 5f..30f, "", onSynthLraQChange)
                }

                AdvancedSettingsSection(
                    title = "波形包络",
                    description = "控制冲击、持续触感和释放过程"
                ) {
                    IOSSettingSliderRow("冲击攻击时间", synthAttackImpact * 1000f, 0.1f..10f, "ms", { onSynthAttackImpactChange(it / 1000f) })
                    IOSSettingSliderRow("冲击衰减时间", synthDecayImpact * 1000f, 1f..100f, "ms", { onSynthDecayImpactChange(it / 1000f) })
                    IOSSettingSliderRow("持续音攻击时间", synthAttackContinuous * 1000f, 1f..50f, "ms", { onSynthAttackContinuousChange(it / 1000f) })
                    IOSSettingSliderRow("持续音衰减时间", synthDecayContinuous * 1000f, 10f..200f, "ms", { onSynthDecayContinuousChange(it / 1000f) })
                    IOSSettingSliderRow("释放时间", synthReleaseTau * 1000f, 10f..200f, "ms", { onSynthReleaseTauChange(it / 1000f) })
                    IOSSettingSliderRow("维持电平", synthSustainLevel, 0.1f..0.8f, "", onSynthSustainLevelChange)
                }

                AdvancedSettingsSection(
                    title = "软件热负载估算",
                    description = "仅用于 Kotlin 振幅合成路径，不是硬件温度保护"
                ) {
                    Text(
                        "分级脉冲与 Native Direct Drive 不使用此模型。它不是实测马达温度，也不构成驱动或 HAL 层硬件保护",
                        color = textSecondary(), fontSize = 12.sp
                    )
                    IOSSettingSliderRow("热警告温度", synthThermalWarn, 50f..85f, "°C", onSynthThermalWarnChange)
                    IOSSettingSliderRow("热临界温度", synthThermalCrit, 80f..110f, "°C", onSynthThermalCritChange)
                    IOSSettingSliderRow("热阻 Rth", synthThermalRth, 10f..50f, "°C/W", onSynthThermalRthChange)
                    IOSSettingSliderRow("热容 Cth", synthThermalCth, 0.5f..5.0f, "J/°C", onSynthThermalCthChange)
                }

                AdvancedSettingsSection(
                    title = "层级增益",
                    description = "分别调节瞬态、持续音、纹理与总输出"
                ) {
                    IOSSettingSliderRow("冲击增益", synthImpactGain, 0.1f..3.0f, "x", onSynthImpactGainChange)
                    IOSSettingSliderRow("持续音增益", synthContinuousGain, 0.1f..3.0f, "x", onSynthContinuousGainChange)
                    IOSSettingSliderRow("纹理增益", synthTextureGain, 0.1f..3.0f, "x", onSynthTextureGainChange)
                    IOSSettingSliderRow("主增益", synthMasterGain, 0.1f..3.0f, "x", onSynthMasterGainChange)
                }
            }
        }

        IOSButton(
            if (showAdvancedSettings) "收起高级设置" else "展开高级设置", showAdvancedSettings, Modifier.fillMaxWidth(),
            hapticStyle = if (!showAdvancedSettings) HapticFeedbackEngine.HapticStyle.CRESCENDO else HapticFeedbackEngine.HapticStyle.IMPACT,
            onClick = onAdvancedSettingsToggle
        )
    }
}


@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val hapticEngine = remember { HapticFeedbackEngine.create(context) }
    
    Box(modifier = Modifier.fillMaxSize().background(bgPrimary())) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 24.dp, 16.dp, 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "返回控制台", tint = IOSColors.blue, modifier = Modifier.size(24.dp))
                }
                Text(stringResource(R.string.about), color = textPrimary(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(44.dp))
            }
            
            Spacer(Modifier.height(16.dp))
            
            Column(Modifier.fillMaxWidth().liquidGlass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.version_info), color = textSecondary(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text("MusicHapticsX ${BuildConfig.VERSION_NAME}", color = textPrimary(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("(${BuildConfig.VERSION_CODE})", color = textSecondary(), fontSize = 13.sp)
            }
            
            Column(Modifier.fillMaxWidth().liquidGlass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.developer_info), color = textSecondary(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.developer), color = textPrimary(), fontSize = 16.sp)
                IOSButton("QQ交流群：1047262325", false, Modifier.fillMaxWidth(), HapticFeedbackEngine.HapticStyle.SUCCESS) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("QQ群号", "1047262325"))
                    Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                }
            }
            
            Column(Modifier.fillMaxWidth().liquidGlass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.repo), color = textSecondary(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(
                    "github.com/mouya-q/MusicHaptics",
                    color = IOSColors.blue, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth().clickable {
                        hapticEngine.perform(HapticFeedbackEngine.HapticStyle.SELECTION)
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/mouya-q/MusicHaptics"))) } catch (e: Exception) {}
                    }
                )
            }
            
            Column(Modifier.fillMaxWidth().liquidGlass().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.usage_tip), color = textSecondary(), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Text(stringResource(R.string.usage_tip_desc), color = textPrimary(), fontSize = 14.sp)
            }
        }
    }
}


private data class ScopedApp(val packageName: String, val label: String)

@Composable
private fun ScopedAppsRestartDialog(show: Boolean, onDismiss: () -> Unit, onConfirm: (List<String>) -> Unit) {
    val context = LocalContext.current
    val scopedPackages = remember { listOf(
        "tv.danmaku.bili", "com.kugou.android", "com.kugou.android.lite", "cn.kuwo.player",
        "com.md3music.md3music", "com.netease.cloudmusic", "com.tencent.qqmusic",
        "com.ss.android.ugc.aweme", "com.smile.gifmaker", "fm.xiami.main", "cmccwm.mobilemusic",
        "com.luna.music", "com.spotify.music", "com.google.android.apps.youtube.music"
    ) }
    val apps = remember {
        scopedPackages.mapNotNull { pkg ->
            try {
                val info = context.packageManager.getApplicationInfo(pkg, 0)
                ScopedApp(pkg, context.packageManager.getApplicationLabel(info).toString())
            } catch (_: Exception) { null }
        }
    }
    val selected = remember { mutableStateListOf<String>().apply { addAll(apps.map { it.packageName }) } }
    val haptic = remember { HapticFeedbackEngine.create(context) }
    val reducedMotion = LocalPrefersReducedMotion.current

    
    
    
    
    
    
    AnimatedVisibility(
        visible = show,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(140)),
    ) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.40f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val enterSpec = if (reducedMotion) tween(180) else spring<Float>(dampingRatio = 0.85f, stiffness = 320f)
        AnimatedVisibility(
            visible = true,
            enter = (if (reducedMotion) fadeIn(tween(180)) else fadeIn(tween(180)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = enterSpec,
                transformOrigin = TransformOrigin(0.5f, 0.5f),
            )),
            
            exit = if (reducedMotion) fadeOut(tween(140)) else fadeOut(tween(150)) + scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(150),
                transformOrigin = TransformOrigin(0.5f, 0.5f),
            ),
        ) {
            Column(
                Modifier
                    .padding(horizontal = 20.dp, vertical = 24.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    
                    
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .sheetSurface(28.dp)
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(stringResource(R.string.restart_scope_apps), color = textPrimary(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.restart_scope_hint), color = textSecondary(), fontSize = 14.sp)
                Text(
                    "将尝试通过 Root 执行 force-stop；未获取 Root 权限时，请手动结束并重新打开所选 App",
                    color = IOSColors.orange, fontSize = 12.sp,
                )
                Spacer(Modifier.height(2.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (apps.isEmpty()) Text(stringResource(R.string.no_scope_apps), color = textSecondary())
                    apps.forEach { app ->
                        
                        
                        
                        val isChecked = app.packageName in selected
                        val rowInteraction = remember { MutableInteractionSource() }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isChecked) IOSColors.blue.copy(alpha = if (isDark()) 0.20f else 0.10f)
                                    else if (isDark()) Color.White.copy(alpha = 0.06f) else IOSColors.lightCardAlt
                                )
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = null,
                                ) {
                                    
                                    haptic.perform(HapticFeedbackEngine.HapticStyle.SELECTION)
                                    if (isChecked) selected.remove(app.packageName)
                                    else selected.add(app.packageName)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = IOSColors.blue,
                                    uncheckedColor = IOSColors.gray,
                                    checkmarkColor = Color.White,
                                ),
                            )
                            Column {
                                Text(app.label, color = textPrimary(), fontSize = 15.sp)
                                Text(app.packageName, color = textTertiary(), fontSize = 11.sp)
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IOSButton("取消", false, Modifier.weight(1f), HapticFeedbackEngine.HapticStyle.SOFT_TAP) {
                        onDismiss()
                    }
                    Spacer(Modifier.width(10.dp))
                    IOSButton(
                        "确定重启",
                        selected.isNotEmpty(),
                        Modifier.weight(1f),
                        HapticFeedbackEngine.HapticStyle.SUCCESS,
                    ) {
                        onConfirm(selected.toList())
                    }
                }
            }
        }
    }
    }
}

private fun forceStopSelectedAppsWithRoot(packages: List<String>): Boolean {
    // Package names reach a root shell: accept only well-formed ones (scope entries now
    // come from LSPosed's database as well) and never the framework pseudo-packages.
    val safe = packages.filter {
        Regex("^[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+$").matches(it) && !LsposedScopeState.isFramework(it)
    }
    if (safe.isEmpty()) return false
    return try {
        val command = safe.joinToString("; ") { "am force-stop ${it}" }
        val process = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
        process.waitFor() == 0
    } catch (_: Exception) { false }
}


enum class Preset(val label: String) {
    LOW("Low"), MID("Mid"), HIGH("High"), ULTRA("Ultra")
}