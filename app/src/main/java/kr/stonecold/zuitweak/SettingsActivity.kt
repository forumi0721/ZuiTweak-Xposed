package kr.stonecold.zuitweak

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kr.stonecold.zuitweak.hooks.HookMenuCategory
import kr.stonecold.zuitweak.module.ZuiModuleViewModel
import kr.stonecold.zuitweak.ui.components.AppPageHeader
import kr.stonecold.zuitweak.ui.components.AppTabItem
import kr.stonecold.zuitweak.ui.components.SectionHeader
import kr.stonecold.zuitweak.ui.components.SettingSwitchCard
import kr.stonecold.zuitweak.ui.components.StatusBanner
import kr.stonecold.zuitweak.ui.components.StatusTone
import kr.stonecold.zuitweak.ui.components.SwipeableTabScaffold
import kr.stonecold.zuitweak.ui.theme.AppSpacing
import kr.stonecold.zuitweak.ui.theme.ZuiTweakTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.core.content.ContextCompat.getString
import kr.stonecold.zuitweak.common.*
import java.util.Locale

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        initializeLanguage(this)

        SharedPrefsUtil.init(this)

        setContent {
            ZuiTweakTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppContent(activity = this)
                }
            }
        }
    }


}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppContent(modifier: Modifier = Modifier, activity: Activity? = null) {
    val deviceModel = remember { Constants.deviceModel }
    var region by remember { mutableStateOf("") }
    var isModuleEnabled by remember { mutableStateOf(SharedPrefsUtil.isInitialized) }
    val context = LocalContext.current
    var categoryGroups by remember { mutableStateOf<List<HookCategoryGroup>>(emptyList()) }
    val isSupportedDevice = (deviceModel == "TB371FC" || deviceModel == "TB320FC")
    var expanded by remember { mutableStateOf(false) }
    var languageMenuExpanded by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener: (Boolean) -> Unit = { enabled ->
            isModuleEnabled = enabled
        }
        SharedPrefsUtil.onStatusChanged = listener
        isModuleEnabled = SharedPrefsUtil.isInitialized
        onDispose {
            if (SharedPrefsUtil.onStatusChanged === listener) {
                SharedPrefsUtil.onStatusChanged = null
            }
        }
    }

    LaunchedEffect(Unit) {
        region = Constants.deviceRegion
        categoryGroups = withContext(Dispatchers.IO) {
            HookOptions.getHookCategoryGroups(context)
        }
    }

    LaunchedEffect(categoryGroups, isSupportedDevice, isModuleEnabled) {
        if (isModuleEnabled) {
            SharedPrefsUtil.syncOptions(categoryGroups.flatMap { it.options }, isSupportedDevice)
        }
    }

    val commonLabel = stringResource(id = R.string.hook_menu_category_common)
    val regionDeviceLabel = when (region) {
        "PRC" -> stringResource(id = R.string.hook_menu_category_prc)
        "ROW" -> stringResource(id = R.string.hook_menu_category_row)
        else -> stringResource(id = R.string.hook_menu_category_device)
    }
    val unfuckZuiLabel = stringResource(id = R.string.hook_menu_category_unfuckzui)
    val tweaksLabel = stringResource(id = R.string.tweaks_tab)
    val dnsLabel = stringResource(R.string.dns_tab)
    val tabs = remember(commonLabel, regionDeviceLabel, unfuckZuiLabel, tweaksLabel, dnsLabel) {
        listOf(
            AppTabItem(id = "common", label = commonLabel),
            AppTabItem(id = "region_device", label = regionDeviceLabel),
            AppTabItem(id = "prc_settings", label = "PRC(설정)"),
            AppTabItem(id = "unfuckzui", label = unfuckZuiLabel),
            AppTabItem(id = "tweaks", label = tweaksLabel),
            AppTabItem(id = "dns", label = dnsLabel),
        )
    }

    val commonGroups = categoryGroups.filter { it.category == HookMenuCategory.COMMON }
    val regionDeviceGroups = categoryGroups.filter { group ->
        when (group.category) {
            HookMenuCategory.PRC -> region != "ROW"
            HookMenuCategory.ROW -> region != "PRC"
            HookMenuCategory.DEVICE, HookMenuCategory.DEVELOPMENT -> true
            else -> false
        }
    }
    val unfuckZuiGroups = categoryGroups.filter { it.category == HookMenuCategory.UNFUCKZUI }

    AppUpdateMenuDialog(
        visible = showUpdateDialog,
        onDismiss = { showUpdateDialog = false },
    )

    SwipeableTabScaffold(
        tabs = tabs,
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(id = R.string.app_title)) },
                actions = {
                    Box {
                        IconButton(onClick = { expanded = true }) {
                            Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            offset = DpOffset(x = (-8).dp, y = 0.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.settings_view)) },
                                onClick = {
                                    expanded = false
                                    val intent = Intent(context, SettingsViewActivity::class.java)
                                    context.startActivity(intent)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.language)) },
                                onClick = {
                                    expanded = false
                                    languageMenuExpanded = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("앱 업데이트") },
                                onClick = {
                                    expanded = false
                                    showUpdateDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(id = R.string.exit)) },
                                onClick = { activity?.finish() }
                            )
                        }
                        DropdownMenu(
                            expanded = languageMenuExpanded,
                            onDismissRequest = { languageMenuExpanded = false },
                            offset = DpOffset(x = (-8).dp, y = 0.dp)
                        ) {
                            DropdownMenuItem(
                                text = { Text(text = stringResource(id = R.string.korean)) },
                                onClick = {
                                    LanguageUtil.setLanguage("ko")
                                    updateLanguage(context, "ko")
                                    languageMenuExpanded = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(text = stringResource(id = R.string.english)) },
                                onClick = {
                                    LanguageUtil.setLanguage("en")
                                    updateLanguage(context, "en")
                                    languageMenuExpanded = false
                                }
                            )
                        }
                    }
                },
            )
        },
    ) { pageIndex, padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(
                horizontal = AppSpacing.ScreenHorizontal,
                vertical = AppSpacing.ScreenVertical,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing),
        ) {
            when (pageIndex) {
                0 -> {
                    item {
                        AppPageHeader(
                            title = stringResource(id = R.string.app_title),
                            subtitle = stringResource(id = R.string.device_info_description),
                        )
                    }
                    item {
                        val statusText = buildString {
                            append("${stringResource(id = R.string.device_model)} $deviceModel")
                            append(" · ")
                            append("${stringResource(id = R.string.region)} ${region.ifBlank { "-" }}")
                            append("\n")
                            append("${stringResource(id = R.string.module_status)} ")
                            append(
                                if (isModuleEnabled) stringResource(id = R.string.enabled)
                                else stringResource(id = R.string.disabled)
                            )
                            if (!isSupportedDevice) {
                                append("\n")
                                append(stringResource(id = R.string.unsupported_device))
                            }
                        }
                        StatusBanner(
                            message = statusText,
                            tone = when {
                                !isSupportedDevice || !isModuleEnabled -> StatusTone.Warning
                                region == "UNKNOWN" -> StatusTone.Warning
                                else -> StatusTone.Success
                            },
                        )
                    }
                    item {
                        StatusBanner(
                            message = "${stringResource(id = R.string.feature_not_guaranteed)}\n${stringResource(id = R.string.imported_settings)}",
                            tone = StatusTone.Neutral,
                        )
                    }
                    commonGroups.forEach { group ->
                        item(key = "header_${group.category.name}") {
                            SectionHeader(title = group.title)
                        }
                        items(group.options, key = { it.key }) { option ->
                            OptionItem(
                                context = context,
                                option = option.copy(isEnabledOption = isSupportedDevice && option.isEnabledOption),
                            )
                        }
                    }
                    item {
                        ConfigSection(context = context)
                    }
                }
                1 -> {
                    item {
                        AppPageHeader(
                            title = regionDeviceLabel,
                            subtitle = "${stringResource(id = R.string.device_model)} $deviceModel · ${stringResource(id = R.string.region)} ${region.ifBlank { "-" }}",
                        )
                    }
                    regionDeviceGroups.forEach { group ->
                        item(key = "header_${group.category.name}") {
                            SectionHeader(title = group.title)
                        }
                        items(group.options, key = { it.key }) { option ->
                            OptionItem(
                                context = context,
                                option = option.copy(isEnabledOption = isSupportedDevice && option.isEnabledOption),
                            )
                        }
                    }
                }
                2 -> { item { ZuiModuleSettings() } }
                3 -> {
                    item {
                        AppPageHeader(
                            title = unfuckZuiLabel,
                        )
                    }
                    unfuckZuiGroups.forEach { group ->
                        items(group.options, key = { it.key }) { option ->
                            OptionItem(
                                context = context,
                                option = option.copy(isEnabledOption = isSupportedDevice && option.isEnabledOption),
                            )
                        }
                    }
                }
                4 -> {
                    item { AppPageHeader(title = tweaksLabel) }
                    item { LauncherRefreshCard() }
                }
                else -> {
                    item { AppPageHeader(title = dnsLabel) }
                    item { DnsSettingsCard() }
                }
            }
        }
    }
}

@Composable
private fun ZuiModuleSettings(model: ZuiModuleViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) model.refresh() }
        lifecycle.addObserver(observer)
        model.refresh()
        onDispose { lifecycle.removeObserver(observer) }
    }
    val options = state.options
    val enabled = state.root && !state.busy && model.supported
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppPageHeader(title = "PRC(설정)", subtitle = "${model.model} · ${model.region} · ZUI ${model.major}")
        StatusBanner(message = if (state.root) "루트 권한: 허용" else if (state.busy) "루트 권한 확인 중" else "루트 권한을 사용할 수 없습니다.", tone = if (state.root) StatusTone.Success else StatusTone.Warning)
        StatusBanner(message = state.status, tone = if (state.root) StatusTone.Info else StatusTone.Warning)
        state.update?.let { Text(it) }
        if (!model.supported) Text("이 기기 또는 ZUI 버전은 지원하지 않습니다.")
        SettingSwitchCard(title = "ZUI 한국어 패치", description = "한국어 RRO와 로케일을 적용합니다.", checked = options.korean, enabled = enabled && model.model == "TB371FC" && model.region == "PRC" && model.major == 16, onCheckedChange = { model.setOptions(options.copy(korean = it)) })
        SettingSwitchCard(title = "홍보 콘텐츠 차단", checked = options.promotions, enabled = enabled, onCheckedChange = { model.setOptions(options.copy(promotions = it)) })
        SettingSwitchCard(title = "Google Play 활성화", checked = options.google, enabled = enabled && model.region != "ROW", onCheckedChange = { model.setOptions(options.copy(google = it)) })
        SettingSwitchCard(title = "ZUI 앱 정리", checked = options.debloat, enabled = enabled, onCheckedChange = { model.setOptions(options.copy(debloat = it)) })
        SettingSwitchCard(title = "키보드 매핑", checked = options.keyboard, enabled = enabled && model.model == "TB371FC", onCheckedChange = { model.setOptions(options.copy(keyboard = it)) })
        SettingSwitchCard(title = "펜 서비스 활성화", checked = options.pen, enabled = enabled && model.region != "ROW", onCheckedChange = { model.setOptions(options.copy(pen = it)) })
        SettingSwitchCard(title = "GPS 기능 노출", checked = options.gps, enabled = enabled, onCheckedChange = { model.setOptions(options.copy(gps = it)) })
        state.message?.let { Text(it) }
        if (state.legacyActive) androidx.compose.material3.TextButton(onClick = model::migrate, enabled = enabled) { Text("StoneColdConf 설정 이전") }
        Text("설정 변경 후 모듈을 설치하거나 다시 설치하고 재부팅하세요.")
        androidx.compose.material3.TextButton(onClick = model::install, enabled = enabled) { Text("설치 / 재설치") }
        androidx.compose.material3.TextButton(onClick = model::remove, enabled = state.root && !state.busy) { Text("모듈 삭제") }
        androidx.compose.material3.TextButton(onClick = model::refresh, enabled = !state.busy) { Text("상태 새로고침") }
    }
}

@Composable
private fun DnsSettingsCard(model: DnsSettingsViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.refresh()
        }
        lifecycle.addObserver(observer)
        model.refresh()
        onDispose { lifecycle.removeObserver(observer) }
    }
    SettingSwitchCard(
        title = stringResource(R.string.dns_title),
        description = stringResource(R.string.dns_description),
        supportingText = state.value?.let { stringResource(R.string.dns_current, it) },
        errorText = if (state.error) stringResource(R.string.dns_error) else null,
        checked = state.value == DnsSettingsViewModel.TARGET,
        enabled = state.value != null && !state.busy,
        onCheckedChange = model::setEnabled,
        footer = { TextButton(onClick = model::refresh, enabled = !state.busy) { Text(stringResource(R.string.dns_refresh)) } },
    )
}

@Composable
private fun LauncherRefreshCard(model: LauncherRefreshViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.launcher_refresh_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.launcher_refresh_description), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = model::refresh, enabled = state !is LauncherRefreshState.Running) {
                Text(stringResource(if (state is LauncherRefreshState.Running) R.string.launcher_refresh_running else R.string.launcher_refresh_button))
            }
            when (val current = state) {
                LauncherRefreshState.Idle, LauncherRefreshState.Running -> Unit
                LauncherRefreshState.Success -> Text(stringResource(R.string.launcher_refresh_success))
                is LauncherRefreshState.Error -> Text(stringResource(R.string.launcher_refresh_error, current.message), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun ConfigSection(context: Context) {
    var isIconHidden by remember { mutableStateOf(isLauncherIconHidden(context)) }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)) {
        SectionHeader(title = stringResource(id = R.string.settings))
        SettingSwitchCard(
            title = stringResource(id = R.string.hide_launcher_icon),
            description = stringResource(id = R.string.hide_icon_description),
            checked = isIconHidden,
            onCheckedChange = {
                isIconHidden = it
                setLauncherIconHidden(context, it)
                Toast.makeText(context, getString(context, R.string.settings_changed), Toast.LENGTH_LONG).show()
            },
        )
    }
}

@Composable
fun NoticeSection() {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)) {
        SectionHeader(title = stringResource(id = R.string.notice))
        StatusBanner(
            message = "${stringResource(id = R.string.feature_not_guaranteed)}\n${stringResource(id = R.string.imported_settings)}",
            tone = StatusTone.Neutral,
        )
    }
}

fun initializeLanguage(context: Context) {
    val savedLanguage = LanguageUtil.getLanguage()
    var language = savedLanguage
    val defaultLocale = Locale.getDefault().language

    if (language.isNullOrEmpty()) {
        language = if (defaultLocale == "ko") "ko" else "en"
    }

    if (defaultLocale != language) {
        val locale = Locale.forLanguageTag(language.replace('_', '-'))
        Locale.setDefault(locale)
        val config = context.resources.configuration
        config.setLocale(locale)
        context.createConfigurationContext(config)
        ZuiTweakApplication.appContext.createConfigurationContext(config)

        @Suppress("DEPRECATION")
        context.resources.updateConfiguration(config, context.resources.displayMetrics)
        @Suppress("DEPRECATION")
        ZuiTweakApplication.appContext.resources.updateConfiguration(config, context.resources.displayMetrics)

        HookManager.registerHooks()
    }
}

fun updateLanguage(context: Context, language: String) {
    val locale = Locale.forLanguageTag(language.replace('_', '-'))
    Locale.setDefault(locale)
    val config = context.resources.configuration
    config.setLocale(locale)
    context.createConfigurationContext(config)

    val refreshIntent = Intent(context, SettingsActivity::class.java)
    refreshIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    context.startActivity(refreshIntent)
}

fun isLauncherIconHidden(context: Context): Boolean {
    val componentName = ComponentName(context, MainActivity::class.java)
    val pm = context.packageManager
    val componentEnabledSetting = pm.getComponentEnabledSetting(componentName)
    return componentEnabledSetting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
}

fun setLauncherIconHidden(context: Context, hidden: Boolean) {
    val componentName = ComponentName(context, MainActivity::class.java)
    val pm = context.packageManager
    pm.setComponentEnabledSetting(
        componentName,
        if (hidden) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
        PackageManager.DONT_KILL_APP
    )
}

@Composable
fun CategorySection(category: String, options: List<HookOption>, context: Context) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing)) {
        SectionHeader(title = category)
        options.forEach { option ->
            OptionItem(context = context, option = option)
        }
    }
}

@Composable
fun OptionItem(context: Context, option: HookOption, modifier: Modifier = Modifier) {
    var isChecked by remember(option.key, option.isEnabledOption) {
        mutableStateOf(SharedPrefsUtil.isInitialized && SharedPrefsUtil.getOptionValue(option.key, option.defaultEnabled))
    }
    val isEnabled = remember(option.key, option.isEnabledOption) {
        SharedPrefsUtil.isInitialized && option.isEnabledOption
    }

    SettingSwitchCard(
        title = option.title,
        description = option.description,
        supportingText = option.targetText.takeIf { it.isNotBlank() },
        errorText = if (!isEnabled && option.unavailableReason != null) option.unavailableReason else null,
        checked = isChecked,
        enabled = isEnabled,
        modifier = modifier,
        onCheckedChange = {
            isChecked = it
            if (SharedPrefsUtil.isInitialized) {
                SharedPrefsUtil.setOptionValue(option.key, isChecked)
            } else {
                Toast.makeText(context, getString(context, R.string.settings_changed), Toast.LENGTH_LONG).show()
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
fun DefaultPreview() {
    ZuiTweakTheme {
        AppContent()
    }
}
