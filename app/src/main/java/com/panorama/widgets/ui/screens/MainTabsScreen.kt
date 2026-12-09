package com.panorama.widgets.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.AllWidgetsState
import com.panorama.widgets.data.WidgetSizePreset
import com.panorama.widgets.data.WidgetStyleConfig
import com.panorama.widgets.data.WidgetType
import com.panorama.widgets.data.WidgetsRepository
import com.panorama.widgets.data.social.SocialUiState
import com.panorama.widgets.ui.components.CatalogPreviewPalette
import com.panorama.widgets.ui.components.LocalCatalogPreviewPalette
import com.panorama.widgets.ui.components.PanOramaWordmark
import com.panorama.widgets.ui.components.SakuraMark
import com.panorama.widgets.ui.components.WidgetPreviewByType
import kotlinx.coroutines.launch

private enum class MainTab(val title: String, val navLabel: String, val icon: ImageVector) {
    MY_WIDGETS("Mis widgets", "Mis widgets", Icons.Rounded.Widgets),
    CATALOG("Catálogo", "Catálogo", Icons.Rounded.GridView),
    SOCIAL("Amigos", "Amigos", Icons.Rounded.Group)
}

@Composable
fun MainTabsScreen(
    repository: WidgetsRepository,
    allState: AllWidgetsState,
    socialState: SocialUiState,
    onOpenConfig: (WidgetType, Int) -> Unit,
    onOpenHistory: (WidgetType, Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val tabs = MainTab.entries
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { tabs.size })
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    val currentTab = tabs[pagerState.currentPage]
    val pendingSocialCount = socialState.incomingFriendRequests.size + socialState.pendingWidgetInvites.size

    Scaffold(
        containerColor = colors.background,
        bottomBar = {
            NavigationBar(containerColor = colors.surface) {
                tabs.forEachIndexed { idx, tab ->
                    NavigationBarItem(
                        selected = pagerState.currentPage == idx,
                        onClick = { scope.launch { pagerState.animateScrollToPage(idx) } },
                        icon = {
                            if (tab == MainTab.SOCIAL && pendingSocialCount > 0) {
                                BadgedBox(badge = { Badge { Text(pendingSocialCount.toString()) } }) {
                                    Icon(tab.icon, contentDescription = tab.title)
                                }
                            } else {
                                Icon(tab.icon, contentDescription = tab.title)
                            }
                        },
                        label = {
                            Text(
                                tab.navLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            // Encabezado estético superior de PanOrama
            val isDark = colors.background.luminance() < 0.45f
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.padding(start = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SakuraMark(
                            accentColor = colors.primary,
                            isDark = isDark,
                            modifier = Modifier.size(22.dp)
                        )
                        PanOramaWordmark(
                            fontSize = 23.sp,
                            baseColor = colors.onBackground
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        shadowElevation = 2.dp
                    ) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Ajustes",
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(3.5.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                    )
                    Text(
                        text = currentTab.title,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onBackground
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { page ->
                when (tabs[page]) {
                    MainTab.MY_WIDGETS -> MyWidgetsTab(
                        repository = repository,
                        fallbackState = allState,
                        onOpenHistory = onOpenHistory,
                        onOpenConfig = onOpenConfig,
                        onGoToCatalog = { scope.launch { pagerState.animateScrollToPage(MainTab.CATALOG.ordinal) } }
                    )

                    MainTab.CATALOG -> CatalogGridTab(
                        onOpenConfig = { type -> onOpenConfig(type, 0) }
                    )

                    MainTab.SOCIAL -> SocialFriendsTab(
                        socialState = socialState,
                        repository = repository
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogGridTab(
    onOpenConfig: (WidgetType) -> Unit
) {
    val groupOnlyTypes = remember { WidgetType.entries.filter { it.isShareable && it.requiresGroup } }
    val flexTypes = remember { WidgetType.entries.filter { it.isShareable && !it.requiresGroup } }
    val personalTypes = remember { WidgetType.entries.filter { !it.isShareable } }
    val defaultState = remember { AllWidgetsState() }
    val colors = MaterialTheme.colorScheme
    val isDark = colors.background.luminance() < 0.45f
    val catalogPalette = remember(
        colors.primary,
        colors.primaryContainer,
        colors.surface,
        colors.surfaceVariant,
        colors.onSurface,
        colors.onSurfaceVariant,
        colors.onPrimary,
        isDark
    ) {
        val cardSurface = lerp(colors.surface, colors.primaryContainer, if (isDark) 0.30f else 0.48f)
        val innerVariant = lerp(colors.surfaceVariant, colors.primaryContainer, 0.55f)
        CatalogPreviewPalette(
            surfaceColor = cardSurface,
            surfaceVariantColor = innerVariant,
            accentColor = colors.primary,
            onSurfaceColor = colors.onSurface,
            mutedColor = colors.onSurfaceVariant,
            onAccentColor = colors.onPrimary
        )
    }

    fun styleFor(type: WidgetType): WidgetStyleConfig = when (type) {
        WidgetType.COUNTDOWN -> defaultState.countdown.style
        WidgetType.HABIT -> defaultState.habit.style
        WidgetType.WATER -> defaultState.water.style
        WidgetType.POMODORO -> defaultState.pomodoro.style
        WidgetType.TODO -> defaultState.todo.style
        WidgetType.DAY_SUMMARY -> defaultState.daySummary.style
        WidgetType.DEVICE_STATUS -> defaultState.deviceStatus.style
        WidgetType.MOOD_QUOTE -> defaultState.moodQuote.style
        WidgetType.SLEEP -> defaultState.sleep.style
        WidgetType.MEMORY_GALLERY -> defaultState.memoryGallery.style
        WidgetType.GROUP_MOOD -> defaultState.groupMood.style
        WidgetType.GROUP_NOTE -> defaultState.groupNote.style
        WidgetType.GROUP_LIST -> defaultState.groupList.style
        WidgetType.GROUP_GOAL -> defaultState.groupGoal.style
        WidgetType.GROUP_PING -> defaultState.groupPing.style
        WidgetType.GROUP_QUESTION -> defaultState.groupQuestion.style
    }

    CompositionLocalProvider(LocalCatalogPreviewPalette provides catalogPalette) {
    LazyVerticalGrid(
        modifier = Modifier.fillMaxSize(),
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(2) }) {
            Text(
                text = "En grupo (con amigos)",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.primary,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp)
            )
        }
        items(
            items = groupOnlyTypes,
            key = { it.id },
            span = { type ->
                val size = styleFor(type).sizePreset
                GridItemSpan(if (size == WidgetSizePreset.COMPACT_2X2) 1 else 2)
            }
        ) { type ->
            CatalogWidgetCard(
                type = type,
                defaultState = defaultState,
                isGroup = true,
                onClick = { onOpenConfig(type) }
            )
        }

        item(span = { GridItemSpan(2) }) {
            Text(
                text = "Personal o en grupo",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.primary,
                modifier = Modifier.padding(start = 2.dp, top = 6.dp)
            )
        }
        items(
            items = flexTypes,
            key = { it.id },
            span = { type ->
                val size = styleFor(type).sizePreset
                GridItemSpan(if (size == WidgetSizePreset.COMPACT_2X2) 1 else 2)
            }
        ) { type ->
            CatalogWidgetCard(
                type = type,
                defaultState = defaultState,
                isGroup = true,
                onClick = { onOpenConfig(type) }
            )
        }

        item(span = { GridItemSpan(2) }) {
            Text(
                text = "Personales (solo tuyos)",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp, top = 6.dp)
            )
        }
        items(
            items = personalTypes,
            key = { it.id },
            span = { type ->
                val size = styleFor(type).sizePreset
                GridItemSpan(if (size == WidgetSizePreset.COMPACT_2X2) 1 else 2)
            }
        ) { type ->
            CatalogWidgetCard(
                type = type,
                defaultState = defaultState,
                isGroup = false,
                onClick = { onOpenConfig(type) }
            )
        }
    }
    }
}

@Composable
private fun CatalogWidgetCard(
    type: WidgetType,
    defaultState: AllWidgetsState,
    isGroup: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface,
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WidgetPreviewByType(
                type = type,
                state = defaultState,
                compactPreview = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = type.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isGroup) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = "En grupo",
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.primaryContainer
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Configurar ${type.title}",
                        tint = colors.primary,
                        modifier = Modifier.padding(7.dp)
                    )
                }
            }
        }
    }
}
