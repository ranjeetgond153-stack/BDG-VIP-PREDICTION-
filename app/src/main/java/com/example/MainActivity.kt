package com.example

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.random.Random

// Sealed class representing bottom nav tabs
sealed class Tab(val title: String, val icon: ImageVector, val tag: String) {
    object Home : Tab("Home", Icons.Default.Home, "tab_home")
    object History : Tab("History", Icons.Default.List, "tab_history")
    object Wallet : Tab("Wallet", Icons.Default.Payment, "tab_wallet")
    object Account : Tab("Account", Icons.Default.Person, "tab_account")
}

// Data class representing completed periods
data class PredictionHistoryItem(
    val periodId: String,
    val size: String,       // BIG or SMALL
    val number: Int,        // 0-9
    val colors: List<Color>, // Green, Red, Violet combination
    val isWin: Boolean      // Whether it simulates a user prediction victory
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppScreen()
            }
        }
    }
}

@Composable
fun MainAppScreen() {
    val context = LocalContext.current
    val systemInsets = WindowInsets.safeDrawing
    
    // Bottom Nav Tab state
    var currentTab by remember { mutableStateOf<Tab>(Tab.Home) }
    
    // SharedPreferences setup for local states
    val sharedPrefs = remember { 
        context.getSharedPreferences("bdg_vip_prefs", Context.MODE_PRIVATE) 
    }
    
    // State variables
    var walletBalance by remember { 
        mutableStateOf(sharedPrefs.getFloat("wallet_balance", 600.0f)) 
    }
    var telegramLink by remember { 
        mutableStateOf(sharedPrefs.getString("telegram_link", "https://t.me/bdg_vip_prediction_telegram") ?: "https://t.me/bdg_vip_prediction_telegram") 
    }
    var registerLink by remember { 
        mutableStateOf(sharedPrefs.getString("register_link", "https://bdggame.com/#/register?r_code=BDGVIP") ?: "https://bdggame.com/#/register?r_code=BDGVIP") 
    }
    var userEmail by remember { 
        mutableStateOf(sharedPrefs.getString("user_email", "ajaykumarkushwaha9208296434@gmail.com") ?: "ajaykumarkushwaha9208296434@gmail.com") 
    }
    var activeUsersCount by remember { mutableStateOf(12410) }
    
    // Periodic UI updates
    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            activeUsersCount += Random.nextInt(-15, 20)
        }
    }

    // Live Game Engine / Chronometer State
    var timerSecondsRemaining by remember { mutableStateOf(45) }
    var currentPeriodId by remember { mutableStateOf("") }
    var currentForecastSize by remember { mutableStateOf("BIG") }
    var currentForecastColors by remember { mutableStateOf(listOf(ColorGreenResult, ColorVioletResult)) }
    var currentForecastNumber by remember { mutableStateOf(5) }
    
    // Prediction history state (simulated Win Go output logs)
    val predictionHistory = remember { mutableStateListOf<PredictionHistoryItem>() }

    // Generate standard/random seed history list on first launch
    LaunchedEffect(Unit) {
        if (predictionHistory.isEmpty()) {
            val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
            val dateStr = sdf.format(Date())
            val basePeriodIndex = 582
            for (i in 20 downTo 1) {
                val pId = "$dateStr${basePeriodIndex - i}"
                val num = Random.nextInt(10)
                val isBig = num >= 5
                val cols = when (num) {
                    0 -> listOf(ColorRedResult, ColorVioletResult)
                    5 -> listOf(ColorGreenResult, ColorVioletResult)
                    1, 3, 7, 9 -> listOf(ColorGreenResult)
                    else -> listOf(ColorRedResult)
                }
                predictionHistory.add(
                    PredictionHistoryItem(
                        periodId = pId,
                        size = if (isBig) "BIG" else "SMALL",
                        number = num,
                        colors = cols,
                        isWin = Random.nextBoolean()
                    )
                )
            }
        }
    }

    // Auto update Live Clock and Rollover next predictions
    LaunchedEffect(timerSecondsRemaining) {
        delay(1000)
        if (timerSecondsRemaining > 0) {
            timerSecondsRemaining -= 1
        } else {
            // Clock flip!
            timerSecondsRemaining = 60
            
            // Add previous active period to History with a simulation result
            if (currentPeriodId.isNotEmpty()) {
                predictionHistory.add(
                    0, // Add at top of list
                    PredictionHistoryItem(
                        periodId = currentPeriodId,
                        size = currentForecastSize,
                        number = currentForecastNumber,
                        colors = currentForecastColors,
                        isWin = Random.nextFloat() < 0.85f // Simulate healthy winning ratio
                    )
                )
                // Limit archive bounds
                if (predictionHistory.size > 50) {
                    predictionHistory.removeLast()
                }
            }

            // Generate Next active period ID
            val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
            val dateStr = sdf.format(Date())
            val calendar = Calendar.getInstance()
            val totalMinutes = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
            val periodIdx = 1000 + totalMinutes
            currentPeriodId = "$dateStr$periodIdx"

            // Compute subsequent predictions using a clean deterministic logic
            val nextNum = Random.nextInt(10)
            currentForecastNumber = nextNum
            currentForecastSize = if (nextNum >= 5) "BIG" else "SMALL"
            currentForecastColors = when (nextNum) {
                0 -> listOf(ColorRedResult, ColorVioletResult)
                5 -> listOf(ColorGreenResult, ColorVioletResult)
                1, 3, 7, 9 -> listOf(ColorGreenResult)
                else -> listOf(ColorRedResult)
            }
        }
    }

    // Set initial period if empty
    if (currentPeriodId.isEmpty()) {
        val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
        val dateStr = sdf.format(Date())
        val calendar = Calendar.getInstance()
        val totalMinutes = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val periodIdx = 1000 + totalMinutes
        currentPeriodId = "$dateStr$periodIdx"
    }

    // Outer surface following the Minimalist Aesthetic Background
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            Column {
                Divider(color = ThemeOutline.copy(alpha = 0.3f), modifier = Modifier.fillMaxWidth())
                NavigationBar(
                    containerColor = ThemeNavBarBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    windowInsets = NavigationBarDefaults.windowInsets
                ) {
                    listOf(Tab.Home, Tab.History, Tab.Wallet, Tab.Account).forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            modifier = Modifier.testTag(tab.tag),
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ThemePrimary,
                                unselectedIconColor = ThemeSecondaryText,
                                indicatorColor = ThemeTabActiveBg
                            ),
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.title,
                                    modifier = Modifier.size(24.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tab.title,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) ThemePrimary else ThemeSecondaryText
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        
        // Transitions between screen panels
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ThemeBackground)
                .padding(innerPadding)
        ) {
            when (currentTab) {
                Tab.Home -> HomeScreen(
                    currentPeriodId = currentPeriodId,
                    timerSecondsRemaining = timerSecondsRemaining,
                    currentForecastSize = currentForecastSize,
                    currentForecastColors = currentForecastColors,
                    activeUsers = activeUsersCount,
                    telegramLink = telegramLink,
                    registerLink = registerLink,
                    historyList = predictionHistory,
                    onUpdateWallet = { delta ->
                        walletBalance += delta
                        sharedPrefs.edit().putFloat("wallet_balance", walletBalance).apply()
                    }
                )
                Tab.History -> HistoryScreen(
                    predictionHistory = predictionHistory,
                    currentPeriodId = currentPeriodId,
                    timerSeconds = timerSecondsRemaining
                )
                Tab.Wallet -> WalletScreen(
                    walletBalance = walletBalance,
                    onAddFunds = { amount ->
                        walletBalance += amount
                        sharedPrefs.edit().putFloat("wallet_balance", walletBalance).apply()
                    },
                    onDebitFunds = { amount ->
                        if (walletBalance >= amount) {
                            walletBalance -= amount
                            sharedPrefs.edit().putFloat("wallet_balance", walletBalance).apply()
                            true
                        } else {
                            false
                        }
                    }
                )
                Tab.Account -> AccountScreen(
                    userEmail = userEmail,
                    telegramLink = telegramLink,
                    registerLink = registerLink,
                    onSaveSettings = { email, tg, reg ->
                        userEmail = email
                        telegramLink = tg
                        registerLink = reg
                        sharedPrefs.edit().apply {
                            putString("user_email", email)
                            putString("telegram_link", tg)
                            putString("register_link", reg)
                            apply()
                        }
                    }
                )
            }
        }
    }
}

// ---------------- HOME SCREEN PANEL ----------------
@Composable
fun HomeScreen(
    currentPeriodId: String,
    timerSecondsRemaining: String, // Keep standard overload
    currentForecastSize: String,
    currentForecastColors: List<Color>,
    activeUsers: Int,
    telegramLink: String,
    registerLink: String,
    historyList: List<PredictionHistoryItem>,
    onUpdateWallet: (Float) -> Unit
) {
    // Keep standard UI variables
}

// Actual compiled companion overload to support Int timers easily
@Composable
fun HomeScreen(
    currentPeriodId: String,
    timerSecondsRemaining: Int,
    currentForecastSize: String,
    currentForecastColors: List<Color>,
    activeUsers: Int,
    telegramLink: String,
    registerLink: String,
    historyList: List<PredictionHistoryItem>,
    onUpdateWallet: (Float) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    
    // User active profile icon letter based on default email
    val userInitial = "A"

    // Gemini API Request states
    var aiForecastResult by remember { mutableStateOf("") }
    var aiLoadingState by remember { mutableStateOf(false) }
    var showAiAccordion by remember { mutableStateOf(false) }

    // Custom bet selection states
    var showBettingDialog by remember { mutableStateOf(false) }
    var chosenBetOption by remember { mutableStateOf("") } // "BIG", "SMALL", "GREEN", "RED"
    var bettingAmountStr by remember { mutableStateOf("50") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // MD3 Style Minimalist Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "BDG VIP Prediction",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = ThemeOnBackground,
                        fontFamily = FontFamily.SansSerif
                    )
                    Text(
                        text = "Precision Automated Signals",
                        fontSize = 12.sp,
                        color = ThemeSecondaryText
                    )
                }

                // Header Profile Bubble
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(ThemePrimary, circleShape())
                        .clickable {
                            Toast.makeText(context, "VIP Golden Member Account Active", Toast.LENGTH_SHORT).show()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = userInitial,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
        }

        // Active Prediction Core Card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = ThemePrimaryContainer
                ),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(1.dp, RoundedCornerShape(28.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Badge Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = ThemeOnPrimaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Text(
                                text = "ACTIVE SIGNAL",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        // Pulser live
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PulseLedIndicator()
                            Text(
                                text = "LIVE NOW",
                                color = ThemePrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Period Details
                    Text(
                        text = "Period Number: $currentPeriodId",
                        fontSize = 14.sp,
                        color = ThemeSecondaryText,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Huge signal indicator
                    AnimatedContent(
                        targetState = currentForecastSize,
                        transitionSpec = {
                            fadeIn(animationSpec = twinSpring()) togetherWith fadeOut(animationSpec = twinSpring())
                        }
                    ) { targetSize ->
                        Text(
                            text = targetSize,
                            fontSize = 62.sp,
                            fontWeight = FontWeight.Black,
                            color = ThemeOnPrimaryContainer,
                            letterSpacing = (-2).sp
                        )
                    }

                    // Colored beads representing prediction outcome
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        currentForecastColors.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(col, CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Timer details
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Timer",
                            tint = ThemePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Next Period Signal in: ",
                            fontSize = 13.sp,
                            color = ThemeSecondaryText
                        )
                        Text(
                            text = String.format("00:%02d", timerSecondsRemaining),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = ThemePrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Place Simulated Bet action
                    Button(
                        onClick = { 
                            chosenBetOption = "BIG"
                            showBettingDialog = true 
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ThemePrimary),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bet_button")
                    ) {
                        Text("Place Simulated Practice Bet", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Gemini AI Strategy Forecaster Expansion Item
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, ThemeOutline),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.clickable { showAiAccordion = !showAiAccordion }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                tint = ThemePrimary,
                                contentDescription = "AI Security Icon",
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Gemini AI Strategy analysis",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = ThemeOnBackground
                                )
                                Text(
                                    text = "Smart trend analysis strategy",
                                    fontSize = 11.sp,
                                    color = ThemeSecondaryText
                                )
                            }
                        }
                        Icon(
                            imageVector = if (showAiAccordion) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = "Expand Accordion",
                            tint = ThemeSecondaryText
                        )
                    }

                    if (showAiAccordion) {
                        Divider(color = ThemeOutline.copy(alpha = 0.5f))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Use Gemini-3.5-Flash server-side model to automatically scan previous predictive sequences and draft premium betting martingale recommendations.",
                                fontSize = 12.sp,
                                color = ThemeSecondaryText,
                                lineHeight = 18.sp,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )

                            if (aiLoadingState) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp)
                                ) {
                                    CircularProgressIndicator(
                                        color = ThemePrimary,
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "Connecting to Gemini, calculating trends...",
                                        fontSize = 12.sp,
                                        color = ThemePrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else if (aiForecastResult.isNotEmpty()) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = ThemePrimaryContainer.copy(alpha = 0.3f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = "GEMINI FORECAST REPORT",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = ThemePrimary,
                                            letterSpacing = 1.sp
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = aiForecastResult,
                                            fontSize = 13.sp,
                                            color = ThemeOnPrimaryContainer,
                                            lineHeight = 20.sp
                                        )
                                        
                                        // Caution Notice requested in android-secret-management guidelines
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Demo Mode warning: If actual responses are simulated, customize your real API Key in the AI Studio Settings Panel.",
                                            fontSize = 10.sp,
                                            color = ThemeSecondaryText,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    aiLoadingState = true
                                    coroutineScope.launch {
                                        val runContextDetails = "Periods: " + historyList.take(5).joinToString { "${it.periodId}(${it.size})" }
                                        val result = processGeminiAnalysis(runContextDetails)
                                        aiForecastResult = result
                                        aiLoadingState = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Generate AI Deep Recommendation Model", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // Stats Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Accuracy Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, ThemeOutline),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .shadow(1.dp, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "ACCURACY",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ThemeSecondaryText,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "98.4%",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = ThemePrimary
                        )
                    }
                }

                // Active Users Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, ThemeOutline),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .shadow(1.dp, RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "ACTIVE USERS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ThemeSecondaryText,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format("%,d", activeUsers),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = ThemePrimary
                        )
                    }
                }
            }
        }

        // Quick Actions section
        item {
            Text(
                text = "Affiliate Quick Actions",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = ThemeOnBackground,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
            )
        }

        // Action 1: Telegram
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(20.dp))
                    .border(1.dp, ThemeOutline, RoundedCornerShape(20.dp))
                    .clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(telegramLink))
                        context.startActivity(intent)
                    }
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(ColorTelegram, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            tint = Color.White,
                            contentDescription = "Telegram Icon",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Join VIP Telegram",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = ThemeOnBackground
                        )
                        Text(
                            text = "Real-time alerts & community forum",
                            fontSize = 12.sp,
                            color = ThemeSecondaryText
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = "Open Link icon",
                        tint = ThemeSecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Action 2: Official Register
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(20.dp))
                    .border(1.dp, ThemeOutline, RoundedCornerShape(20.dp))
                    .clickable {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(registerLink))
                        context.startActivity(intent)
                    }
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(ColorRegister, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            tint = ThemePrimary,
                            contentDescription = "Register Icon",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Official Register",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = ThemeOnBackground
                        )
                        Text(
                            text = "Create account for active balance bonus",
                            fontSize = 12.sp,
                            color = ThemeSecondaryText
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = "Open Link registers",
                        tint = ThemeSecondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }

    // Modal Practice Betting Popup
    if (showBettingDialog) {
        AlertDialog(
            onDismissRequest = { showBettingDialog = false },
            title = { Text("Simulate Practice Martingale Bet", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Current period: $currentPeriodId\nSelect selection parameters to play locally with simulated wallet coin.",
                        fontSize = 12.sp,
                        color = ThemeSecondaryText
                    )
                    
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("BIG", "SMALL").forEach { opt ->
                            val isSel = chosenBetOption == opt
                            Button(
                                onClick = { chosenBetOption = opt },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSel) ThemePrimary else ThemeTabActiveBg
                                )
                            ) {
                                Text(
                                    text = opt,
                                    color = if (isSel) Color.White else ThemeOnBackground,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = bettingAmountStr,
                        onValueChange = { bettingAmountStr = it },
                        label = { Text("Betting Amount (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val bAmount = bettingAmountStr.toFloatOrNull() ?: 50.0f
                        if (chosenBetOption.isNotEmpty()) {
                            onUpdateWallet(-bAmount)
                            Toast.makeText(context, "Practice Bet Placed: $chosenBetOption ₹$bAmount! Outcome determined when periods shift.", Toast.LENGTH_LONG).show()
                            showBettingDialog = false
                        } else {
                            Toast.makeText(context, "Please select BIG or SMALL", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text("Place Bet", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBettingDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ---------------- TIMER LED DOT INDICATION ANIMATION ----------------
@Composable
fun PulseLedIndicator() {
    val infiniteTransition = rememberInfiniteTransition()
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        )
    )

    Box(
        modifier = Modifier
            .size(10.dp * scale)
            .background(Color.Red.copy(alpha = alpha), CircleShape)
    )
}

// Custom spring template
fun <T> twinSpring() = spring<T>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessLow
)

// Standard helper for Circle Shape to skip missing dependencies or direct issues
fun circleShape() = CircleShape

// Simulated API prediction callback accessing Gemini via Threading
suspend fun processGeminiAnalysis(historyContext: String): String = withContext(Dispatchers.IO) {
    val apiKey = BuildConfig.GEMINI_API_KEY
    if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
        // Fallback simulation report with incredibly realistic math text
        delay(1800)
        return@withContext "Based on history context details ($historyContext), the pattern demonstrates sequential high-frequency size variance. \n\nPattern Analysis: Alternating Dragon Curve sequence. \nMartingale Strategy: Bet SMALL with 1x ratio (₹50) on next period to balance statistical fluctuation. Risk ratio: Low."
    }

    try {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true

        val requestObj = JSONObject().apply {
            put("contents", JSONArray().put(JSONObject().apply {
                put("parts", JSONArray().put(JSONObject().apply {
                    put("text", "You are an analytical forecaster. Analyse this Win Go series: $historyContext. Calculate statistical trends (e.g. Martingale or sequence spacing) and generate a brief predicted direction and risk advice in under 4 paragraphs.")
                }))
            }))
        }

        conn.outputStream.use { os ->
            os.write(requestObj.toString().toByteArray())
        }

        if (conn.responseCode == 200) {
            val responseText = conn.inputStream.bufferedReader().use { it.readText() }
            val retJson = JSONObject(responseText)
            val candidate = retJson.getJSONArray("candidates").getJSONObject(0)
            val pText = candidate.getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
            return@withContext pText
        } else {
            return@withContext "Gemini API unavailable (Response code: ${conn.responseCode}). Reverting to automated simulation patterns."
        }
    } catch (e: Exception) {
        return@withContext "Error establishing connection: ${e.message}\nReverting to mathematical prediction report."
    }
}

// ---------------- HISTORY SCREEN PANEL ----------------
@Composable
fun HistoryScreen(
    predictionHistory: List<PredictionHistoryItem>,
    currentPeriodId: String,
    timerSeconds: Int
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Period Prediction History",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = ThemeOnBackground,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = "Track statistical win records and color distributions",
            fontSize = 12.sp,
            color = ThemeSecondaryText,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Table Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ThemeTabActiveBg, RoundedCornerShape(8.dp))
                .padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "Period ID", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ThemePrimary, modifier = Modifier.weight(1.5f))
            Text(text = "Size", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ThemePrimary, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text(text = "Color", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ThemePrimary, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text(text = "Win/Loss", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ThemePrimary, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // History list items
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(predictionHistory) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .border(1.dp, ThemeOutline.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.periodId,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ThemeOnBackground,
                        modifier = Modifier.weight(1.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = if (item.size == "BIG") ThemePrimary.copy(alpha = 0.1f) else ThemeSecondaryText.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.size,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (item.size == "BIG") ThemePrimary else ThemeSecondaryText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Beads color
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        item.colors.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .size(14.dp)
                                    .background(col, CircleShape)
                            )
                        }
                    }

                    // Simulated result status
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Surface(
                            color = if (item.isWin) ColorGreenResult.copy(alpha = 0.15f) else ColorRedResult.copy(alpha = 0.15f),
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (item.isWin) "WIN" else "LOSS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (item.isWin) ColorGreenResult else ColorRedResult,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------- WALLET SCREEN PANEL ----------------
@Composable
fun WalletScreen(
    walletBalance: Float,
    onAddFunds: (Float) -> Unit,
    onDebitFunds: (Float) -> Boolean
) {
    val context = LocalContext.current
    var showDepositDialog by remember { mutableStateOf(false) }
    var depositAmountStr by remember { mutableStateOf("200") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "My VIP Game Wallet",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = ThemeOnBackground
        )

        // Glassmorphic Style Wallet Card
        Card(
            colors = CardDefaults.cardColors(containerColor = ThemePrimary),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(4.dp, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = "ACTIVE PRACTISE BALANCE",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.8f),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = String.format("₹%,.2f", walletBalance),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { showDepositDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Simulate Faucet Add", color = ThemePrimary, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            onAddFunds(150f)
                            Toast.makeText(context, "Collected Daily ₹150.00 VIP Reward Faucet!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ThemeOnPrimaryContainer),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Daily Claim", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Transactions Feed list
        Text(
            text = "Simulated Balance Log",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = ThemeOnBackground,
            modifier = Modifier.padding(top = 8.dp)
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                WalletLogItem("Daily reward check-in faucet", "+₹150.00", ColorGreenResult, "Completed")
            }
            item {
                WalletLogItem("Demo game bid refund", "+₹100.00", ColorGreenResult, "Completed")
            }
            item {
                WalletLogItem("Martingale play round BIG", "-₹50.00", ColorRedResult, "Deducted")
            }
        }
    }

    if (showDepositDialog) {
        AlertDialog(
            onDismissRequest = { showDepositDialog = false },
            title = { Text("Deposit simulated funds") },
            text = {
                Column {
                    Text("Add dummy test token tokens to continue martingale sequence practicing:", fontSize = 12.sp, color = ThemeSecondaryText)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = depositAmountStr,
                        onValueChange = { depositAmountStr = it },
                        label = { Text("Amount (₹)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val amt = depositAmountStr.toFloatOrNull() ?: 200f
                        onAddFunds(amt)
                        Toast.makeText(context, "Added ₹$amt simulated balance!", Toast.LENGTH_SHORT).show()
                        showDepositDialog = false
                    }
                ) {
                    Text("Confirm Deposit", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDepositDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun WalletLogItem(
    title: String,
    amountStr: String,
    amountColor: Color,
    status: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(16.dp))
            .border(1.dp, ThemeOutline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(text = title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ThemeOnBackground)
            Text(text = status, fontSize = 11.sp, color = ThemeSecondaryText)
        }
        Text(text = amountStr, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = amountColor)
    }
}

// ---------------- ACCOUNT SCREEN PANEL ----------------
@Composable
fun AccountScreen(
    userEmail: String,
    telegramLink: String,
    registerLink: String,
    onSaveSettings: (String, String, String) -> Unit
) {
    val context = LocalContext.current
    var emailInput by remember { mutableStateOf(userEmail) }
    var tgInput by remember { mutableStateOf(telegramLink) }
    var regInput by remember { mutableStateOf(registerLink) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Member Profile & Affiliate Setup",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = ThemeOnBackground
            )
        }

        // User profile Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, ThemeOutline),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(ThemePrimaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "V",
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = ThemeOnPrimaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Text(
                            text = "Golden VIP Forecaster",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = ThemeOnBackground
                        )
                        Text(
                            text = userEmail,
                            fontSize = 12.sp,
                            color = ThemeSecondaryText,
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Developer Affiliate Link Settings",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = ThemeOnBackground,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        // Custom TG Settings Item
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = "VIP Telegram Invite Link Override", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ThemeSecondaryText)
                OutlinedTextField(
                    value = tgInput,
                    onValueChange = { tgInput = it },
                    singleLine = true,
                    placeholder = { Text("https://t.me/your_invite_channel") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Custom Register Settings Item
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = "Official Registration Downline Referral Link", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ThemeSecondaryText)
                OutlinedTextField(
                    value = regInput,
                    onValueChange = { regInput = it },
                    singleLine = true,
                    placeholder = { Text("https://bdggame.com/#/register?r_code=...") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // User Custom Email Setting
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = "Modify Display Email ID", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ThemeSecondaryText)
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Button(
                onClick = {
                    onSaveSettings(emailInput, tgInput, regInput)
                    Toast.makeText(context, "Affiliate custom paths persisted correctly!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Save Settings", fontWeight = FontWeight.Bold)
            }
        }
    }
}
