package io.github.rushiranpise.spenmod

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import io.github.rushiranpise.spenmod.settings.DynamicRule
import io.github.rushiranpise.spenmod.settings.Gesture
import io.github.rushiranpise.spenmod.settings.SpenAction
import io.github.rushiranpise.spenmod.settings.SpenSettings
import io.github.rushiranpise.spenmod.ui.SpenModTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SpenModTheme {
                SpenModScreen()
            }
        }
    }
}

@Composable
private fun SpenModScreen() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(SpenSettings.isEnabled(context)) }
    var toastFeedback by remember { mutableStateOf(SpenSettings.toastFeedback(context)) }
    var actions by remember {
        mutableStateOf(Gesture.entries.associateWith { SpenSettings.action(context, it) })
    }
    var packages by remember {
        mutableStateOf(Gesture.entries.associateWith { SpenSettings.packageName(context, it) })
    }
    var urls by remember {
        mutableStateOf(Gesture.entries.associateWith { SpenSettings.url(context, it) })
    }
    var pickerGesture by remember { mutableStateOf<Gesture?>(null) }
    var appPickerGesture by remember { mutableStateOf<Gesture?>(null) }
    var pendingAction by remember { mutableStateOf<SpenAction?>(null) }
    var urlGesture by remember { mutableStateOf<Gesture?>(null) }
    var dynamicFallback by remember { mutableStateOf(SpenSettings.dynamicFallback(context)) }
    var dynamicCamera by remember { mutableStateOf(SpenSettings.dynamicCameraPackage(context)) }
    var dynamicRules by remember { mutableStateOf(SpenSettings.dynamicRules(context)) }
    var dynamicFallbackPicker by remember { mutableStateOf(false) }
    var dynamicCameraPicker by remember { mutableStateOf(false) }
    var ruleAppPicker by remember { mutableStateOf(false) }
    var ruleEditor by remember { mutableStateOf<String?>(null) }
    var ruleActionTarget by remember { mutableStateOf<Pair<String, Gesture>?>(null) }
    var cameraGranted by remember {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> cameraGranted = granted }

    val versionName = remember {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }
    val stockSingle = remember {
        val button = readStockInt(context, "system", "air_button_onoff")
        val withPen = readStockInt(context, "system", "air_cmd_with_pen_button")
        when {
            button == 1 && withPen == 1 -> 1
            button == 0 || withPen == 0 -> 0
            else -> -1
        }
    }
    val stockDouble = remember {
        readStockInt(context, "global", "pen_custom_double_tap_action_enabled")
    }
    val stockDoubleShortcut = remember {
        readStockString(context, "global", "pen_custom_double_tap_action_shortcut")
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(24.dp))
            Header(versionName)

            Spacer(Modifier.height(18.dp))
            StatusCard(
                stockSingle = stockSingle,
                stockDouble = stockDouble,
                stockDoubleShortcut = stockDoubleShortcut,
                cameraGranted = cameraGranted,
                onGrantCamera = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            )

            Spacer(Modifier.height(16.dp))
            MasterCard(
                enabled = enabled,
                toastFeedback = toastFeedback,
                onEnabledChange = {
                    enabled = it
                    SpenSettings.setEnabled(context, it)
                },
                onToastChange = {
                    toastFeedback = it
                    SpenSettings.setToastFeedback(context, it)
                },
            )

            Spacer(Modifier.height(16.dp))
            Gesture.entries.forEach { gesture ->
                GestureCard(
                    gesture = gesture,
                    action = actions.getValue(gesture),
                    packageName = packages.getValue(gesture),
                    url = urls.getValue(gesture),
                    cameraGranted = cameraGranted,
                    onPickAction = { pickerGesture = gesture },
                    onPickApp = {
                        pendingAction = actions.getValue(gesture)
                        appPickerGesture = gesture
                    },
                    onEditUrl = { urlGesture = gesture },
                    onGrantCamera = {
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                )
                Spacer(Modifier.height(14.dp))
            }

            if (actions.values.any { it == SpenAction.DYNAMIC }) {
                DynamicCard(
                    fallback = dynamicFallback,
                    cameraPackage = dynamicCamera,
                    rules = dynamicRules,
                    onPickFallback = { dynamicFallbackPicker = true },
                    onPickCamera = { dynamicCameraPicker = true },
                    onAddRule = { ruleAppPicker = true },
                    onEditRule = { ruleEditor = it },
                    onRemoveRule = { packageName ->
                        SpenSettings.removeDynamicRule(context, packageName)
                        dynamicRules = SpenSettings.dynamicRules(context)
                    },
                )
                Spacer(Modifier.height(16.dp))
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    pickerGesture?.let { gesture ->
        ActionPickerDialog(
            title = "${gesture.title} action",
            selected = actions.getValue(gesture),
            actions = SpenAction.entries.filter {
                gesture.supportsStock || it != SpenAction.STOCK
            },
            onSelect = { action ->
                SpenSettings.setAction(context, gesture, action)
                actions = actions + (gesture to action)
                pickerGesture = null
                when {
                    action.needsPackage -> {
                        pendingAction = action
                        appPickerGesture = gesture
                    }

                    action.needsUrl -> urlGesture = gesture
                }
            },
            onDismiss = { pickerGesture = null },
        )
    }

    appPickerGesture?.let { gesture ->
        AppPickerDialog(
            onSelect = { app ->
                val action = pendingAction ?: SpenAction.LAUNCH_APP
                SpenSettings.setAction(context, gesture, action)
                SpenSettings.setPackageName(context, gesture, app.packageName)
                actions = actions + (gesture to action)
                packages = packages + (gesture to app.packageName)
                appPickerGesture = null
                pendingAction = null
            },
            onDismiss = {
                appPickerGesture = null
                pendingAction = null
            },
        )
    }

    urlGesture?.let { gesture ->
        UrlDialog(
            initial = urls.getValue(gesture),
            onSave = { url ->
                SpenSettings.setAction(context, gesture, SpenAction.OPEN_URL)
                SpenSettings.setUrl(context, gesture, url)
                actions = actions + (gesture to SpenAction.OPEN_URL)
                urls = urls + (gesture to url)
                urlGesture = null
            },
            onDismiss = { urlGesture = null },
        )
    }

    if (dynamicFallbackPicker) {
        ActionPickerDialog(
            title = "Dynamic fallback",
            selected = dynamicFallback,
            actions = SpenAction.entries.filter { it != SpenAction.DYNAMIC },
            onSelect = { action ->
                SpenSettings.setDynamicFallback(context, action)
                dynamicFallback = SpenSettings.dynamicFallback(context)
                dynamicFallbackPicker = false
            },
            onDismiss = { dynamicFallbackPicker = false },
        )
    }

    if (dynamicCameraPicker) {
        AppPickerDialog(
            onSelect = { app ->
                SpenSettings.setDynamicCameraPackage(context, app.packageName)
                dynamicCamera = app.packageName
                dynamicCameraPicker = false
            },
            onDismiss = { dynamicCameraPicker = false },
        )
    }

    if (ruleAppPicker) {
        AppPickerDialog(
            onSelect = { app ->
                ruleAppPicker = false
                ruleEditor = app.packageName
            },
            onDismiss = { ruleAppPicker = false },
        )
    }

    ruleEditor?.let { packageName ->
        RuleEditorDialog(
            packageName = packageName,
            rule = dynamicRules.firstOrNull { it.packageName == packageName },
            onPick = { gesture -> ruleActionTarget = packageName to gesture },
            onRemove = {
                SpenSettings.removeDynamicRule(context, packageName)
                dynamicRules = SpenSettings.dynamicRules(context)
                ruleEditor = null
            },
            onDismiss = { ruleEditor = null },
        )
    }

    ruleActionTarget?.let { (packageName, gesture) ->
        val current = dynamicRules.firstOrNull { it.packageName == packageName }
        val label = appLabel(context, packageName).ifBlank { packageName }
        ActionPickerDialog(
            title = "${gesture.title} in $label",
            selected = current?.action(gesture),
            actions = SpenAction.entries.filter {
                it != SpenAction.DYNAMIC &&
                    !it.needsPackage &&
                    !it.needsUrl &&
                    (gesture.supportsStock || it != SpenAction.STOCK)
            },
            onUseGlobal = {
                SpenSettings.clearDynamicRuleAction(context, packageName, gesture)
                dynamicRules = SpenSettings.dynamicRules(context)
                ruleActionTarget = null
            },
            onSelect = { action ->
                SpenSettings.setDynamicRuleAction(context, packageName, gesture, action)
                dynamicRules = SpenSettings.dynamicRules(context)
                ruleActionTarget = null
            },
            onDismiss = { ruleActionTarget = null },
        )
    }
}

@Composable
private fun Header(versionName: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "S PEN MOD",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "v$versionName",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MasterCard(
    enabled: Boolean,
    toastFeedback: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onToastChange: (Boolean) -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = "Remapping",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            SettingSwitch(
                title = "Enable remapping",
                subtitle = "When off, every gesture is handled by Samsung.",
                checked = enabled,
                onCheckedChange = onEnabledChange,
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
            )
            SettingSwitch(
                title = "Toast feedback",
                subtitle = "Show a short message when an action runs or fails.",
                checked = toastFeedback,
                onCheckedChange = onToastChange,
            )
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GestureCard(
    gesture: Gesture,
    action: SpenAction,
    packageName: String,
    url: String,
    cameraGranted: Boolean,
    onPickAction: () -> Unit,
    onPickApp: () -> Unit,
    onEditUrl: () -> Unit,
    onGrantCamera: () -> Unit,
) {
    val context = LocalContext.current
    val selectedAppLabel = remember(packageName) { appLabel(context, packageName) }

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = gesture.title,
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = gesture.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (gesture.pressCount != null && gesture.pressCount > 1) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "While a multi-press action is configured, a single press waits " +
                        "about 0.7 s to see whether more presses follow.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(16.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickAction),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "ACTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = displayAction(action, gesture),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (action.needsPackage) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (packageName.isBlank()) "No app selected" else selectedAppLabel,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (packageName.isNotBlank()) {
                    Text(
                        text = packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onPickApp) {
                    Text(if (packageName.isBlank()) "Choose app" else "Change app")
                }
            }

            if (action.needsUrl) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (url.isBlank()) "No link set" else url,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = onEditUrl) {
                    Text(if (url.isBlank()) "Set link" else "Edit link")
                }
            }

            if (action == SpenAction.TORCH && !cameraGranted) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Camera permission is needed for flashlight control.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onGrantCamera) {
                    Text("Grant Camera permission")
                }
            }

        }
    }
}

@Composable
private fun DynamicCard(
    fallback: SpenAction,
    cameraPackage: String,
    rules: List<DynamicRule>,
    onPickFallback: () -> Unit,
    onPickCamera: () -> Unit,
    onAddRule: () -> Unit,
    onEditRule: (String) -> Unit,
    onRemoveRule: (String) -> Unit,
) {
    val context = LocalContext.current
    val cameraLabel = remember(cameraPackage) {
        appLabel(context, cameraPackage).ifBlank { cameraPackage }
    }

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = "Dynamic action",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "At press time the module checks, in order: an app rule for this gesture, " +
                    "the camera in the foreground, media that is actually playing, then the " +
                    "fallback.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(10.dp))
            DynamicValueRow(
                label = "CAMERA APP",
                value = cameraLabel,
                onChange = onPickCamera,
            )
            DynamicValueRow(
                label = "FALLBACK",
                value = fallbackLabel(fallback),
                onChange = onPickFallback,
            )

            if (rules.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                )
                rules.forEach { rule ->
                    val label = remember(rule.packageName) {
                        appLabel(context, rule.packageName).ifBlank { rule.packageName }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditRule(rule.packageName) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(rule.packageName)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onRemoveRule(rule.packageName) }) {
                            Text("Remove")
                        }
                    }
                }
            }

            TextButton(onClick = onAddRule) {
                Text("Add app rule")
            }
        }
    }
}

@Composable
private fun DynamicValueRow(
    label: String,
    value: String,
    onChange: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        TextButton(onClick = onChange) {
            Text("Change")
        }
    }
}

@Composable
private fun RuleEditorDialog(
    packageName: String,
    rule: DynamicRule?,
    onPick: (Gesture) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val label = remember(packageName) {
        appLabel(context, packageName).ifBlank { packageName }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(packageName, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Choose an action for each gesture in this app. A gesture left on " +
                        "\"Global action\" keeps whatever the main screen says.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Gesture.entries.forEachIndexed { index, gesture ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                    }
                    RuleGestureRow(
                        gesture = gesture,
                        action = rule?.action(gesture),
                        onChange = { onPick(gesture) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
        dismissButton = {
            TextButton(onClick = onRemove) {
                Text("Remove")
            }
        },
    )
}

@Composable
private fun RuleGestureRow(
    gesture: Gesture,
    action: SpenAction?,
    onChange: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onChange)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = gesture.title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
            )
            Text(
                text = action?.label ?: "Global action",
                style = MaterialTheme.typography.bodyLarge,
                color = if (action == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        Text(
            text = "Change",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun AppIcon(packageName: String, size: androidx.compose.ui.unit.Dp = 36.dp) {
    val context = LocalContext.current
    val bitmap = remember(packageName) { appIconBitmap(context, packageName) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.size(size),
        )
    } else {
        Spacer(Modifier.size(size))
    }
}

@Composable
private fun StatusCard(
    stockSingle: Int,
    stockDouble: Int,
    stockDoubleShortcut: String,
    cameraGranted: Boolean,
    onGrantCamera: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = "Status",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            StatusRow(
                label = "LSPosed scope",
                value = "AirCommand",
                color = MaterialTheme.colorScheme.primary,
            )
            StatusRow(
                label = "Single-press path",
                value = statusText(stockSingle),
                color = statusColor(stockSingle),
            )
            StatusRow(
                label = "Double-tap path",
                value = statusText(stockDouble),
                color = statusColor(stockDouble),
            )
            StatusRow(
                label = "Stock double-tap shortcut",
                value = if (stockDoubleShortcut.isBlank()) "Missing" else "Configured",
                color = if (stockDoubleShortcut.isBlank()) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            StatusRow(
                label = "Camera permission",
                value = if (cameraGranted) "Granted" else "Not granted",
                color = if (cameraGranted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )

            if (stockSingle == 0) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Samsung's Air command pen-button toggle is off. Turn on " +
                        "Settings > Advanced features > S Pen > Air command. Without it the " +
                        "framework never starts AirCommand, so this module cannot run.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (stockDouble == 0 || stockDoubleShortcut.isBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Samsung's hold + double-tap shortcut is off or has no shortcut. " +
                        "Turn it on in S Pen settings and pick any shortcut; the module replaces " +
                        "that shortcut's action.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (!cameraGranted) {
                Spacer(Modifier.height(6.dp))
                Button(onClick = onGrantCamera) {
                    Text("Grant Camera permission")
                }
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
private fun ActionPickerDialog(
    title: String,
    selected: SpenAction?,
    actions: List<SpenAction>,
    onSelect: (SpenAction) -> Unit,
    onDismiss: () -> Unit,
    onUseGlobal: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                if (selected != null && onUseGlobal != null) {
                    item(key = "use_global") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUseGlobal() }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(
                                text = "Use global action",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Remove this app override and follow the main screen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                    }
                }
                items(actions, key = { it.id }) { action ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(action) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (action == selected) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                            )
                            Text(
                                text = action.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (action == selected) {
                            Text(
                                text = "✓",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun AppPickerDialog(
    onSelect: (AppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
        loading = false
    }

    val filtered = remember(apps, query) {
        if (query.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose app") },
        text = {
            Column(Modifier.heightIn(max = 480.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                when {
                    loading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }

                    filtered.isEmpty() -> Text(
                        text = "No launchable apps found",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    else -> LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(filtered, key = { it.packageName }) { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(app) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                AppIcon(app.packageName, size = 40.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant
                                    .copy(alpha = 0.4f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun UrlDialog(
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open link") },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text("URL or deep link") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(value.trim()) },
                enabled = value.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private data class AppEntry(
    val label: String,
    val packageName: String,
)

private fun loadLaunchableApps(context: Context): List<AppEntry> {
    val packageManager = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return try {
        packageManager.queryIntentActivities(intent, 0)
            .asSequence()
            .mapNotNull { it.activityInfo?.applicationInfo }
            .distinctBy { it.packageName }
            .map {
                AppEntry(
                    label = packageManager.getApplicationLabel(it).toString(),
                    packageName = it.packageName,
                )
            }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
            .toList()
    } catch (t: Throwable) {
        emptyList()
    }
}

private fun appLabel(context: Context, packageName: String): String {
    if (packageName.isBlank()) return ""
    return try {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    } catch (t: Throwable) {
        packageName
    }
}

private fun appIconBitmap(context: Context, packageName: String): ImageBitmap? {
    if (packageName.isBlank()) return null
    return try {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationIcon(info).toBitmap(96, 96).asImageBitmap()
    } catch (t: Throwable) {
        null
    }
}

private fun displayAction(action: SpenAction, gesture: Gesture): String = when {
    action == SpenAction.STOCK && gesture == Gesture.SINGLE -> "Open Air Command (stock)"
    action == SpenAction.STOCK && gesture == Gesture.DOUBLE -> "Run stock S Pen shortcut"
    action == SpenAction.STOCK -> "Stock behavior"
    else -> action.label
}

private fun fallbackLabel(action: SpenAction): String = when (action) {
    SpenAction.STOCK -> "Stock gesture behavior"
    SpenAction.NONE -> "Do nothing"
    else -> action.label
}

private fun readStockInt(context: Context, namespace: String, key: String): Int = try {
    when (namespace) {
        "system" -> Settings.System.getInt(context.contentResolver, key, -1)
        "global" -> Settings.Global.getInt(context.contentResolver, key, -1)
        else -> -1
    }
} catch (t: Throwable) {
    -1
}

private fun readStockString(context: Context, namespace: String, key: String): String = try {
    when (namespace) {
        "system" -> Settings.System.getString(context.contentResolver, key).orEmpty()
        "global" -> Settings.Global.getString(context.contentResolver, key).orEmpty()
        else -> ""
    }
} catch (t: Throwable) {
    ""
}

private fun statusText(value: Int): String = when (value) {
    1 -> "On"
    0 -> "Off"
    else -> "Unknown"
}

@Composable
private fun statusColor(value: Int): Color = when (value) {
    1 -> MaterialTheme.colorScheme.primary
    0 -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
