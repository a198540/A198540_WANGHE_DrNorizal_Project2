package com.example.a198540_wanghe_drnorizal_project2

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlin.math.sqrt

// 1. Theme & Colors (和 Project 1 保持一致的深色主题)
private val PrimaryGreen = Color(0xFF2E7D32)
private val SecondaryGreen = Color(0xFF81C784)
private val DarkBg = Color(0xFF0F172A)
private val CardBg = Color(0xFF1E293B)

// 2. 定义全部 7 个界面路由
enum class FitPulseScreen {
    Home,       // Screen 1: Dashboard + Live Weather API
    Input,      // Screen 2: Manual Data Entry
    Preview,    // Screen 3: Preview & Save (Local / Cloud)
    Details,    // Screen 4: Personalized SDG 3 Advice
    Sensor,     // Screen 5: Accelerometer Shake-to-Hydrate
    History,    // Screen 6: Local Room Database Records
    Community   // Screen 7: Cloud Firebase Community Wall
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = FitPulseDatabase.getDatabase(applicationContext)
        val api = WeatherApiService.create()
        val repository = HealthRecordRepository(db.healthRecordDao(), api)
        val factory = FitPulseViewModelFactory(repository)

        setContent {
            // 深色主题，颜色直接用 Project 1 的
            MaterialTheme(
                colorScheme = darkColorScheme(primary = PrimaryGreen, background = DarkBg, surface = CardBg)
            ) {
                val viewModel: FitPulseViewModel = viewModel(factory = factory)
                FitPulseApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FitPulseApp(
    viewModel: FitPulseViewModel,
    navController: NavHostController = rememberNavController()
) {
    val uiState by viewModel.uiState.collectAsState()
    val localRecords by viewModel.localRecords.collectAsState()
    val communityPosts by viewModel.communityPosts.collectAsState()

    // 决定 TopAppBar 的标题
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: FitPulseScreen.Home.name

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("FitPulse SDG 3", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = SecondaryGreen
                ),
                // 除了首页，其他页面都显示返回按钮
                navigationIcon = {
                    if (currentRoute != FitPulseScreen.Home.name) {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->

        // Navigation 统管 7 个页面
        NavHost(
            navController = navController,
            startDestination = FitPulseScreen.Home.name,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            // Screen 1: Home Dashboard
            composable(FitPulseScreen.Home.name) {
                HomeScreen(
                    uiState = uiState,
                    totalLogged = localRecords.sumOf { it.waterIntake.toDouble() }.toFloat(),
                    onRefreshWeather = { viewModel.loadWeatherAndAdjustGoal() },
                    onNavigate = { route -> navController.navigate(route) }
                )
            }

            // Screen 2: Input Screen
            composable(FitPulseScreen.Input.name) {
                InputScreen(
                    uiState = uiState,
                    onNameChange = { viewModel.updateName(it) },
                    onWaterChange = { viewModel.updateWaterInput(it) },
                    onNext = { navController.navigate(FitPulseScreen.Preview.name) },
                    onBack = { navController.navigateUp() }
                )
            }

            // Screen 3: Preview Screen
            composable(FitPulseScreen.Preview.name) {
                PreviewScreen(
                    uiState = uiState,
                    onSaveLocalOnly = {
                        viewModel.saveRecord(shareToCloud = false)
                        navController.navigate(FitPulseScreen.Details.name)
                    },
                    onSaveAndShareCloud = {
                        viewModel.saveRecord(shareToCloud = true)
                        navController.navigate(FitPulseScreen.Details.name)
                    },
                    onBack = { navController.navigateUp() }
                )
            }

            // Screen 4: Details & Advice Screen
            composable(FitPulseScreen.Details.name) {
                DetailsScreen(
                    uiState = uiState,
                    onGoHome = { navController.popBackStack(FitPulseScreen.Home.name, inclusive = false) },
                    onGoCommunity = { navController.navigate(FitPulseScreen.Community.name) }
                )
            }

            // Screen 5: Accelerometer Sensor Screen
            composable(FitPulseScreen.Sensor.name) {
                SensorScreen(
                    onShakeDetected = { viewModel.logShakeDrink() },
                    onBack = { navController.navigateUp() }
                )
            }

            // Screen 6: Local Room History Screen
            composable(FitPulseScreen.History.name) {
                HistoryScreen(
                    records = localRecords,
                    onDelete = { viewModel.deleteLocalRecord(it) },
                    onBack = { navController.navigateUp() }
                )
            }

            // Screen 7: Firebase Cloud Community Screen
            composable(FitPulseScreen.Community.name) {
                CommunityScreen(
                    posts = communityPosts,
                    onBack = { navController.navigateUp() },
                    cloudAvailable = viewModel.cloudAvailable
                )
            }
        }
    }
}

// ---------------- Screen 1: HomeScreen (Retrofit Live Weather) ----------------
@Composable
fun HomeScreen(
    uiState: FitPulseUiState,
    totalLogged: Float,
    onRefreshWeather: () -> Unit,
    onNavigate: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("FitPulse (SDG 3 Wellness)", fontSize = 24.sp, fontWeight = FontWeight.Bold)

        // REST API Weather Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Live Weather API (Open-Meteo)", fontWeight = FontWeight.Bold)
                if (uiState.isWeatherLoading) {
                    Text("Fetching live temperature...")
                } else if (uiState.temperature != null) {
                    Text("Current Temp: ${uiState.temperature}°C")
                    Text("Smart Daily Goal: ${uiState.recommendedGoal} L")
                } else {
                    Text(uiState.weatherError ?: "Unable to fetch weather")
                }
                OutlinedButton(onClick = onRefreshWeather) {
                    Text("Refresh API")
                }
            }
        }

        // Progress Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Total Logged Today: ${String.format("%.2f", totalLogged)} / ${uiState.recommendedGoal} L", fontWeight = FontWeight.SemiBold)
            }
        }

        // Navigation Buttons to other screens
        Button(onClick = { onNavigate(FitPulseScreen.Input.name) }, modifier = Modifier.fillMaxWidth()) {
            Text("1. Manual Water Log (Input -> Preview -> Advice)")
        }
        Button(onClick = { onNavigate(FitPulseScreen.Sensor.name) }, modifier = Modifier.fillMaxWidth()) {
            Text("2. Shake Sensor Quick-Log (+0.25L)")
        }
        OutlinedButton(onClick = { onNavigate(FitPulseScreen.History.name) }, modifier = Modifier.fillMaxWidth()) {
            Text("3. Local Room History (Offline DB)")
        }
        OutlinedButton(onClick = { onNavigate(FitPulseScreen.Community.name) }, modifier = Modifier.fillMaxWidth()) {
            Text("4. Cloud Community Wall (Firebase)")
        }
    }
}

// ---------------- Screen 2: InputScreen ----------------
@Composable
fun InputScreen(
    uiState: FitPulseUiState,
    onNameChange: (String) -> Unit,
    onWaterChange: (String) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Screen 2: Log Water Intake", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = uiState.userName,
            onValueChange = onNameChange,
            label = { Text("Your Name") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = uiState.waterInput,
            onValueChange = onWaterChange,
            label = { Text("Water Amount (Liters, e.g. 2.5)") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back") }
            Button(onClick = onNext, modifier = Modifier.weight(1f)) { Text("Preview") }
        }
    }
}

// ---------------- Screen 3: PreviewScreen ----------------
@Composable
fun PreviewScreen(
    uiState: FitPulseUiState,
    onSaveLocalOnly: () -> Unit,
    onSaveAndShareCloud: () -> Unit,
    onBack: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Screen 3: Preview & Persist", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Name: ${uiState.userName}")
                Text("Water: ${uiState.waterInput} L")
                Text("Weather Target: ${uiState.recommendedGoal} L")
            }
        }
        Button(onClick = onSaveAndShareCloud, modifier = Modifier.fillMaxWidth()) {
            Text("Save Locally (Room) & Share to Cloud (Firebase)")
        }
        OutlinedButton(onClick = onSaveLocalOnly, modifier = Modifier.fillMaxWidth()) {
            Text("Save Locally Only (Room)")
        }
        TextButton(onClick = onBack) { Text("Back") }
    }
}

// ---------------- Screen 4: DetailsScreen ----------------
@Composable
fun DetailsScreen(
    uiState: FitPulseUiState,
    onGoHome: () -> Unit,
    onGoCommunity: () -> Unit
) {
    val logged = uiState.waterInput.toFloatOrNull() ?: 0f
    val reached = logged >= uiState.recommendedGoal

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Screen 4: SDG 3 Health Advice", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (reached) "Awesome ${uiState.userName}! You hit today's ${uiState.recommendedGoal}L target!"
                    else "Keep drinking ${uiState.userName}! Aim for ${uiState.recommendedGoal}L based on today's weather."
                )
                uiState.cloudSyncMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
        Button(onClick = onGoCommunity, modifier = Modifier.fillMaxWidth()) {
            Text("View Cloud Community Wall")
        }
        OutlinedButton(onClick = onGoHome, modifier = Modifier.fillMaxWidth()) {
            Text("Back to Home")
        }
    }
}

// ---------------- Screen 5: SensorScreen (Accelerometer + Lifecycle) ----------------
@Composable
fun SensorScreen(
    onShakeDetected: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var xVal by remember { mutableFloatStateOf(0f) }
    var yVal by remember { mutableFloatStateOf(0f) }
    var zVal by remember { mutableFloatStateOf(0f) }
    var shakeCount by remember { mutableIntStateOf(0) }
    var lastShakeTime by remember { mutableLongStateOf(0L) }
    var hasSensor by remember { mutableStateOf(true) }

    // 管理 Sensor 生命周期：进入页面注册监听器，离开页面自动注销防内存泄漏
    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        hasSensor = accelerometer != null
        // 有些设备没有加速度传感器，直接不注册监听器，界面显示提示
        if (accelerometer == null) return@DisposableEffect onDispose { }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    xVal = it.values[0]
                    yVal = it.values[1]
                    zVal = it.values[2]

                    val acceleration = sqrt(xVal * xVal + yVal * yVal + zVal * zVal)
                    val now = System.currentTimeMillis()
                    // 摇晃阈值设为 13.5f，冷却时间 1.5 秒
                    if (acceleration > 13.5f && now - lastShakeTime > 1500) {
                        lastShakeTime = now
                        shakeCount++
                        onShakeDetected()
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Screen 5: Accelerometer Sensor", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (!hasSensor) {
            Text("此设备没有加速度传感器", color = Color(0xFFE57373), fontWeight = FontWeight.Bold)
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Live Accelerometer Telemetry:", fontWeight = FontWeight.Bold)
                Text("X-axis: ${String.format("%.2f", xVal)} m/s²")
                Text("Y-axis: ${String.format("%.2f", yVal)} m/s²")
                Text("Z-axis: ${String.format("%.2f", zVal)} m/s²")
                HorizontalDivider()
                Text("Shake device to auto-log +0.25L to Room DB!")
                Text("Shakes Logged This Session: $shakeCount", fontWeight = FontWeight.Bold)
            }
        }
        // 备用模拟按钮（方便录屏或测试触发）
        OutlinedButton(
            onClick = {
                shakeCount++
                onShakeDetected()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Simulate Shake (+0.25L)")
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to Home") }
    }
}

// ---------------- Screen 6: HistoryScreen (Local Room DB) ----------------
@Composable
fun HistoryScreen(
    records: List<HealthRecordEntity>,
    onDelete: (HealthRecordEntity) -> Unit,
    onBack: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Screen 6: Local Room History", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(records, key = { it.id }) { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${item.userName}: ${item.waterIntake}L (${item.source})", fontWeight = FontWeight.Bold)
                            Text("Target: ${item.targetWater}L | Goal Reached: ${item.isGoalReached}")
                        }
                        TextButton(onClick = { onDelete(item) }) { Text("Delete") }
                    }
                }
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to Home") }
    }
}

// ---------------- Screen 7: CommunityScreen (Firebase Firestore) ----------------
@Composable
fun CommunityScreen(
    posts: List<CommunityPost>,
    onBack: () -> Unit,
    cloudAvailable: Boolean = true
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Screen 7: Cloud Community Wall", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (!cloudAvailable) {
            // 没有真实 Firebase 项目配置时显示离线提示，App 不会崩溃
            Text("Cloud offline - Firebase not configured yet", color = Color(0xFFE57373), fontWeight = FontWeight.Bold)
        } else {
            Text("Live synced via Firebase Firestore:", style = MaterialTheme.typography.bodyMedium)
        }
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(posts) { post ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${post.userName} logged ${String.format("%.2f", post.waterIntake)} L", fontWeight = FontWeight.Bold)
                        Text(post.statusMessage)
                    }
                }
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back to Home") }
    }
}
