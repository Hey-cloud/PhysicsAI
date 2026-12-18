package org.physicsai.lab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.physicsai.lab.data.ThemeChoice
import org.physicsai.lab.device.Hardware
import org.physicsai.lab.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { PhysicsLab() }
    }
}

enum class Page(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Default.Home),
    Live("Live", Icons.Default.Search),
    Lab("Lab", Icons.Default.PlayArrow),
    Journal("Journal", Icons.AutoMirrored.Filled.List),
    Setup("Setup", Icons.Default.Settings)
}

private val day = lightColorScheme(
    primary = Color(0xFF006B5F), onPrimary = Color.White,
    primaryContainer = Color(0xFFB8F2E4), onPrimaryContainer = Color(0xFF003D35),
    secondaryContainer = Color(0xFFCAEAE3), onSecondaryContainer = Color(0xFF143F39),
    background = Color(0xFFF3F7F6), surface = Color.White, surfaceContainer = Color.White,
    surfaceVariant = Color(0xFFE4ECE9), onSurfaceVariant = Color(0xFF45605D),
    onBackground = Color(0xFF102F38), onSurface = Color(0xFF102F38), outlineVariant = Color(0xFFCCDBD7)
)
private val night = darkColorScheme(
    primary = Color(0xFF80DFCC), onPrimary = Color(0xFF00372E),
    primaryContainer = Color(0xFF154C43), onPrimaryContainer = Color(0xFFB8F2E4),
    secondaryContainer = Color(0xFF1B4C48), onSecondaryContainer = Color(0xFFA2F2DE),
    background = Color(0xFF091719), surface = Color(0xFF122529), surfaceContainer = Color(0xFF122529),
    surfaceVariant = Color(0xFF233A3E), onSurfaceVariant = Color(0xFFB3CBC7),
    onBackground = Color(0xFFE8F5EF), onSurface = Color(0xFFE8F5EF), outlineVariant = Color(0xFF365456)
)

@Composable
fun PhysicsLab(model: LabModel = viewModel()) {
    val theme by model.theme.collectAsStateWithLifecycle()
    val dark = when (theme) {
        ThemeChoice.System -> isSystemInDarkTheme()
        ThemeChoice.Dark -> true
        ThemeChoice.Light -> false
    }
    val context = LocalContext.current
    val hardware = remember(context) { Hardware(context.applicationContext) }
    var page by rememberSaveable { mutableStateOf(Page.Home) }
    var note by rememberSaveable { mutableStateOf(false) }
    var requestedMode by rememberSaveable { mutableStateOf<Int?>(null) }
    var analyze by rememberSaveable { mutableStateOf(false) }
    val pending by model.pendingTrack.collectAsStateWithLifecycle()
    val cup by model.pendingCup.collectAsStateWithLifecycle()
    val history by model.history.collectAsStateWithLifecycle()
    val messages = remember { SnackbarHostState() }
    var guided by rememberSaveable { mutableStateOf(false) }
    val go: (Page) -> Unit = { analyze=false; guided=false; page = it }
    val labState = rememberSaveableStateHolder()
    LaunchedEffect(model) { model.messages.collect { messages.showSnackbar(it) } }
    // A save confirmation from the previous page must not cover the next page's controls.
    LaunchedEffect(page) { messages.currentSnackbarData?.dismiss() }
    BackHandler(page != Page.Home) { page = Page.Home }

    MaterialTheme(colorScheme = if (dark) night else day) {
        BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
            val wide = maxWidth >= 600.dp || maxHeight < 450.dp
            Row {
                if (wide) NavigationRail(
                    Modifier.verticalScroll(rememberScrollState()),
                    windowInsets = WindowInsets(0)
                ) {
                    Page.entries.forEach { tab ->
                        NavigationRailItem(page == tab, { go(tab) }, { Icon(tab.icon, null) },
                            label = { Text(tab.label) })
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    contentWindowInsets = WindowInsets(0),
                    snackbarHost = { SnackbarHost(messages) },
                    bottomBar = {
                        if (!wide) NavigationBar(windowInsets = WindowInsets(0)) {
                            Page.entries.forEach { tab ->
                                NavigationBarItem(page == tab, { go(tab) }, { Icon(tab.icon, null) },
                                    label = { Text(tab.label) })
                            }
                        }
                    }
                ) { inset ->
                    Box(Modifier.padding(inset).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.widthIn(max = 760.dp).fillMaxSize()) {
                            key(page) {
                                when (page) {
                                    Page.Home -> Home(history,go,{ note=true },pending!=null || cup!=null,
                                        predict={ requestedMode=3; go(Page.Lab) },
                                        analyze={ analyze=true; page=Page.Journal },
                                        projectile={ requestedMode=0; go(Page.Lab) },
                                        spatial={ guided=true; page=Page.Live })
                                    Page.Live -> Live(hardware, model,guided) { go(Page.Home) }
                                    Page.Lab -> labState.SaveableStateProvider("lab") {
                                        Sandbox(model,requestedMode,{ requestedMode=null }) { go(Page.Live) }
                                    }
                                    Page.Journal -> Journal(history, model,analyze) { note = true }
                                    Page.Setup -> Setup(hardware, theme, model)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (note) SaveDialog(model, "New experiment", "", { note = false }) { title, notes ->
            org.physicsai.core.Record(title, notes, System.currentTimeMillis())
        }
    }
}
