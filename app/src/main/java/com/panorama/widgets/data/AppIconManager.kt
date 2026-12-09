package com.panorama.widgets.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/**
 * Cambia el activity-alias activo del lanzador para sincronizar (opcionalmente)
 * el ícono de la app con el tema claro/oscuro y el color principal seleccionado.
 */
object AppIconManager {

    private const val DEFAULT_ALIAS = "com.panorama.widgets.LauncherDefault"

    private val PRESET_SUFFIXES = listOf(
        "lavender" to "Lavender",
        "sakura" to "Sakura",
        "bakery" to "Bakery",
        "crimson" to "Crimson",
        "amber" to "Amber",
        "ocean" to "Ocean",
        "sage" to "Sage",
        "teal" to "Teal"
    )

    private val ALL_ALIASES: List<String> = buildList {
        add(DEFAULT_ALIAS)
        PRESET_SUFFIXES.forEach { (_, suffix) ->
            add("com.panorama.widgets.LauncherLight$suffix")
            add("com.panorama.widgets.LauncherDark$suffix")
        }
    }

    fun targetAliasName(context: Context, settings: AppSettings): String {
        if (!settings.syncLauncherIconWithTheme) return DEFAULT_ALIAS

        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = settings.themeMode.resolvedIsDark(systemDark)
        val accentId = if (settings.accentPreset == AppAccentPreset.SYSTEM) {
            AppAccentPreset.LAVENDER.id
        } else {
            settings.accentPreset.id
        }
        val suffix = PRESET_SUFFIXES.firstOrNull { it.first == accentId }?.second ?: "Lavender"
        val modePrefix = if (isDark) "Dark" else "Light"
        return "com.panorama.widgets.Launcher$modePrefix$suffix"
    }

    fun syncIcon(context: Context, settings: AppSettings) {
        val pm = context.packageManager
        val pkg = context.packageName
        val target = targetAliasName(context, settings)

        val targetComponent = ComponentName(pkg, target)
        val alreadyTargetEnabled = runCatching {
            val state = pm.getComponentEnabledSetting(targetComponent)
            state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (target == DEFAULT_ALIAS && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        }.getOrDefault(false)

        val othersDisabled = ALL_ALIASES.all { alias ->
            if (alias == target) {
                true
            } else {
                val state = runCatching {
                    pm.getComponentEnabledSetting(ComponentName(pkg, alias))
                }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
                state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                    (alias != DEFAULT_ALIAS && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            }
        }

        if (alreadyTargetEnabled && othersDisabled) return

        // Activar primero el nuevo alias para no dejar el lanzador sin entrada activa
        runCatching {
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }

        ALL_ALIASES.forEach { alias ->
            if (alias != target) {
                runCatching {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, alias),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
        }
    }
}
