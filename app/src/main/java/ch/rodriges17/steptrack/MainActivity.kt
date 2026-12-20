package ch.rodriges17.steptrack

import android.content.Context
import android.os.Bundle
import androidx.activity.*
import androidx.activity.compose.*
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val Context.store by preferencesDataStore("steptrack")
val themeKey = intPreferencesKey("theme")
val motionKey = booleanPreferencesKey("motion")
val swiss = Locale.forLanguageTag("de-CH")
val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy", swiss)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs by store.data.collectAsState(initial = null)
            prefs?.let { values ->
                val dark = when (values[themeKey]) {
                    1 -> false
                    2 -> true
                    else -> isSystemInDarkTheme()
                }
                DisposableEffect(dark) {
                    val style = SystemBarStyle.auto(0, 0) { dark }
                    enableEdgeToEdge(style, style)
                    window.isNavigationBarContrastEnforced = false
                    onDispose {}
                }
                val colors = if (dark) darkColorScheme(
                    background = Color(0xff0e1918), surface = Color(0xff182926),
                    primary = Color(0xff69e2b6), onSurface = Color(0xfff0faf6),
                    tertiary = Color(0xffffc478)
                ) else lightColorScheme(
                    background = Color(0xfff4f8f5), surface = Color.White,
                    primary = Color(0xff08745c), onSurface = Color(0xff132f29),
                    tertiary = Color(0xffedac54)
                )
                MaterialTheme(colorScheme = colors.copy(onBackground = colors.onSurface)) {
                    Home(values)
                }
            }
        }
    }

    @Composable private fun Home(prefs: Preferences) {
        val scope = rememberCoroutineScope()
        var tab by rememberSaveable { mutableIntStateOf(0) }
        val labels = listOf(R.string.today, R.string.statistics, R.string.settings)
        val icons = listOf(Icons.Default.Home, Icons.Default.DateRange, Icons.Default.Settings)
        val motion = prefs[motionKey] ?: true
        BackHandler(tab != 0) { tab = 0 }
        Scaffold(topBar = {
            Row(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            )).fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                Text(LocalDate.now().format(dateFormat))
            }
        }, bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(tab == index, { tab = index },
                        icon = { Icon(icons[index], null) }, label = { Text(stringResource(label)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = .16f),
                            selectedIconColor = MaterialTheme.colorScheme.primary))
                }
            }
        }) { padding ->
            Crossfade(tab, Modifier.padding(padding), animationSpec = tween(if (motion) 180 else 0),
                label = "tab") { page ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (page) {
                        2 -> {
                            Panel {
                                Text(stringResource(R.string.design), style = MaterialTheme.typography.titleLarge)
                                Row {
                                    listOf(R.string.system, R.string.light, R.string.dark).forEachIndexed { i, id ->
                                        FilterChip((prefs[themeKey] ?: 0) == i, {
                                            scope.launch { store.edit { it[themeKey] = i } }
                                        }, { Text(stringResource(id)) })
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.motion), Modifier.weight(1f))
                                    Switch(motion, { enabled -> scope.launch { store.edit { it[motionKey] = enabled } } })
                                }
                            }
                            Panel { Text(stringResource(R.string.version, BuildConfig.VERSION_NAME)) }
                        }
                        else -> Panel { Text(stringResource(R.string.empty)) }
                    }
                }
            }
        }
    }
}

@Composable fun Panel(body: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = body)
    }
}
