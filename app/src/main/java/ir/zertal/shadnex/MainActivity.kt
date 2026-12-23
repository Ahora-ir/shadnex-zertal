package ir.zertal.shadnex

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.chaquo.python.android.AndroidPlatform
import com.chaquo.python.Python
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val Ink = Color(0xFF05070B)
private val Card = Color(0xFF101722)
private val Cyan = Color(0xFF70D2FF)
private val Mint = Color(0xFF42D392)
private val Red = Color(0xFFFF6876)
private val Muted = Color(0xFF9CA8B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 7, 11)
        window.navigationBarColor = android.graphics.Color.rgb(5, 7, 11)
        setContent { ShadnexApp() }
    }
}

@Composable
private fun ShadnexApp() {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("shadnex", 0) }
    val scope = rememberCoroutineScope()
    var initialized by remember { mutableStateOf(false) }
    var startupError by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf(preferences.getString("full_name", "") ?: "") }
    var hasSession by remember { mutableStateOf(false) }
    var welcomeSeen by remember { mutableStateOf(preferences.getBoolean("welcome_seen", false)) }
    var tipsAccepted by remember { mutableStateOf(preferences.getBoolean("tips_accepted", false)) }
    var nameInput by remember { mutableStateOf("") }
    var loginStep by remember { mutableStateOf("phone") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(1) }
    var showLogout by remember { mutableStateOf(false) }
    var showNameEditor by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(false) }
    var groupCount by remember { mutableIntStateOf(0) }
    var activityCount by remember { mutableIntStateOf(0) }
    var username by remember { mutableStateOf(preferences.getString("username", "") ?: "") }
    var terminal by remember { mutableStateOf(listOf<String>()) }
    var settings by remember {
        mutableStateOf(
            mapOf(
                "tired" to preferences.getBoolean("tired", true),
                "present" to preferences.getBoolean("present", true),
                "poll" to preferences.getBoolean("poll", true),
                "alert" to preferences.getBoolean("alert", false),
            ),
        )
    }
    var consentChecked by remember { mutableStateOf(false) }
    var splashFinished by remember { mutableStateOf(false) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    suspend fun backendCall(method: String, vararg args: Any?): String =
        withContext(Dispatchers.IO) {
            if (!Python.isStarted()) Python.start(AndroidPlatform(context.applicationContext))
            Python.getInstance().getModule("shadnex_backend")
                .callAttr(method, *args)
                .toString()
        }

    LaunchedEffect(Unit) {
        try {
            val session = withContext(Dispatchers.IO) {
                if (!Python.isStarted()) Python.start(AndroidPlatform(context.applicationContext))
                val module = Python.getInstance().getModule("shadnex_backend")
                module.callAttr("initialize", context.filesDir.resolve("shadnex").absolutePath)
                module.callAttr("set_name", fullName)
                module.callAttr("set_settings", settingsJson(settings))
                SessionVault(context).read()
            }
            hasSession = session != null
            if (session != null) ShadService.start(context)
            initialized = true
            if (
                Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } catch (error: Exception) {
            startupError = "راه‌اندازی امن برنامه ناموفق بود. اطلاعات ذخیره‌شده را بررسی کنید."
            initialized = true
        }
        delay(8_000)
        splashFinished = true
    }

    LaunchedEffect(initialized, hasSession) {
        if (!initialized || !hasSession) return@LaunchedEffect
        while (true) {
            try {
                val state = JSONObject(backendCall("status"))
                connected = state.optBoolean("connected")
                groupCount = state.optInt("group_count")
                activityCount = state.optInt("activity_count")
                username = state.optString("username", username)
                preferences.edit().putString("username", username).apply()
                val events = state.optJSONArray("events")
                if (events != null) {
                    terminal = (0 until events.length()).mapNotNull { index ->
                        events.optJSONObject(index)?.let { "[${it.optString("at")}] ${it.optString("text")}" }
                    }
                }
            } catch (_: Exception) {
                connected = false
            }
            delay(2_500)
        }
    }

    fun changeSetting(key: String, value: Boolean) {
        settings = settings.toMutableMap().also { it[key] = value }
        preferences.edit().putBoolean(key, value).apply()
        scope.launch {
            runCatching { backendCall("update_setting", key, value) }
        }
    }

    suspend fun loginRequest(secret: String = ""): Boolean {
        val response = JSONObject(backendCall("request_login", phone, secret))
        if (!response.optBoolean("ok")) {
            notice = response.optString("error", "درخواست ورود موفق نبود.")
            return false
        }
        if (response.optBoolean("needs_password")) {
            loginStep = "password"
            notice = response.optString("hint").takeIf { it.isNotBlank() }
                ?.let { "رمز دومرحله‌ای لازم است. راهنمای حساب: $it" }
                ?: "رمز دومرحله‌ای حساب را وارد کنید."
        } else {
            loginStep = "code"
            password = ""
            notice = "کد تأیید با سازوکار واقعی شاد درخواست شد."
        }
        return true
    }

    suspend fun submitCode() {
        val response = JSONObject(backendCall("verify_code", code))
        if (!response.optBoolean("ok")) {
            notice = response.optString("error", "ورود تأیید نشد.")
            if (response.optString("status") == "CodeIsExpired") loginStep = "phone"
            return
        }
        val session = response.getString("session")
        withContext(Dispatchers.IO) { SessionVault(context).store(session) }
        code = ""
        preferences.edit()
            .putString("phone", response.optString("phone"))
            .putString("username", response.optString("username"))
            .apply()
        username = response.optString("username")
        hasSession = true
        notice = "ورود واقعی موفق بود؛ اتصال در حال راه‌اندازی است."
        delay(3_000)
        ShadService.start(context)
    }

    MaterialTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Ink,
                contentColor = Color.White,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF0A1B2A), Ink),
                                radius = 950f,
                            ),
                        )
                        .windowInsetsPadding(WindowInsets.systemBars),
                ) {
                    when {
                        !splashFinished -> SplashScreen()
                        !initialized -> LoadingScreen("در حال آماده‌سازی برنامه")
                        startupError.isNotBlank() -> MessageScreen(startupError)
                        !welcomeSeen ->
                            OnboardingCard(
                                "سلام کاربر عزیز، از اینکه یکی از محصول‌های کمپانی زرتال رو انتخاب کردی خیلی خوشحال هستیم.",
                                "رد کردن",
                            ) {
                                preferences.edit().putBoolean("welcome_seen", true).apply()
                                welcomeSeen = true
                            }
                        !tipsAccepted ->
                            TipsScreen(
                                checked = consentChecked,
                                onChecked = { consentChecked = it },
                                onNext = {
                                    preferences.edit().putBoolean("tips_accepted", true).apply()
                                    tipsAccepted = true
                                },
                            )
                        fullName.isBlank() ->
                            NameScreen(
                                value = nameInput,
                                onValue = { nameInput = it },
                                busy = busy,
                                onSubmit = {
                                    if (nameInput.trim().split(Regex("\\s+")).size < 2) {
                                        notice = "لطفاً نام و نام خانوادگی را کامل وارد کنید."
                                    } else {
                                        scope.launch {
                                            busy = true
                                            delay(2_000)
                                            fullName = nameInput.trim()
                                            preferences.edit().putString("full_name", fullName).apply()
                                            runCatching { backendCall("set_name", fullName) }
                                                .onFailure { notice = "ثبت نام در سرویس انجام نشد." }
                                            busy = false
                                        }
                                    }
                                },
                                notice = notice,
                            )
                        !hasSession ->
                            LoginScreen(
                                step = loginStep,
                                phone = phone,
                                onPhone = { phone = it },
                                password = password,
                                onPassword = { password = it },
                                code = code,
                                onCode = { code = it },
                                notice = notice,
                                busy = busy,
                                onBack = { loginStep = if (loginStep == "code") "phone" else "phone" },
                                onAction = {
                                    scope.launch {
                                        busy = true
                                        notice = ""
                                        try {
                                            when (loginStep) {
                                                "phone" -> loginRequest()
                                                "password" -> loginRequest(password)
                                                "code" -> submitCode()
                                            }
                                        } catch (_: Exception) {
                                            notice = "فرایند ورود با خطا روبه‌رو شد. اتصال و اطلاعات را بررسی کنید."
                                        } finally {
                                            busy = false
                                        }
                                    }
                                },
                                onResend = {
                                    scope.launch {
                                        busy = true
                                        runCatching { loginRequest(password) }
                                        busy = false
                                    }
                                },
                            )
                        else -> MainDashboard(
                            name = fullName,
                            phone = preferences.getString("phone", "") ?: "",
                            username = username,
                            connected = connected,
                            groupCount = groupCount,
                            activityCount = activityCount,
                            terminal = terminal,
                            settings = settings,
                            selectedTab = selectedTab,
                            onTab = { selectedTab = it },
                            onSetting = ::changeSetting,
                            onEditName = {
                                editName = fullName
                                showNameEditor = true
                            },
                            onLogout = { showLogout = true },
                            onServiceToggle = {
                                if (connected) {
                                    ShadService.stop(context)
                                    connected = false
                                } else {
                                    ShadService.start(context)
                                }
                            },
                        )
                    }
                    if (notice.isNotBlank() && hasSession && splashFinished) {
                        Text(
                            notice,
                            color = Cyan,
                            fontSize = 13.sp,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    if (showNameEditor) {
        EditNameDialog(
            value = editName,
            onValue = { editName = it },
            onDismiss = { showNameEditor = false },
            onSave = {
                if (editName.trim().split(Regex("\\s+")).size >= 2) {
                    fullName = editName.trim()
                    preferences.edit().putString("full_name", fullName).apply()
                    scope.launch { runCatching { backendCall("set_name", fullName) } }
                    showNameEditor = false
                }
            },
        )
    }
    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            containerColor = Card,
            title = { Text("مطمئنی که می‌خوای بری بیرون؟", color = Color.White) },
            confirmButton = {
                TextButton(onClick = {
                    showLogout = false
                    scope.launch {
                        busy = true
                        runCatching { backendCall("stop") }
                        ShadService.stop(context)
                        withContext(Dispatchers.IO) { SessionVault(context).clear() }
                        hasSession = false
                        username = ""
                        preferences.edit().remove("username").remove("phone").apply()
                        busy = false
                    }
                }) { Text("خروج از حساب", color = Red) }
            },
            dismissButton = {
                TextButton(onClick = { showLogout = false }) {
                    Text("نه دستم خورد", color = Color.White)
                }
            },
        )
    }
}

@Composable
private fun SplashScreen() {
    val alphabet = remember { "!@#%&/0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ" }
    var frame by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableIntStateOf(0) }
    var glow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 2_500) {
            frame++
            delay(55)
        }
        for (letter in 1..6) {
            revealed = letter
            frame++
            delay(420)
        }
        glow = true
        delay(3_000)
    }
    val shine by animateFloatAsState(if (glow) 1f else 0f, spring(stiffness = Spring.StiffnessLow), label = "logo-glow")
    Box(
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(horizontalArrangement = Arrangement.Center) {
                    "ZERTAL".forEachIndexed { index, letter ->
                        val shown = index < revealed
                        Text(
                            if (shown) letter.toString() else alphabet[(frame * (index + 5) + index * 7) % alphabet.length].toString(),
                            color = if (shown) Color.White else Color(0xFF8EA0B3),
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 3.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "ZERTAL COMPANY",
                color = Cyan.copy(alpha = 0.6f + 0.4f * shine),
                fontSize = 12.sp,
                letterSpacing = 4.sp,
            )
        }
    }
}

@Composable
private fun LoadingScreen(message: String) {
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Cyan)
        Spacer(Modifier.height(14.dp))
        Text(message, color = Muted)
    }
}

@Composable
private fun MessageScreen(message: String) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        GlassCard(Modifier.fillMaxWidth()) { Text(message, color = Color.White, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun OnboardingCard(message: String, button: String, onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(message, color = Color.White, fontSize = 17.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            GlassButton(button, Modifier.fillMaxWidth(), onContinue)
        }
    }
}

@Composable
private fun TipsScreen(checked: Boolean, onChecked: (Boolean) -> Unit, onNext: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("نکات مهم پیش از شروع", color = Cyan, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            listOf(
                "برای عملکرد درست، اتصال اینترنت پایدار لازم است.",
                "از اتصال ناپایدار و فیلترشکن استفاده نکنید.",
                "شماره و اطلاعات حساب را دقیق وارد کنید؛ کد و رمز فقط برای ورود به شاد استفاده می‌شوند.",
                "محدودیت‌های باتری و اجرای پس‌زمینهٔ اندروید ممکن است اتصال را متوقف کنند.",
                "برای هشدارها، اجازهٔ اعلان و صدای دستگاه را بررسی کنید.",
            ).forEach { item ->
                Text("•  $item", color = Color.White, fontSize = 14.sp, lineHeight = 23.sp)
                Spacer(Modifier.height(8.dp))
            }
            Row(
                Modifier.fillMaxWidth().clickable { onChecked(!checked) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = onChecked)
                Text("مطالب را مطالعه کردم", color = Color.White)
            }
            AnimatedVisibility(checked, enter = fadeIn() + slideInHorizontally { it / 5 }) {
                GlassButton("بعدی", Modifier.fillMaxWidth(), onNext)
            }
        }
    }
}

@Composable
private fun NameScreen(
    value: String,
    onValue: (String) -> Unit,
    busy: Boolean,
    onSubmit: () -> Unit,
    notice: String,
) {
    Column(
        Modifier.fillMaxSize().padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(
                "جهت ثبت اطلاعات لطفا بصورت دقیق نام و نام خانوادگی خودتون وارد کنید.",
                color = Color.White,
                fontSize = 17.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            GlassInput(value, onValue, "نام و نام خانوادگی")
            AnimatedVisibility(value.trim().split(Regex("\\s+")).size >= 2 && !busy) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    GlassButton("تأیید", Modifier.fillMaxWidth(), onSubmit)
                }
            }
            if (busy) {
                Spacer(Modifier.height(15.dp))
                CircularProgressIndicator(color = Cyan, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            if (notice.isNotBlank()) Text(notice, color = Red, fontSize = 13.sp)
        }
    }
}

@Composable
private fun LoginScreen(
    step: String,
    phone: String,
    onPhone: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    code: String,
    onCode: (String) -> Unit,
    notice: String,
    busy: Boolean,
    onBack: () -> Unit,
    onAction: () -> Unit,
    onResend: () -> Unit,
) {
    val title = when (step) {
        "password" -> "رمز دومرحله‌ای شاد"
        "code" -> "تأیید کد ورود"
        else -> "ورود به حساب شاد"
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text(title, color = Cyan, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))
            when (step) {
                "password" -> GlassInput(
                    password,
                    onPassword,
                    "رمز دومرحله‌ای",
                    KeyboardType.Password,
                    mask = true,
                )
                "code" -> {
                    Text(
                        "توی شاد کد ارسال شد. لطفا کد رو وارد کنید. مدیریت ربات در همین برنامه امکان‌پذیر است.",
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    GlassInput(code, onCode, "کد تأیید", KeyboardType.NumberPassword)
                }
                else -> GlassInput(phone, onPhone, "شماره موبایل", KeyboardType.Phone)
            }
            if (notice.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(notice, color = if (notice.contains("موفق")) Mint else Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(16.dp))
            if (busy) {
                CircularProgressIndicator(color = Cyan, modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                GlassButton(
                    when (step) {
                        "password" -> "تأیید رمز"
                        "code" -> "تأیید"
                        else -> "دریافت کد"
                    },
                    Modifier.fillMaxWidth(),
                    onAction,
                )
                if (step == "code") {
                    TextButton(onClick = onResend, modifier = Modifier.fillMaxWidth()) {
                        Text("ارسال دوبارهٔ کد", color = Cyan)
                    }
                }
                if (step != "phone") {
                    TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                        Text("بازگشت", color = Muted)
                    }
                }
            }
        }
    }
}

@Composable
private fun MainDashboard(
    name: String,
    phone: String,
    username: String,
    connected: Boolean,
    groupCount: Int,
    activityCount: Int,
    terminal: List<String>,
    settings: Map<String, Boolean>,
    selectedTab: Int,
    onTab: (Int) -> Unit,
    onSetting: (String, Boolean) -> Unit,
    onEditName: () -> Unit,
    onLogout: () -> Unit,
    onServiceToggle: () -> Unit,
) {
    val tabs = listOf("عملیات", "کنترول", "پروفایل")
    Column(Modifier.fillMaxSize().padding(horizontal = 17.dp, vertical = 12.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF17344A)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(name.take(1), color = Cyan, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(if (username.isBlank()) "نام کاربری در دسترس نیست" else "@$username", color = Muted, fontSize = 12.sp)
                }
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (connected) Mint else Red))
                Spacer(Modifier.width(7.dp))
                Text(if (connected) "متصل" else "قطع", color = if (connected) Mint else Red, fontSize = 12.sp)
            }
            Spacer(Modifier.height(11.dp))
            GlassButton(
                if (connected) "توقف فعالیت پس‌زمینه" else "شروع فعالیت پس‌زمینه",
                Modifier.fillMaxWidth(),
                onServiceToggle,
            )
        }
        Spacer(Modifier.height(14.dp))
        GlassTabs(tabs, selectedTab, onTab)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.weight(1f).fillMaxWidth()) {
            tabs.forEachIndexed { index, tab ->
                AnimatedVisibility(
                    visible = selectedTab == index,
                    enter = fadeIn() + slideInHorizontally { if (index == 0) it / 8 else -it / 8 },
                    exit = fadeOut() + slideOutHorizontally { if (index == 0) -it / 8 else it / 8 },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when (index) {
                        0 -> OperationsPage(groupCount, activityCount, settings, terminal)
                        1 -> ControlsPage(settings, onSetting)
                        else -> ProfilePage(name, phone, username, connected, groupCount, onEditName, onLogout)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    var drag by remember { mutableStateOf(0f) }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
            .pointerInput(tabs) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, amount -> drag += amount },
                    onDragEnd = {
                        if (drag > 30f) onSelect((selected - 1).coerceAtLeast(0))
                        if (drag < -30f) onSelect((selected + 1).coerceAtMost(2))
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                )
            },
    ) {
        val segment = maxWidth / 3
        val x by animateDpAsState(
            targetValue = segment * (2 - selected),
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.68f),
            label = "liquid-tab",
        )
        Box(
            Modifier
                .padding(4.dp)
                .absoluteOffset(x = x)
                .width(segment - 8.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.17f))
                .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(24.dp)),
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, label ->
                Box(
                    Modifier.weight(1f).clickable { onSelect(index) }.padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (index == selected) Color.White else Muted, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun ControlsPage(settings: Map<String, Boolean>, onSetting: (String, Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("تنظیمات قابلیت‌ها", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Spacer(Modifier.height(6.dp))
            val rows = listOf(
                "tired" to "گفتن و پاسخ به خسته‌نباشید",
                "present" to "گفتن و اعلام حضور بصورت متنی",
                "poll" to "اعلام حضور بصورت نظرسنجی",
                "alert" to "فعال کردن صدای هشدار ناشی از فعالیت گروه",
            )
            rows.forEachIndexed { index, (key, label) ->
                if (index > 0) Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        Modifier.weight(1f),
                        color = if (settings[key] == true) Color.White else Muted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                    GlassSwitch(settings[key] == true, key == "alert") { onSetting(key, it) }
                }
                if (key == "alert") {
                    AnimatedVisibility(settings[key] == true, enter = fadeIn(), exit = fadeOut()) {
                        Text(
                            "حتما بعد روشن کردن این گزینه صدای گوشی رو بالا ببر تا هنگام فعالیت متوجه بشی.",
                            Modifier.fillMaxWidth().padding(top = 9.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x33FFCE55)).padding(12.dp),
                            color = Color(0xFFFFD873),
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OperationsPage(
    groupCount: Int,
    activityCount: Int,
    settings: Map<String, Boolean>,
    terminal: List<String>,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("رویدادهای واقعی برنامه", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFF030609)).padding(12.dp).verticalScroll(rememberScrollState()),
            ) {
                if (terminal.isEmpty()) {
                    Text("در انتظار رویدادهای اتصال…", color = Muted, fontSize = 12.sp)
                } else {
                    terminal.takeLast(50).forEach {
                        Text(it, color = Color(0xFF91E8B5), fontSize = 11.sp, lineHeight = 17.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("تعداد گروه‌های شناسایی‌شده", color = Muted, fontSize = 13.sp)
            Text(groupCount.toString(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("فعالیت گروهی دریافت‌شده: $activityCount", color = Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("وضعیت تنظیمات فعال", color = Cyan, fontWeight = FontWeight.Bold)
            listOf(
                "tired" to "پاسخ خسته‌نباشید",
                "present" to "اعلام حضور متنی",
                "poll" to "اعلام حضور در نظرسنجی",
                "alert" to "صدای هشدار گروه",
            ).forEach { (key, label) ->
                Row(
                    Modifier.fillMaxWidth().padding(top = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(9.dp).clip(CircleShape)
                            .background(if (settings[key] == true) Mint else Red),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(label, color = Color.White, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun ProfilePage(
    name: String,
    phone: String,
    username: String,
    connected: Boolean,
    groups: Int,
    onEdit: () -> Unit,
    onLogout: () -> Unit,
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("پروفایل حساب", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Spacer(Modifier.height(16.dp))
            ProfileRow("نام و نام خانوادگی", name)
            ProfileRow("نام کاربری حساب", if (username.isBlank()) "در دسترس نیست" else "@$username")
            ProfileRow("شماره حساب", if (phone.isBlank()) "در دسترس نیست" else phone)
            ProfileRow("گروه‌های شناسایی‌شده", groups.toString())
            ProfileRow("وضعیت اتصال", if (connected) "متصل" else "قطع")
            Spacer(Modifier.height(10.dp))
            GlassButton("ویرایش نام و نام خانوادگی", Modifier.fillMaxWidth(), onEdit)
            Spacer(Modifier.height(9.dp))
            GlassButton("خروج از حساب", Modifier.fillMaxWidth(), onLogout, destructive = true)
        }
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Muted, fontSize = 13.sp)
        Text(value, color = Color.White, fontSize = 13.sp)
    }
}

@Composable
private fun GlassSwitch(checked: Boolean, alert: Boolean, onChecked: (Boolean) -> Unit) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.72f),
        label = "glass-switch",
    )
    val activeColor = if (alert) Color(0xFFFFB547) else Mint
    val track = if (checked) {
        if (progress > 0.8f) activeColor.copy(alpha = 0.55f) else Cyan.copy(alpha = 0.35f)
    } else Color(0xFF333D49)
    Box(
        Modifier.width(62.dp).height(31.dp).clip(CircleShape).background(track)
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .clickable { onChecked(!checked) },
    ) {
        Box(
            Modifier.align(Alignment.CenterStart)
                .absoluteOffset(x = 3.dp + 28.dp * progress)
                .size(25.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color.White, Color(0xFFD7E8F2)))),
        )
    }
}

@Composable
private fun GlassInput(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    keyboard: KeyboardType = KeyboardType.Text,
    mask: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, color = Muted) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (mask) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = Cyan,
            unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
            cursorColor = Cyan,
        ),
        shape = RoundedCornerShape(16.dp),
    )
}

@Composable
private fun GlassButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 1.035f else 1f,
        spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.5f),
        label = "glass-button",
    )
    Box(
        modifier.scale(scale).clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color(0xFF72CFFF).copy(alpha = 0.10f),
                    ),
                ),
            )
            .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(22.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 17.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (destructive) Red else Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun GlassCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.075f))
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
            .padding(17.dp),
        content = content,
    )
}

@Composable
private fun EditNameDialog(value: String, onValue: (String) -> Unit, onDismiss: () -> Unit, onSave: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Card,
        title = { Text("ویرایش نام و نام خانوادگی", color = Color.White) },
        text = { GlassInput(value, onValue, "نام و نام خانوادگی") },
        confirmButton = { TextButton(onClick = onSave) { Text("تأیید", color = Cyan) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف", color = Muted) } },
    )
}

private fun settingsJson(settings: Map<String, Boolean>): String =
    JSONObject().apply { settings.forEach { (key, value) -> put(key, value) } }.toString()
