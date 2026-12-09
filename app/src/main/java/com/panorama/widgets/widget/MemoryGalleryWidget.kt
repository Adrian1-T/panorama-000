package com.panorama.widgets.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.MemoryGalleryConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository

class MemoryGalleryWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(120.dp, 120.dp), DpSize(220.dp, 200.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.MEMORY_GALLERY, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            MemoryGalleryGlanceContent(state.memoryGallery, clickAction)
        }
    }
}

class MemoryGalleryWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MemoryGalleryWidget()
}

class NextMemoryPhotoAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).memoryGallery
        if (current.photos.size > 1) {
            repo.saveMemoryGallery(current.nextPhoto(), widgetId = appWidgetId, refresh = false, syncToCloud = false)
            MemoryGalleryWidget().update(context, glanceId)
        }
    }
}

@Composable
private fun MemoryGalleryGlanceContent(config: MemoryGalleryConfig, clickAction: Action) {
    val style = config.style
    val photo = config.activePhoto
    val bmp = if (photo != null) {
        WidgetBitmapHelper.decodePolaroidBitmap(photo.localImagePath, photo.imageBase64)
    } else null

    val paperColor = Color(0xFFFFFCF7)
    val inkColor = Color(0xFF2B211E)
    val mutedInk = Color(0xFF7D6B63)

    GlanceStyledContainer(style = style, enableRootClick = false) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(12.dp)
                .background(ColorProvider(paperColor))
                .clickable(clickAction)
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 10.dp)
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .cornerRadius(6.dp)
                        .background(ColorProvider(style.palette.surfaceVariantColor)),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            provider = ImageProvider(bmp),
                            contentDescription = photo?.caption ?: "Recuerdo",
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.fillMaxSize().cornerRadius(6.dp)
                        )
                    } else {
                        Text(
                            text = "📷 Toca para añadir foto",
                            style = TextStyle(color = ColorProvider(style.palette.onSurfaceColor), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        if (photo != null) {
                            Text(
                                text = photo.caption.ifBlank { config.title },
                                maxLines = 1,
                                style = TextStyle(color = ColorProvider(inkColor), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = photo.dateLabel.ifBlank { photo.authorName },
                                maxLines = 1,
                                style = TextStyle(color = ColorProvider(mutedInk), fontSize = 9.5.sp)
                            )
                        } else {
                            Text(
                                text = config.title,
                                maxLines = 1,
                                style = TextStyle(color = ColorProvider(inkColor), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Polaroid · Fecha",
                                maxLines = 1,
                                style = TextStyle(color = ColorProvider(mutedInk), fontSize = 9.5.sp)
                            )
                        }
                    }

                    if (config.photos.size > 1) {
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(999.dp)
                                .background(ColorProvider(style.palette.surfaceVariantColor))
                                .clickable(actionRunCallback<NextMemoryPhotoAction>())
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "›",
                                style = TextStyle(color = ColorProvider(style.palette.onSurfaceColor), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}
