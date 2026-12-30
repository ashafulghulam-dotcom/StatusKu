package com.example.ui.components

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class DeviceFormFactor {
    COMPACT,
    MEDIUM,
    EXPANDED,
    TV
}

@Immutable
data class AdaptiveSpec(
    val formFactor: DeviceFormFactor,
    val gridColumns: Int,
    val horizontalPadding: Dp,
    val verticalPadding: Dp,
    val gridSpacing: Dp,
    val useNavRail: Boolean,
    val usePermanentSidebar: Boolean,
    val useTwoPaneSocial: Boolean,
    val useCompactHeaderRow: Boolean,
    val isTv: Boolean
)

@Composable
fun rememberIsTelevision(): Boolean {
    val context = LocalContext.current
    return remember(context) { isTelevisionDevice(context) }
}

fun isTelevisionDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(UiModeManager::class.java)
    val isTvUiMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    val hasLeanback = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    val hasNoTouch = !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
    return isTvUiMode || (hasLeanback && hasNoTouch)
}

fun computeAdaptiveSpec(
    availableWidth: Dp,
    availableHeight: Dp,
    isTv: Boolean
): AdaptiveSpec {
    return when {
        isTv -> AdaptiveSpec(
            formFactor = DeviceFormFactor.TV,
            gridColumns = if (availableWidth >= 1100.dp) 5 else 4,
            horizontalPadding = 32.dp,
            verticalPadding = 20.dp,
            gridSpacing = 20.dp,
            useNavRail = false,
            usePermanentSidebar = true,
            useTwoPaneSocial = true,
            useCompactHeaderRow = true,
            isTv = true
        )
        availableWidth >= 1000.dp -> AdaptiveSpec(
            formFactor = DeviceFormFactor.EXPANDED,
            gridColumns = if (availableWidth >= 1280.dp) 5 else 4,
            horizontalPadding = 28.dp,
            verticalPadding = 12.dp,
            gridSpacing = 16.dp,
            useNavRail = false,
            usePermanentSidebar = true,
            useTwoPaneSocial = true,
            useCompactHeaderRow = true,
            isTv = false
        )
        availableWidth >= 840.dp -> AdaptiveSpec(
            formFactor = DeviceFormFactor.EXPANDED,
            gridColumns = 4,
            horizontalPadding = 24.dp,
            verticalPadding = 12.dp,
            gridSpacing = 16.dp,
            useNavRail = true,
            usePermanentSidebar = false,
            useTwoPaneSocial = true,
            useCompactHeaderRow = true,
            isTv = false
        )
        availableWidth >= 600.dp -> AdaptiveSpec(
            formFactor = DeviceFormFactor.MEDIUM,
            gridColumns = 3,
            horizontalPadding = 20.dp,
            verticalPadding = 10.dp,
            gridSpacing = 14.dp,
            useNavRail = true,
            usePermanentSidebar = false,
            useTwoPaneSocial = availableWidth >= 720.dp && availableHeight < availableWidth,
            useCompactHeaderRow = availableWidth >= 680.dp,
            isTv = false
        )
        else -> AdaptiveSpec(
            formFactor = DeviceFormFactor.COMPACT,
            gridColumns = 2,
            horizontalPadding = 16.dp,
            verticalPadding = 8.dp,
            gridSpacing = 12.dp,
            useNavRail = false,
            usePermanentSidebar = false,
            useTwoPaneSocial = false,
            useCompactHeaderRow = false,
            isTv = false
        )
    }
}

/**
 * Adds crisp emerald focus ring for Android TV D-Pad / Laptop keyboard navigation
 * and subtle scale elevation for both focus and mouse hover states.
 */
fun Modifier.adaptiveFocusHighlight(
    shape: Shape = RoundedCornerShape(18.dp),
    scaleOnFocus: Float = 1.03f,
    borderWidth: Dp = 3.dp
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    var isHovered by remember { mutableStateOf(false) }
    val active = isFocused || isHovered
    val scale by animateFloatAsState(
        targetValue = if (isFocused) scaleOnFocus else if (isHovered) 1.015f else 1f,
        animationSpec = spring(stiffness = 450f, dampingRatio = 0.72f),
        label = "adaptive_focus_scale"
    )
    val ringColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else if (isHovered) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    } else {
        Color.Transparent
    }

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    when (event.type) {
                        PointerEventType.Enter -> isHovered = true
                        PointerEventType.Exit -> isHovered = false
                        else -> Unit
                    }
                }
            }
        }
        .border(
            width = if (active) borderWidth else 0.dp,
            color = ringColor,
            shape = shape
        )
}
