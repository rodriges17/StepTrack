package ch.rodriges17.steptrack

import android.content.Context
import android.os.Bundle
import androidx.lifecycle.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import kotlinx.coroutines.delay
import java.time.*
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

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable private fun Home(prefs: Preferences) {
        val scope = rememberCoroutineScope()
        var tab by rememberSaveable { mutableIntStateOf(0) }
        val dao = remember { StepDatabase.open(this).archive() }
        val rows by remember { dao.readings() }.collectAsState(emptyList())
        val history by remember { dao.goals() }.collectAsState(null)
        val goals = remember(history) { history?.associate { it.day to it.amount }.orEmpty() }
        var connected by remember { mutableStateOf(allowed(READ)) }
        var refreshing by remember { mutableStateOf(false) }
        val loading by progress.collectAsState()
        var today by remember { mutableStateOf(LocalDate.now()) }
        val update: () -> Unit = {
            connected = allowed(READ)
            if (connected) scope.launch { refresh() }
        }
        LaunchedEffect(prefs[daily]) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                schedule(prefs[daily] == true)
                while (true) {
                    today = LocalDate.now()
                    connected = allowed(READ)
                    if (connected) refresh()
                    delay(60000)
                }
            }
        }
        val labels = listOf(R.string.today, R.string.statistics, R.string.settings)
        val icons = listOf(Icons.Default.Home, Icons.Default.DateRange, Icons.Default.Settings)
        val motion = prefs[motionKey] ?: true
        val data = remember(rows) { rows.groupBy { LocalDate.parse(it.day) }.mapValues { it.value.sumOf { r -> r.steps } } }
        var selected by rememberSaveable(today) { mutableStateOf(today) }
        var detail by rememberSaveable { mutableIntStateOf(-1) }
        val stack = remember { mutableStateListOf<Pair<Int, LocalDate>>() }
        fun open(index: Int, day: LocalDate = selected) {
            stack.add(detail to selected)
            selected = day
            detail = index
        }
        BackHandler(tab != 0 || detail >= 0) {
            val previous = stack.removeLastOrNull()
            detail = previous?.first ?: -1
            selected = previous?.second ?: today
            if (previous == null) tab = 0
        }
        Scaffold(topBar = {
            Column {
            Row(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(
                WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            )).fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                TextButton({ open(5) }) { Text(selected.format(dateFormat)) }
            }
            if (detail >= 0 || tab == 1) RangeBar(if (detail < 0) 1 else detail, selected,today,{ selected = it },::open)
            }
        }, bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(tab == index, { tab = index; stack.clear(); detail = -1; selected = today },
                        icon = { Icon(icons[index], null) }, label = { Text(stringResource(label)) },
                        colors = NavigationBarItemDefaults.colors(
                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = .16f),
                            selectedIconColor = MaterialTheme.colorScheme.primary))
                }
            }
        }) { padding ->
            PullToRefreshBox(refreshing, {
                scope.launch {
                    refreshing = true
                    try { refresh() } finally { refreshing = false }
                }
            }, Modifier.padding(padding)) {
            Crossfade(tab, Modifier.fillMaxSize(), animationSpec = tween(if (motion) 180 else 0),
                label = "tab") { page ->
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (loading.isNotBlank()) Text(loading)
                    if (prefs[failure] != null) Text(stringResource(R.string.failure))
                    if (detail >= 0 || page == 1) {
                        if (detail == 5) CalendarGrid(selected,today,data,goals,::open)
                        else {
                            if (detail != 6) Statistics(if (detail < 0) 1 else detail,selected,today,data,goals,rows,::open)
                            Records(data,goals,rows,today,detail == 6,::open)
                        }
                    } else if (page == 0 && history != null && goals.isEmpty()) {
                        Panel {
                            Text(stringResource(R.string.welcome), style = MaterialTheme.typography.headlineSmall)
                            Text(stringResource(R.string.privacy))
                        }
                        Permissions(prefs, connected, update)
                        GoalEditor(goals)
                        BackupPanel(prefs,true)
                    } else when (page) {
                        2 -> {
                            GoalEditor(goals)
                            Permissions(prefs, connected, update)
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
                            Notices(prefs)
                            Management(rows) { tab = 0; selected = today }
                            BackupPanel(prefs)
                            Diagnostics(rows, prefs)
                            Panel { Text(stringResource(R.string.version, BuildConfig.VERSION_NAME)) }
                        }
                        else -> {
                            if (!connected) Permissions(prefs, connected, update)
                            Today(selected, today, data, goals, rows, { selected = it }) { open(it) }
                            val stamp = prefs[success]?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
                                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", swiss)) } ?: "–"
                            Text(stringResource(R.string.last, stamp))
                            Panel {
                                val current = remember(data,goals,today) { runs(data, goals, today).first }
                                TextButton({ open(6) }) { Text(stringResource(R.string.series) + " · " + (current?.length ?: 0)) }
                                val average = mean((1L..7).mapNotNull { data[selected.minusDays(it)] })
                                TextButton({ open(1,selected.minusDays(1)) }) { Text(stringResource(R.string.average) + " · " + number(average)) }
                            }
                        }
                    }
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
