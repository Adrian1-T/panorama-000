package com.panorama.widgets.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.MainActivity
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetStyleConfig
import com.panorama.widgets.data.WidgetType

fun openWidgetConfigAction(context: Context, type: WidgetType, appWidgetId: Int): Action {
    val intent = Intent(context, MainActivity::class.java).apply {
        data = Uri.parse("panorama://config/${type.id}/$appWidgetId")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return actionStartActivity(intent)
}

fun openWidgetHistoryAction(context: Context, type: WidgetType, appWidgetId: Int): Action {
    val intent = Intent(context, MainActivity::class.java).apply {
        data = Uri.parse("panorama://history/${type.id}/$appWidgetId")
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    return actionStartActivity(intent)
}

@Composable
fun GlanceStyledContainer(
    style: WidgetStyleConfig,
    enableRootClick: Boolean = true,
    rootClickAction: Action? = null,
    content: @Composable () -> Unit
) {
    val size = LocalSize.current
    val isHorizontal = style.sizePreset != WidgetSizePreset.COMPACT_2X2 || size.width >= 200.dp
    val bgBitmap = if (style.hasCustomImage) {
        WidgetBitmapHelper.renderStyledBackgroundBitmap(
            style = style,
            widthPx = if (isHorizontal) 640 else 420,
            heightPx = if (isHorizontal && size.height < 120.dp) 220 else 420,
            isHorizontalFade = isHorizontal
        )
    } else {
        null
    }

    val bgColor = if (style.hasCustomImage && style.useFadeOverlay) style.resolvedFadeColor()
    else style.palette.surfaceColor

    var rootModifier = GlanceModifier
        .fillMaxSize()
        .cornerRadius(style.shape.cornerDp.dp)
        .background(ColorProvider(bgColor))

    if (enableRootClick) {
        val action = rootClickAction ?: androidx.glance.action.actionStartActivity<MainActivity>()
        rootModifier = rootModifier.clickable(action)
    }

    Box(
        modifier = rootModifier,
        contentAlignment = Alignment.Center
    ) {
        if (bgBitmap != null) {
            Image(
                provider = ImageProvider(bgBitmap),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(style.shape.cornerDp.dp)
            )
        }
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            content()
        }
    }
}
