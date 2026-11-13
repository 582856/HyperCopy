package io.github.hypercopy.ui.pages.settings

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.hypercopy.AppIconCache
import io.github.hypercopy.R
import io.github.hypercopy.data.settings.CopyDirectBrowser
import io.github.hypercopy.data.settings.CopyDirectPosition
import io.github.hypercopy.data.settings.loadCopyDirectBrowsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun CopyDirectPositionOverlay(
    initialPosition: CopyDirectPosition,
    browserPackage: String,
    onDismiss: () -> Unit,
    onSave: (CopyDirectPosition) -> Unit,
) {
    var leftRatio by rememberSaveable { mutableStateOf(initialPosition.leftRatio) }
    var rightRatio by rememberSaveable { mutableStateOf(initialPosition.rightRatio) }
    var leftHeight by remember { mutableIntStateOf(0) }
    var rightHeight by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val fallbackLabel = stringResource(R.string.copy_direct_preview_browser)
    var browser by remember { mutableStateOf(CopyDirectBrowser("", fallbackLabel)) }
    var icon by remember { mutableStateOf(AppIconCache.get("")) }
    LaunchedEffect(browserPackage) {
        browser = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val candidates = listOf(browserPackage, "com.android.browser").filter { it.isNotBlank() }
            candidates.firstNotNullOfOrNull { pkg ->
                runCatching { CopyDirectBrowser(pkg, pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()) }.getOrNull()
            } ?: loadCopyDirectBrowsers(pm).firstOrNull() ?: CopyDirectBrowser("", fallbackLabel)
        }
        icon = AppIconCache.load(context.applicationContext, browser.packageName)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
        ) {
            val density = LocalDensity.current
            val availableHeight = constraints.maxHeight
            val panelWidth = minOf(120.dp, maxWidth * 0.32f)
            val edgeMargin = with(density) { 12.dp.roundToPx() }
            val bubbleMaxWidth = ((maxWidth - panelWidth) / 2 - 20.dp).coerceAtLeast(0.dp)
            for (isLeft in listOf(true, false)) {
                val measuredHeight = if (isLeft) leftHeight else rightHeight
                val bubbleHeight = measuredHeight.takeIf { it > 0 } ?: with(density) { 36.dp.roundToPx() }
                val ratio = if (isLeft) leftRatio else rightRatio
                val currentRatio by rememberUpdatedState(ratio)
                val label = stringResource(R.string.copy_direct_preview_open, browser.label)
                AndroidView(
                    factory = { createCopyDirectPreview(it) },
                    update = { view ->
                        view.findViewWithTag<TextView>("preview_title").text = label
                        view.findViewWithTag<ImageView>("preview_icon").setImageBitmap(icon)
                    },
                    modifier = Modifier
                        .align(if (isLeft) AbsoluteAlignment.TopLeft else AbsoluteAlignment.TopRight)
                        .absoluteOffset {
                            IntOffset(if (isLeft) edgeMargin else -edgeMargin, CopyDirectPosition.top(availableHeight, bubbleHeight, ratio))
                        }
                        .widthIn(max = bubbleMaxWidth)
                        .onSizeChanged { if (isLeft) leftHeight = it.height else rightHeight = it.height }
                        .pointerInput(isLeft, availableHeight, bubbleHeight) {
                            var dragTop = 0f
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragTop = CopyDirectPosition.top(availableHeight, bubbleHeight, currentRatio).toFloat()
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragTop = (dragTop + amount.y).coerceIn(0f, (availableHeight - bubbleHeight).coerceAtLeast(0).toFloat())
                                    val updated = CopyDirectPosition.ratio(availableHeight, bubbleHeight, dragTop)
                                    if (isLeft) leftRatio = updated else rightRatio = updated
                                },
                            )
                        },
                )
            }
            Column(
                modifier = Modifier.align(Alignment.Center)
                    .width(panelWidth)
                    .background(MiuixTheme.colorScheme.surface, RoundedCornerShape(20.dp))
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.copy_direct_position_overlay_hint),
                    style = MiuixTheme.textStyles.body2,
                    textAlign = TextAlign.Center,
                )
                TextButton(text = stringResource(R.string.action_cancel), onClick = onDismiss, modifier = Modifier.fillMaxWidth())
                TextButton(
                    text = stringResource(R.string.copy_direct_position_done),
                    onClick = { onSave(CopyDirectPosition(true, leftRatio, rightRatio).normalized()) },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

internal fun createCopyDirectPreview(context: Context): View {
    val nativePreview = runCatching {
        // Reuse resources only; no AI engine code is loaded into HyperCopy.
        val aiContext = context.createPackageContext("com.xiaomi.aicr", 0)
        val resources = aiContext.resources
        fun resource(name: String, type: String) = resources.getIdentifier(name, type, "com.xiaomi.aicr")
        val root = LayoutInflater.from(aiContext).inflate(resource("view_bubble", "layout"), null) as ViewGroup
        root.findViewById<TextView>(resource("bubble_title", "id")).apply {
            tag = "preview_title"
            visibility = View.VISIBLE
            typeface = Typeface.DEFAULT
        }
        root.findViewById<ImageView>(resource("bubble_icon", "id")).apply {
            tag = "preview_icon"
            visibility = View.VISIBLE
        }
        root.findViewById<View>(resource("bubble_description", "id")).visibility = View.GONE
        val content = root.getChildAt(0)
        content.background = aiContext.getDrawable(resource("bubble_background", "drawable"))
        root
    }.getOrNull()
    if (nativePreview != null) return nativePreview

    val density = context.resources.displayMetrics.density
    fun dp(value: Int) = (value * density + 0.5f).toInt()
    val night = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    val content = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply {
            setColor(if (night) Color.rgb(44, 44, 44) else Color.WHITE)
            cornerRadius = dp(18).toFloat()
        }
        addView(ImageView(context).apply { tag = "preview_icon" }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(6) })
        addView(TextView(context).apply {
            tag = "preview_title"
            textSize = 15f
            maxWidth = dp(234)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(if (night) Color.WHITE else Color.BLACK)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }
    return FrameLayout(context).apply { addView(content) }
}
