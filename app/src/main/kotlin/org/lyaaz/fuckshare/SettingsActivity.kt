package org.lyaaz.fuckshare

import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalFocusManager
import androidx.core.content.edit
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import org.lyaaz.ui.PreferenceCategory
import org.lyaaz.ui.SettingsList
import org.lyaaz.ui.SettingsMessage
import org.lyaaz.ui.SettingsScaffold
import org.lyaaz.ui.SwitchPreferenceItem
import org.lyaaz.ui.TextFieldPreference
import org.lyaaz.ui.keyboardAsState
import org.lyaaz.ui.theme.AppTheme as Theme

private object XposedServiceHolder : XposedServiceHelper.OnServiceListener {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var registered = false

    var service by mutableStateOf<XposedService?>(null)
        private set

    fun ensureRegistered() {
        if (registered) return
        registered = true
        XposedServiceHelper.registerListener(this)
    }

    override fun onServiceBind(service: XposedService) {
        mainHandler.post { this.service = service }
    }

    override fun onServiceDied(service: XposedService) {
        mainHandler.post {
            if (this.service === service) {
                this.service = null
            }
        }
    }
}

class SettingsActivity : ComponentActivity() {
    private var currentUiMode: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        XposedServiceHolder.ensureRegistered()
        enableEdgeToEdge()
        currentUiMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        setContent {
            Theme {
                val service = XposedServiceHolder.service
                val prefs = remember(service) {
                    service?.let {
                        runCatching {
                            it.getRemotePreferences("${BuildConfig.APPLICATION_ID}_preferences")
                        }.getOrNull()
                    }
                }
                SettingsScaffold(stringResource(R.string.app_name)) {
                    if (prefs != null) {
                        val setting = remember(prefs) { Settings.getInstance(prefs) }
                        key(prefs) { SettingsScreen(prefs, setting) }
                    } else {
                        SettingsList {
                            item {
                                SettingsMessage(
                                    title = stringResource(R.string.service_unavailable),
                                    description = stringResource(R.string.service_unavailable_description)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newUiMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (newUiMode != currentUiMode) {
            recreate()
        }
    }
}

@Composable
fun SettingsScreen(prefs: SharedPreferences, settings: Settings) {
    val focusManager = LocalFocusManager.current
    val isKeyboardOpen by keyboardAsState()

    LaunchedEffect(isKeyboardOpen) {
        if (!isKeyboardOpen) {
            focusManager.clearFocus()
        }
    }

    SettingsList {
        item {
            HookCategory(settings, prefs)
        }
    }
}

@Composable
fun HookCategory(settings: Settings, prefs: SharedPreferences) {
    val focusManager = LocalFocusManager.current
    var enableHook by remember {
        mutableStateOf(
            settings.enableHook
        )
    }
    var excludePackages by remember {
        mutableStateOf(
            settings.excludePackages.joinToString(", ")
        )
    }
    var enableForceForwardHook by remember {
        mutableStateOf(
            settings.enableForceForwardHook
        )
    }
    var enableForcePickerHook by remember {
        mutableStateOf(
            settings.enableForcePickerHook
        )
    }
    var enableForceContentHook by remember {
        mutableStateOf(
            settings.enableForceContentHook
        )
    }
    var enableForceDocumentHook by remember {
        mutableStateOf(
            settings.enableForceDocumentHook
        )
    }
    PreferenceCategory(title = stringResource(R.string.title_hook)) {
        SwitchPreferenceItem(
            title = stringResource(R.string.title_enable_hook),
            summary = stringResource(R.string.desc_enable_hook),
            checked = enableHook,
            onCheckedChange = {
                enableHook = it
                prefs.edit { putBoolean(Settings.PREF_ENABLE_HOOK, it) }
            }
        )
        AnimatedVisibility(
            visible = enableHook
        ) {
            Column {
                TextFieldPreference(
                    title = stringResource(R.string.title_exclude_packages),
                    summary = stringResource(R.string.desc_exclude_packages),
                    value = excludePackages,
                    onValueChange = {
                        if (it.contains('\n')) {
                            focusManager.clearFocus()
                        }
                        // filter ascii chars
                        excludePackages = it
                            .filter { c -> c in ('a'..'z') + ('A'..'Z') + ('0'..'9') || c in " ,._:/*-+" }
                        prefs.edit { putString(Settings.PREF_EXCLUDE_PACKAGES, excludePackages) }
                    }
                )
                SwitchPreferenceItem(
                    title = stringResource(R.string.title_enable_force_forward_hook),
                    summary = stringResource(R.string.desc_enable_force_forward_hook),
                    checked = enableForceForwardHook,
                    enabled = enableHook,
                    onCheckedChange = {
                        enableForceForwardHook = it
                        prefs.edit { putBoolean(Settings.PREF_ENABLE_FORCE_FORWARD_HOOK, it) }
                    }
                )
                SwitchPreferenceItem(
                    title = stringResource(R.string.title_enable_force_picker_hook),
                    summary = stringResource(R.string.desc_enable_force_picker_hook),
                    checked = enableForcePickerHook,
                    enabled = enableHook,
                    onCheckedChange = {
                        enableForcePickerHook = it
                        prefs.edit { putBoolean(Settings.PREF_ENABLE_FORCE_PICKER_HOOK, it) }
                    }
                )
                SwitchPreferenceItem(
                    title = stringResource(R.string.title_enable_force_content_hook),
                    summary = stringResource(R.string.desc_enable_force_content_hook),
                    checked = enableForceContentHook,
                    enabled = enableHook,
                    onCheckedChange = {
                        enableForceContentHook = it
                        prefs.edit { putBoolean(Settings.PREF_ENABLE_FORCE_CONTENT_HOOK, it) }
                    }
                )
                SwitchPreferenceItem(
                    title = stringResource(R.string.title_enable_force_document_hook),
                    summary = stringResource(R.string.desc_enable_force_document_hook),
                    checked = enableForceDocumentHook,
                    enabled = enableHook,
                    onCheckedChange = {
                        enableForceDocumentHook = it
                        prefs.edit { putBoolean(Settings.PREF_ENABLE_FORCE_DOCUMENT_HOOK, it) }
                    }
                )
            }
        }

    }
}