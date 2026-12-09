package com.panorama.widgets.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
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
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.panorama.widgets.data.GroupPingConfig
import com.panorama.widgets.data.PingEffectType
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.social.FirebaseSocialManager

private val PING_TO_UID = ActionParameters.Key<String>("ping_to_uid")
private val PING_TO_NAME = ActionParameters.Key<String>("ping_to_name")

class GroupPingWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(240.dp, 85.dp), DpSize(240.dp, 150.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(0)
        val initial = repo.getSnapshot(appWidgetId)
        val clickAction = openWidgetHistoryAction(context, WidgetType.GROUP_PING, appWidgetId)
        provideContent {
            val state by repo.stateFlowForWidget(appWidgetId).collectAsState(initial = initial)
            GroupPingGlanceContent(state.groupPing, clickAction)
        }
    }
}

class GroupPingWidgetReceiver : BasePanoramaWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GroupPingWidget()
}

class SendGroupPingAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val toUid = parameters[PING_TO_UID] ?: return
        val toName = parameters[PING_TO_NAME] ?: "Amigo"
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        WidgetsRepository(context).sendGroupPing(appWidgetId, toUid, toName)
        GroupPingWidget().update(context, glanceId)
    }
}

class CyclePingEffectAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val repo = WidgetsRepository(context)
        val appWidgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(glanceId) }.getOrDefault(0)
        val current = repo.getSnapshot(appWidgetId).groupPing
        val effects = PingEffectType.entries
        val curIdx = effects.indexOfFirst { it.id == current.selectedEffectId }.coerceAtLeast(0)
        val next = effects[(curIdx + 1) % effects.size]
        repo.saveGroupPing(current.copy(selectedEffectId = next.id), widgetId = appWidgetId, refresh = false, syncToCloud = false)
        GroupPingWidget().update(context, glanceId)
    }
}

@Composable
private fun GroupPingGlanceContent(config: GroupPingConfig, clickAction: Action) {
    val style = config.style
    val textColor = style.effectiveTextColor()
    val mutedColor = style.effectiveMutedColor()
    val accentColor = style.effectiveAccentColor()
    val myUid = FirebaseSocialManager.currentUid().orEmpty()
    val activeEffect = PingEffectType.fromId(config.selectedEffectId)

    val incoming = config.events.firstOrNull { it.toUid == myUid && it.fromUid != myUid }
        ?: config.events.firstOrNull()
    val friends = config.memberNames.entries
        .filter { it.key != myUid }
        .take(4)

    GlanceStyledContainer(style = style, enableRootClick = false) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val bannerText = if (incoming != null) {
                    val eff = PingEffectType.fromId(incoming.effectId)
                    "${eff.emoji} ${incoming.fromName.substringBefore(" ")} → ${incoming.toName.substringBefore(" ")}"
                } else {
                    "Toca una cara para enviar"
                }
                Text(
                    text = bannerText,
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight().clickable(clickAction),
                    style = TextStyle(color = ColorProvider(textColor), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(999.dp)
                        .background(ColorProvider(accentColor))
                        .clickable(actionRunCallback<CyclePingEffectAction>())
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${activeEffect.emoji} ${activeEffect.label}",
                        style = TextStyle(color = ColorProvider(style.palette.onAccentColor), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            if (friends.isEmpty()) {
                Box(
                    modifier = GlanceModifier.fillMaxSize().clickable(clickAction),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Invita amigos para mandar toques ${activeEffect.emoji}",
                        style = TextStyle(color = ColorProvider(mutedColor), fontSize = 11.sp)
                    )
                }
            } else {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    friends.forEach { (uid, name) ->
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .clickable(
                                    actionRunCallback<SendGroupPingAction>(
                                        actionParametersOf(PING_TO_UID to uid, PING_TO_NAME to name)
                                    )
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .size(34.dp)
                                    .cornerRadius(999.dp)
                                    .background(ColorProvider(style.palette.surfaceVariantColor)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = (name.firstOrNull() ?: 'A').uppercase(),
                                    style = TextStyle(color = ColorProvider(accentColor), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                            Text(
                                text = name.substringBefore(" "),
                                maxLines = 1,
                                style = TextStyle(color = ColorProvider(mutedColor), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}
