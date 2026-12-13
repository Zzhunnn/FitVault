package com.group2.fitvault

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.*
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max
import kotlin.math.min

class MainActivity : AppCompatActivity() {

    private val inBodyChartOptions = listOf(
        "骨骼肌重 (kg)",
        "體脂率 (%)",
        "體重 (kg)",
        "身高 (cm)"
    )
    private val muscleGroups = listOf("胸部", "背部", "腿部", "肩部", "手臂", "核心")
    private val recommendMuscleTags = listOf("智慧推薦", "胸部", "背部", "腿部", "肩部", "手臂", "核心")

    private var isDarkMode = false
    private var isSeniorMode = false
    private var isVoiceCoachEnabled = true
    private var isProgrammaticSwitchChange = false
    private var currentPage = 1
    private var selectedCategory = "固定式器械"
    private var selectedRecommendMuscle = "智慧推薦"
    private var currentRpe = 8
    private var recommendShuffleOffset = 0
    private var selectedWorkoutChartExercise: String? = null

    private var applyRecommendedPresetCallback: ((ExercisePreset, Double?, Int?) -> Unit)? = null
    private var refreshCategoryPresetsCallback: (() -> Unit)? = null

    // ☁️ Google 頭像快取
    private var cachedAvatarUrl: String? = null
    private var cachedAvatarBitmap: Bitmap? = null

    // 🔊 Android 原生語音教練 (TTS)
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false

    // 組間休息計時器狀態
    private var countDownTimer: CountDownTimer? = null
    private var timeLeftInSeconds = 60
    private var isTimerRunning = false

    // 📳 向心/離心節奏器狀態
    private var isTempoRunning = false
    private var tempoTick = 0
    private var tempoRepCount = 0
    private val tempoHandler = Handler(Looper.getMainLooper())
    private var tempoRunnable: Runnable? = null

    // 🪑 30 秒坐站肌力自測計時器狀態 (樂齡模式專用)
    private var chairStandTimer: CountDownTimer? = null
    private var isChairStandRunning = false
    private var chairStandSecondsLeft = 30

    // 四大頁面容器
    private lateinit var rootContainer: FrameLayout
    private lateinit var rootLayout: LinearLayout
    private lateinit var pageTimer: ScrollView
    private lateinit var pageAddWorkout: ScrollView
    private lateinit var pageHistory: ScrollView
    private lateinit var pageProfile: ScrollView

    // 底部四顆導覽按鈕 (⏱️、➕、📊、👤)
    private lateinit var navTimerBtn: Button
    private lateinit var navAddBtn: Button
    private lateinit var navHistoryBtn: Button
    private lateinit var navProfileBtn: Button

    // 首次進入歡迎設定 Overlay、練前安全快篩 Overlay、Google 帳號同步 Overlay
    private lateinit var onboardingOverlay: FrameLayout
    private lateinit var onboardingCard: LinearLayout
    private lateinit var safetyCheckOverlay: FrameLayout
    private lateinit var safetyCheckCard: LinearLayout
    private lateinit var accountOverlay: FrameLayout
    private lateinit var accountCard: LinearLayout

    // 自訂內嵌淡化對話框元件
    private lateinit var dialogOverlay: FrameLayout
    private lateinit var dialogCard: LinearLayout
    private lateinit var tvDialogTitle: TextView
    private lateinit var tvDialogMessage: TextView
    private lateinit var btnDialogPositive: Button
    private lateinit var btnDialogNegative: Button

    // 折線圖 View
    private lateinit var weightChartView: WeightChartView
    private lateinit var inBodyChartView: WeightChartView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val currentNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        isDarkMode = (currentNightMode == Configuration.UI_MODE_NIGHT_YES)
        isSeniorMode = StorageManager.isSeniorModeEnabled(this)
        isVoiceCoachEnabled = StorageManager.isVoiceCoachEnabled(this)

        initTextToSpeech()
        initCustomDialog()
        setupSystemBarsAndInsets()
        initHeaderSosButton()
        initHeaderAccountAndSyncOverlay()
        initFirstTimeOnboarding()
        initSafetyCheckOverlay()
        initNavigation()
        initTimerAndTempoPage()
        initAddWorkoutPage()
        initHistoryPage()
        initProfilePage()

        applySystemTheme()
        applySeniorModeUI()
        updateAccountAvatarUI()
        switchPage(currentPage)
        refreshAllDataViews()

        if (!StorageManager.hasCompletedOnboarding(this)) {
            showOnboardingOverlay()
        } else {
            applyProfileToApp()
        }
    }

    // ==========================================
    // 🔊 Android 原生語音教練 (TextToSpeech) 引擎
    // ==========================================
    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                var langResult = textToSpeech?.setLanguage(Locale.TRADITIONAL_CHINESE)
                if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                    langResult = textToSpeech?.setLanguage(Locale.CHINESE)
                }
                isTtsReady = (langResult != TextToSpeech.LANG_MISSING_DATA && langResult != TextToSpeech.LANG_NOT_SUPPORTED)
                updateTtsSpeechRate()
            } else {
                isTtsReady = false
            }
        }
    }

    private fun updateTtsSpeechRate() {
        textToSpeech?.setSpeechRate(if (isSeniorMode) 0.92f else 1.05f)
    }

    private fun speakCoach(text: String) {
        if (!isVoiceCoachEnabled || !isTtsReady) return
        try {
            updateTtsSpeechRate()
            textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "FitVaultCoachTTS")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupSystemBarsAndInsets() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(rootContainer) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun updateSystemBarAppearance() {
        val barColor = if (isDarkMode) Color.parseColor("#1E1E1E") else Color.parseColor("#FFFFFF")
        window.statusBarColor = barColor
        window.navigationBarColor = barColor
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !isDarkMode
        controller.isAppearanceLightNavigationBars = !isDarkMode
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
        chairStandTimer?.cancel()
        stopTempoMetronome()
        textToSpeech?.stop()
        textToSpeech?.shutdown()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val currentNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        isDarkMode = (currentNightMode == Configuration.UI_MODE_NIGHT_YES)
        applySystemTheme()
        applySeniorModeUI()
        updateAccountAvatarUI()
        switchPage(currentPage)
        refreshAllDataViews()
    }

    // ==========================================
    // 0. 當前畫面內嵌式淡化對話框
    // ==========================================
    private fun initCustomDialog() {
        rootContainer = findViewById(R.id.rootContainer)
        rootLayout = findViewById(R.id.rootLayout)
        dialogOverlay = findViewById(R.id.dialogOverlay)
        dialogCard = findViewById(R.id.dialogCard)
        tvDialogTitle = findViewById(R.id.tvDialogTitle)
        tvDialogMessage = findViewById(R.id.tvDialogMessage)
        btnDialogPositive = findViewById(R.id.btnDialogPositive)
        btnDialogNegative = findViewById(R.id.btnDialogNegative)

        dialogOverlay.setOnClickListener { dismissCustomDialog() }
        dialogCard.setOnClickListener { }
    }

    private fun showCustomDialog(
        title: String,
        message: String,
        positiveText: String = "確定",
        negativeText: String? = null,
        onNegative: (() -> Unit)? = null,
        onPositive: (() -> Unit)? = null
    ) {
        tvDialogTitle.text = title
        tvDialogMessage.text = message
        btnDialogPositive.text = positiveText

        if (negativeText != null) {
            btnDialogNegative.text = negativeText
            btnDialogNegative.visibility = View.VISIBLE
            btnDialogNegative.setOnClickListener {
                playClickSound()
                dismissCustomDialog()
                onNegative?.invoke()
            }
        } else {
            btnDialogNegative.visibility = View.GONE
        }

        btnDialogPositive.setOnClickListener {
            playClickSound()
            dismissCustomDialog()
            onPositive?.invoke()
        }

        dialogOverlay.visibility = View.VISIBLE
        dialogOverlay.alpha = 0f
        dialogCard.scaleX = 0.88f
        dialogCard.scaleY = 0.88f

        rootLayout.animate().alpha(0.38f).setDuration(200).start()
        dialogOverlay.animate().alpha(1f).setDuration(200).start()
        dialogCard.animate().scaleX(1f).scaleY(1f).setDuration(200).start()
    }

    private fun dismissCustomDialog() {
        rootLayout.animate().alpha(1.0f).setDuration(180).start()
        dialogCard.animate().scaleX(0.9f).scaleY(0.9f).setDuration(180).start()
        dialogOverlay.animate().alpha(0f).setDuration(180).withEndAction {
            dialogOverlay.visibility = View.GONE
        }.start()
    }

    // ==========================================
    // ☁️ 頂部 Google 圓形頭像按鈕 & 帳號雲端同步面板 (訪客與登入狀態皆常駐顯示)
    // ==========================================
    private fun initHeaderAccountAndSyncOverlay() {
        accountOverlay = findViewById(R.id.accountOverlay)
        accountCard = findViewById(R.id.accountCard)
        val btnHeaderAvatar = findViewById<FrameLayout>(R.id.btnHeaderAvatar)
        val btnGoogleSignIn = findViewById<Button>(R.id.btnAccountGoogleSignIn)
        val btnPushNow = findViewById<Button>(R.id.btnAccountPushNow)
        val btnPullNow = findViewById<Button>(R.id.btnAccountPullNow)
        val btnSignOut = findViewById<Button>(R.id.btnAccountSignOut)
        val btnClose = findViewById<Button>(R.id.btnAccountClose)

        accountOverlay.setOnClickListener { hideAccountOverlay() }
        accountCard.setOnClickListener { }

        btnHeaderAvatar.setOnClickListener {
            playClickSound()
            triggerVibration(35)
            showAccountOverlay()
        }

        btnClose.setOnClickListener {
            playClickSound()
            hideAccountOverlay()
        }

        btnGoogleSignIn.setOnClickListener {
            playClickSound()
            btnGoogleSignIn.isEnabled = false
            btnGoogleSignIn.text = "⏳ 登入驗證中..."

            lifecycleScope.launch {
                CloudSyncManager.signInWithGoogle(
                    activityContext = this@MainActivity,
                    onSuccess = { user ->
                        btnGoogleSignIn.isEnabled = true
                        btnGoogleSignIn.text = "🔐 使用 Google 帳號登入並同步"
                        updateAccountAvatarUI()
                        hideAccountOverlay()
                        Toast.makeText(this@MainActivity, "☁️ 登入成功，正在同步雲端資料...", Toast.LENGTH_SHORT).show()

                        CloudSyncManager.syncOnLogin(
                            context = this@MainActivity,
                            onComplete = { message, restoredFromCloud ->
                                if (restoredFromCloud) {
                                    reloadStateAfterCloudRestore()
                                }
                                updateAccountAvatarUI()
                                playPrSound()
                                triggerVibration(100)
                                showCustomDialog(
                                    title = "☁️ Google 帳號同步完成",
                                    message = "歡迎，${user.displayName ?: user.email ?: "使用者"}！\n\n$message",
                                    positiveText = "太棒了"
                                )
                            },
                            onError = { errMsg ->
                                updateAccountAvatarUI()
                                showCustomDialog(
                                    title = "⚠️ 雲端同步提醒",
                                    message = "已成功登入 Google 帳號，但同步時發生問題：\n$errMsg",
                                    positiveText = "知道了"
                                )
                            }
                        )
                    },
                    onError = { errMsg ->
                        btnGoogleSignIn.isEnabled = true
                        btnGoogleSignIn.text = "🔐 使用 Google 帳號登入並同步"
                        if (errMsg != "CANCELLED") {
                            hideAccountOverlay()
                            showCustomDialog(
                                title = "⚠️ Google 登入未完成",
                                message = errMsg,
                                positiveText = "我知道了"
                            )
                        }
                    }
                )
            }
        }

        btnPushNow.setOnClickListener {
            playClickSound()
            btnPushNow.isEnabled = false
            btnPushNow.text = "⏳ 備份中..."
            CloudSyncManager.pushToCloudIfSignedIn(
                context = this,
                onSuccess = {
                    btnPushNow.isEnabled = true
                    btnPushNow.text = "☁️ 立即備份"
                    refreshAccountModalContent()
                    playPrSound()
                    triggerVibration(60)
                    Toast.makeText(this, "☁️ 已將最新健身與身體數據備份至雲端！", Toast.LENGTH_SHORT).show()
                },
                onError = { err ->
                    btnPushNow.isEnabled = true
                    btnPushNow.text = "☁️ 立即備份"
                    Toast.makeText(this, "⚠️ 雲端備份失敗：$err", Toast.LENGTH_LONG).show()
                }
            )
        }

        btnPullNow.setOnClickListener {
            playClickSound()
            hideAccountOverlay()
            showCustomDialog(
                title = "🔄 從雲端還原資料",
                message = "確定要從您的 Google 雲端拉取最新備份並覆蓋本機資料嗎？",
                positiveText = "確定還原",
                negativeText = "取消"
            ) {
                Toast.makeText(this, "🔄 正在從雲端讀取資料...", Toast.LENGTH_SHORT).show()
                CloudSyncManager.pullFromCloud(
                    context = this,
                    onSuccess = { hasData ->
                        if (hasData) {
                            reloadStateAfterCloudRestore()
                            updateAccountAvatarUI()
                            playPrSound()
                            triggerVibration(100)
                            Toast.makeText(this, "✅ 已成功從雲端還原所有紀錄！", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this, "☁️ 雲端尚無備份資料，可點擊「立即備份」上傳本機紀錄", Toast.LENGTH_LONG).show()
                        }
                    },
                    onError = { err ->
                        Toast.makeText(this, "⚠️ 雲端還原失敗：$err", Toast.LENGTH_LONG).show()
                    }
                )
            }
        }

        btnSignOut.setOnClickListener {
            playClickSound()
            hideAccountOverlay()
            showCustomDialog(
                title = "🚪 登出 Google 帳號",
                message = "確定要登出目前帳號嗎？\n\n您的本機健身紀錄與個人檔案都會完整保留，登出後仍可以訪客模式繼續正常使用！",
                positiveText = "確定登出",
                negativeText = "取消"
            ) {
                lifecycleScope.launch {
                    CloudSyncManager.signOut(this@MainActivity) {
                        cachedAvatarUrl = null
                        cachedAvatarBitmap = null
                        updateAccountAvatarUI()
                        Toast.makeText(this@MainActivity, "已登出 Google 帳號，目前為訪客模式", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun reloadStateAfterCloudRestore() {
        isSeniorMode = StorageManager.isSeniorModeEnabled(this)
        isVoiceCoachEnabled = StorageManager.isVoiceCoachEnabled(this)

        isProgrammaticSwitchChange = true
        findViewById<Switch>(R.id.switchVoiceCoach)?.isChecked = isVoiceCoachEnabled
        isProgrammaticSwitchChange = false

        applySeniorModeUI()
        applyProfileToApp()
        populateProfilePageInputs()
        refreshAllDataViews()

        if (StorageManager.hasCompletedOnboarding(this) && onboardingOverlay.visibility == View.VISIBLE) {
            hideOnboardingOverlay()
        }
    }

    private fun showAccountOverlay() {
        refreshAccountModalContent()
        updateAccountAvatarUI()

        accountOverlay.visibility = View.VISIBLE
        accountOverlay.alpha = 0f
        accountCard.scaleX = 0.9f
        accountCard.scaleY = 0.9f

        rootLayout.animate().alpha(0.35f).setDuration(200).start()
        accountOverlay.animate().alpha(1f).setDuration(200).start()
        accountCard.animate().scaleX(1f).scaleY(1f).setDuration(200).start()
    }

    private fun hideAccountOverlay() {
        rootLayout.animate().alpha(1.0f).setDuration(180).start()
        accountCard.animate().scaleX(0.92f).scaleY(0.92f).setDuration(180).start()
        accountOverlay.animate().alpha(0f).setDuration(180).withEndAction {
            accountOverlay.visibility = View.GONE
        }.start()
    }

    private fun refreshAccountModalContent() {
        val user = CloudSyncManager.getCurrentUser()
        val tvName = findViewById<TextView>(R.id.tvAccountName)
        val tvEmail = findViewById<TextView>(R.id.tvAccountEmail)
        val tvStatus = findViewById<TextView>(R.id.tvAccountSyncStatus)
        val guestActions = findViewById<LinearLayout>(R.id.layoutAccountGuestActions)
        val signedInActions = findViewById<LinearLayout>(R.id.layoutAccountSignedInActions)

        if (user == null) {
            tvName.text = "訪客模式"
            tvEmail.text = "尚未綁定 Google 帳號"
            tvStatus.text = "📱 目前為離線本機儲存，不登入也可完整使用所有功能。\n登入 Google 帳號即可跨裝置雲端同步健身紀錄、身高體重與 InBody 數據！"
            guestActions.visibility = View.VISIBLE
            signedInActions.visibility = View.GONE
        } else {
            tvName.text = user.displayName?.takeIf { it.isNotBlank() } ?: "Google 使用者"
            tvEmail.text = user.email ?: "已驗證 Google 帳號"
            val lastSync = StorageManager.getLastSyncTime(this)
            tvStatus.text = "☁️ 雲端同步已啟用（新增紀錄或修改檔案時背景自動備份）\n🕒 上次同步時間：$lastSync"
            guestActions.visibility = View.GONE
            signedInActions.visibility = View.VISIBLE
        }
    }

    private fun updateAccountAvatarUI() {
        val user = CloudSyncManager.getCurrentUser()
        val density = resources.displayMetrics.density

        val headerBox = findViewById<FrameLayout>(R.id.btnHeaderAvatar) ?: return
        val headerFallback = findViewById<TextView>(R.id.tvHeaderAvatarFallback) ?: return
        val headerImage = findViewById<ImageView>(R.id.ivHeaderAvatar) ?: return

        val modalBox = findViewById<FrameLayout>(R.id.flAccountAvatar)
        val modalFallback = findViewById<TextView>(R.id.tvAccountAvatarFallback)
        val modalImage = findViewById<ImageView>(R.id.ivAccountAvatar)

        fun createCircleBg(signedIn: Boolean): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (signedIn) {
                    setColor(Color.parseColor("#007BFF"))
                    setStroke((2 * density).toInt(), Color.parseColor("#28A745"))
                } else {
                    setColor(if (isDarkMode) Color.parseColor("#2E2E2E") else Color.parseColor("#EDF2F7"))
                    setStroke((1.5f * density).toInt(), if (isDarkMode) Color.parseColor("#555555") else Color.parseColor("#CBD5E1"))
                }
            }
        }

        headerBox.background = createCircleBg(user != null)
        modalBox?.background = createCircleBg(user != null)

        if (user == null) {
            // 訪客模式：顯示圓形預設人頭
            headerImage.visibility = View.GONE
            headerFallback.visibility = View.VISIBLE
            headerFallback.text = "👤"
            headerFallback.setTextColor(if (isDarkMode) Color.parseColor("#E0E0E0") else Color.parseColor("#555555"))

            modalImage?.visibility = View.GONE
            modalFallback?.visibility = View.VISIBLE
            modalFallback?.text = "👤"
            modalFallback?.setTextColor(if (isDarkMode) Color.parseColor("#E0E0E0") else Color.parseColor("#555555"))
            return
        }

        // 已登入：先顯示姓名首字或人頭作為底圖，並載入圓形大頭貼
        val initial = user.displayName?.trim()?.firstOrNull()?.uppercase()
            ?: user.email?.trim()?.firstOrNull()?.uppercase()
            ?: "👤"

        fun applyFallbackInitial() {
            headerImage.visibility = View.GONE
            headerFallback.visibility = View.VISIBLE
            headerFallback.text = initial
            headerFallback.setTextColor(Color.WHITE)

            modalImage?.visibility = View.GONE
            modalFallback?.visibility = View.VISIBLE
            modalFallback?.text = initial
            modalFallback?.setTextColor(Color.WHITE)
        }

        fun applyLoadedBitmap(bmp: Bitmap) {
            headerImage.setImageBitmap(bmp)
            headerImage.visibility = View.VISIBLE
            headerFallback.visibility = View.GONE

            modalImage?.setImageBitmap(bmp)
            modalImage?.visibility = View.VISIBLE
            modalFallback?.visibility = View.GONE
        }

        val photoUrl = user.photoUrl?.toString()
        if (photoUrl.isNullOrBlank()) {
            applyFallbackInitial()
            return
        }

        if (photoUrl == cachedAvatarUrl && cachedAvatarBitmap != null) {
            applyLoadedBitmap(cachedAvatarBitmap!!)
            return
        }

        applyFallbackInitial()
        lifecycleScope.launch {
            val bmp = CloudSyncManager.loadCircularAvatar(photoUrl)
            if (bmp != null && CloudSyncManager.getCurrentUser()?.photoUrl?.toString() == photoUrl) {
                cachedAvatarUrl = photoUrl
                cachedAvatarBitmap = bmp
                applyLoadedBitmap(bmp)
            }
        }
    }

    // ==========================================
    // 🆘 頂部一鍵緊急聯絡人按鈕 (僅樂齡模式顯示)
    // ==========================================
    private fun initHeaderSosButton() {
        val btnHeaderSos = findViewById<Button>(R.id.btnHeaderSos)
        btnHeaderSos.setOnClickListener {
            playPrSound()
            triggerVibration(180)
            val contact = StorageManager.loadEmergencyContact(this)
            if (contact.phone.isNotBlank()) {
                val displayName = if (contact.name.isNotBlank()) contact.name else "緊急聯絡人"
                showCustomDialog(
                    title = "🆘 緊急聯絡確認",
                    message = "身體感到頭暈、胸悶或不舒服嗎？\n請先坐下深呼吸休息。\n\n即將為您跳轉撥打緊急聯絡人：\n👤 稱呼：$displayName\n📞 電話：${contact.phone}",
                    positiveText = "📞 立即撥號",
                    negativeText = "取消"
                ) {
                    dialPhoneNumber(contact.phone)
                }
            } else {
                showCustomDialog(
                    title = "🆘 尚未設定緊急聯絡人",
                    message = "您目前尚未填寫家人緊急聯絡電話。\n請問要立即前往「👤 個人頁面」設定，或是直接撥打 119 救護專線？",
                    positiveText = "前往設定",
                    negativeText = "撥打 119",
                    onNegative = { dialPhoneNumber("119") }
                ) {
                    populateProfilePageInputs()
                    switchPage(4)
                    Toast.makeText(this, "請滑動至最下方填寫緊急聯絡人電話", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun dialPhoneNumber(phone: String) {
        try {
            val cleanPhone = phone.replace(" ", "").replace("-", "")
            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone"))
            startActivity(dialIntent)
        } catch (e: Exception) {
            Toast.makeText(this, "無法開啟撥號畫面，請手動撥打：$phone", Toast.LENGTH_LONG).show()
        }
    }

    // ==========================================
    // 🩺 練前 3 秒安全快篩 (僅樂齡模式每日首次進入訓練頁顯示)
    // ==========================================
    private fun initSafetyCheckOverlay() {
        safetyCheckOverlay = findViewById(R.id.safetyCheckOverlay)
        safetyCheckCard = findViewById(R.id.safetyCheckCard)
        val cbDizzy = findViewById<CheckBox>(R.id.cbSafetyDizzy)
        val cbMissedMed = findViewById<CheckBox>(R.id.cbSafetyMissedMed)
        val cbTired = findViewById<CheckBox>(R.id.cbSafetyTired)
        val btnConfirm = findViewById<Button>(R.id.btnSafetyConfirm)
        val btnCancel = findViewById<Button>(R.id.btnSafetyCancel)

        safetyCheckCard.setOnClickListener { }

        btnCancel.setOnClickListener {
            playClickSound()
            hideSafetyCheckOverlay()
            switchPage(1)
        }

        btnConfirm.setOnClickListener {
            val hasRisk = cbDizzy.isChecked || cbMissedMed.isChecked || cbTired.isChecked
            StorageManager.markSafetyCheckCompletedToday(this)
            hideSafetyCheckOverlay()

            if (hasRisk) {
                val reasons = mutableListOf<String>()
                if (cbDizzy.isChecked) reasons.add("頭暈、胸悶或呼吸不順")
                if (cbMissedMed.isChecked) reasons.add("慢性病／降血壓藥尚未按時服用")
                if (cbTired.isChecked) reasons.add("睡眠不足或身體明顯不適")

                playPrSound()
                triggerVibration(200)
                speakCoach("提醒您，今日身體狀況較不適合重訓，建議先休息或輕鬆伸展")
                showCustomDialog(
                    title = "⚠️ 樂齡練前安全提醒",
                    message = "系統注意到您勾選了：\n• ${reasons.joinToString("\n• ")}\n\n為了您的心血管與關節安全，強烈建議今日先以「居家輕度伸展、散步或充分休息」為主，待身體舒緩與按時服藥後再進行器械訓練！",
                    positiveText = "了解，先休息",
                    negativeText = "我已好轉，輕度活動",
                    onPositive = { switchPage(1) }
                )
            } else {
                playClickSound()
                triggerVibration(60)
                speakCoach("今日狀態良好，祝您運動平安順利")
                Toast.makeText(this, "✅ 練前安全快篩通過！祝您運動平安順利！", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showSafetyCheckOverlay() {
        findViewById<CheckBox>(R.id.cbSafetyDizzy).isChecked = false
        findViewById<CheckBox>(R.id.cbSafetyMissedMed).isChecked = false
        findViewById<CheckBox>(R.id.cbSafetyTired).isChecked = false

        safetyCheckOverlay.visibility = View.VISIBLE
        safetyCheckOverlay.alpha = 0f
        safetyCheckCard.scaleX = 0.9f
        safetyCheckCard.scaleY = 0.9f

        rootLayout.animate().alpha(0.35f).setDuration(200).start()
        safetyCheckOverlay.animate().alpha(1f).setDuration(200).start()
        safetyCheckCard.animate().scaleX(1f).scaleY(1f).setDuration(200).start()

        speakCoach("運動前請先確認今日身體狀況")
    }

    private fun hideSafetyCheckOverlay() {
        rootLayout.animate().alpha(1f).setDuration(180).start()
        safetyCheckCard.animate().scaleX(0.92f).scaleY(0.92f).setDuration(180).start()
        safetyCheckOverlay.animate().alpha(0f).setDuration(180).withEndAction {
            safetyCheckOverlay.visibility = View.GONE
        }.start()
    }

    // ==========================================
    // 1. 首次進入歡迎設定畫面 (年齡 >= 55 自動開啟樂齡模式並提示)
    // ==========================================
    private fun initFirstTimeOnboarding() {
        onboardingOverlay = findViewById(R.id.onboardingOverlay)
        onboardingCard = findViewById(R.id.onboardingCard)
        val btnSaveProfile = findViewById<Button>(R.id.btnSaveProfile)

        val rbFemale = findViewById<RadioButton>(R.id.rbFemale)
        val etAge = findViewById<EditText>(R.id.etProfileAge)
        val etHeight = findViewById<EditText>(R.id.etProfileHeight)
        val etWeight = findViewById<EditText>(R.id.etProfileWeight)

        val cbBack = findViewById<CheckBox>(R.id.cbInjuryBack)
        val cbKnee = findViewById<CheckBox>(R.id.cbInjuryKnee)
        val cbShoulder = findViewById<CheckBox>(R.id.cbInjuryShoulder)
        val cbWrist = findViewById<CheckBox>(R.id.cbInjuryWrist)
        val cbElbow = findViewById<CheckBox>(R.id.cbInjuryElbow)
        val cbNeck = findViewById<CheckBox>(R.id.cbInjuryNeck)
        val cbAnkle = findViewById<CheckBox>(R.id.cbInjuryAnkle)
        val cbHighBp = findViewById<CheckBox>(R.id.cbInjuryHighBp)

        onboardingCard.setOnClickListener { }

        btnSaveProfile.setOnClickListener {
            val age = etAge.text.toString().trim().toIntOrNull()
            val height = etHeight.text.toString().trim().toDoubleOrNull()
            val weight = etWeight.text.toString().trim().toDoubleOrNull()
            val gender = if (rbFemale.isChecked) "女" else "男"

            if (age == null || height == null || weight == null || 0 >= age || 50.0 >= height || 20.0 >= weight) {
                playClickSound()
                showCustomDialog(
                    title = "💡 請完整填寫基本資料",
                    message = "請自行填寫您的年齡、身高與體重數值，以利系統進行精準評估！",
                    positiveText = "好，去填寫"
                )
                return@setOnClickListener
            }

            val profile = UserProfile(
                gender = gender,
                age = age,
                heightCm = height,
                weightKg = weight,
                hasBackPain = cbBack.isChecked,
                hasKneePain = cbKnee.isChecked,
                hasShoulderPain = cbShoulder.isChecked,
                hasWristPain = cbWrist.isChecked,
                hasElbowPain = cbElbow.isChecked,
                hasNeckPain = cbNeck.isChecked,
                hasAnklePain = cbAnkle.isChecked,
                hasHighBp = cbHighBp.isChecked
            )
            StorageManager.saveUserProfile(this, profile)
            StorageManager.syncProfileWithInBody(this, profile)

            val autoEnabledSenior = (age >= 55)
            isSeniorMode = autoEnabledSenior
            StorageManager.setSeniorModeEnabled(this, autoEnabledSenior)

            playPrSound()
            triggerVibration(120)
            hideOnboardingOverlay()
            applySeniorModeUI()
            applyProfileToApp()
            populateProfilePageInputs()
            refreshAllDataViews()

            if (autoEnabledSenior) {
                showCustomDialog(
                    title = "👵 已預設開啟樂齡健康模式",
                    message = "系統已為您預設開啟「👵 樂齡健康模式」（包含大字體白話文介面、練前安全快篩、30 秒坐站自測、頂部 SOS 緊急聯絡鈕及防憋氣保護）。\n\n若您不需要此模式，隨時可至右下角「👤 個人資料」頁面的最下方將其關閉！",
                    positiveText = "我知道了"
                )
            }
        }
    }

    private fun showOnboardingOverlay() {
        findViewById<RadioButton>(R.id.rbMale).isChecked = true
        findViewById<EditText>(R.id.etProfileAge).setText("")
        findViewById<EditText>(R.id.etProfileHeight).setText("")
        findViewById<EditText>(R.id.etProfileWeight).setText("")
        findViewById<CheckBox>(R.id.cbInjuryBack).isChecked = false
        findViewById<CheckBox>(R.id.cbInjuryKnee).isChecked = false
        findViewById<CheckBox>(R.id.cbInjuryShoulder).isChecked = false
        findViewById<CheckBox>(R.id.cbInjuryWrist).isChecked = false
        findViewById<CheckBox>(R.id.cbInjuryElbow).isChecked = false
        findViewById<CheckBox>(R.id.cbInjuryNeck).isChecked = false
        findViewById<CheckBox>(R.id.cbInjuryAnkle).isChecked = false
        findViewById<CheckBox>(R.id.cbInjuryHighBp).isChecked = false

        onboardingOverlay.visibility = View.VISIBLE
        onboardingOverlay.alpha = 0f
        rootLayout.animate().alpha(0.35f).setDuration(200).start()
        onboardingOverlay.animate().alpha(1f).setDuration(200).start()
    }

    private fun hideOnboardingOverlay() {
        rootLayout.animate().alpha(1f).setDuration(180).start()
        onboardingOverlay.animate().alpha(0f).setDuration(180).withEndAction {
            onboardingOverlay.visibility = View.GONE
        }.start()
    }

    private fun applyProfileToApp() {
        val profile = StorageManager.loadUserProfile(this)
        val tvInjuryBanner = findViewById<TextView>(R.id.tvInjuryBanner)
        val tvTimerAdvice = findViewById<TextView>(R.id.tvTimerAdvice)
        val etRestSeconds = findViewById<EditText>(R.id.etRestSeconds)
        val tvTimerDisplay = findViewById<TextView>(R.id.tvTimerDisplay)

        tvInjuryBanner.text = HealthAdvisor.getInjuryBannerText(profile, isSeniorMode)

        if (!isTimerRunning) {
            val recommendedRest = if (isSeniorMode || profile.hasHighBp || profile.age >= 45) 90 else 60
            timeLeftInSeconds = recommendedRest
            etRestSeconds.setText(recommendedRest.toString())
            val mins = recommendedRest / 60
            val secs = recommendedRest % 60
            tvTimerDisplay.text = String.format(Locale.US, "%02d:%02d", mins, secs)
            tvTimerAdvice.text = when {
                isSeniorMode -> "👵 樂齡健康模式：已自動將預設休息延長至 90 秒，用力時請大聲吐氣、切勿憋氣！"
                profile.hasHighBp -> "💡 系統偵測到高血壓設定，已自動將預設組間休息延長至 90 秒，訓練時請保持呼吸切勿憋氣"
                else -> "💡 系統已根據您的個人狀態（${profile.age}歲 / ${profile.weightKg}kg）設定最佳化休息節奏"
            }
        }
    }

    // ==========================================
    // 2. 四大頁面底部導覽切換邏輯 (⏱️、➕、📊、👤)
    // ==========================================
    private fun initNavigation() {
        pageTimer = findViewById(R.id.pageTimer)
        pageAddWorkout = findViewById(R.id.pageAddWorkout)
        pageHistory = findViewById(R.id.pageHistory)
        pageProfile = findViewById(R.id.pageProfile)

        navTimerBtn = findViewById(R.id.navTimerBtn)
        navAddBtn = findViewById(R.id.navAddBtn)
        navHistoryBtn = findViewById(R.id.navHistoryBtn)
        navProfileBtn = findViewById(R.id.navProfileBtn)

        navTimerBtn.setOnClickListener {
            playClickSound()
            switchPage(1)
        }
        navAddBtn.setOnClickListener {
            playClickSound()
            refreshAllDataViews()
            switchPage(2)
        }
        navHistoryBtn.setOnClickListener {
            playClickSound()
            refreshAllDataViews()
            switchPage(3)
        }
        navProfileBtn.setOnClickListener {
            playClickSound()
            populateProfilePageInputs()
            refreshAllDataViews()
            switchPage(4)
        }
    }

    private fun switchPage(pageIndex: Int) {
        currentPage = pageIndex
        pageTimer.visibility = if (pageIndex == 1) View.VISIBLE else View.GONE
        pageAddWorkout.visibility = if (pageIndex == 2) View.VISIBLE else View.GONE
        pageHistory.visibility = if (pageIndex == 3) View.VISIBLE else View.GONE
        pageProfile.visibility = if (pageIndex == 4) View.VISIBLE else View.GONE

        val activeBg = if (isDarkMode) Color.parseColor("#333333") else Color.parseColor("#E8F0FE")
        val inactiveBg = Color.TRANSPARENT

        navTimerBtn.alpha = if (pageIndex == 1) 1.0f else 0.4f
        navAddBtn.alpha = if (pageIndex == 2) 1.0f else 0.4f
        navHistoryBtn.alpha = if (pageIndex == 3) 1.0f else 0.4f
        navProfileBtn.alpha = if (pageIndex == 4) 1.0f else 0.4f

        navTimerBtn.setBackgroundColor(if (pageIndex == 1) activeBg else inactiveBg)
        navAddBtn.setBackgroundColor(if (pageIndex == 2) activeBg else inactiveBg)
        navHistoryBtn.setBackgroundColor(if (pageIndex == 3) activeBg else inactiveBg)
        navProfileBtn.setBackgroundColor(if (pageIndex == 4) activeBg else inactiveBg)

        // 🩺 樂齡模式專屬：每天首次進入「➕ 新增今日訓練」自動彈出 3 秒安全快篩
        if (pageIndex == 2 && isSeniorMode && StorageManager.hasCompletedOnboarding(this)) {
            if (!StorageManager.hasCompletedSafetyCheckToday(this) && safetyCheckOverlay.visibility != View.VISIBLE) {
                showSafetyCheckOverlay()
            }
        }
    }

    // ==========================================
    // 3. 頁面一 (⏱️)：🔊 語音教練開關 + 組間休息計時器 + 節奏器 + 🪑 30秒坐站自測
    // ==========================================
    private fun initTimerAndTempoPage() {
        val switchVoiceCoach = findViewById<Switch>(R.id.switchVoiceCoach)
        isProgrammaticSwitchChange = true
        switchVoiceCoach.isChecked = isVoiceCoachEnabled
        isProgrammaticSwitchChange = false

        switchVoiceCoach.setOnCheckedChangeListener { _, isChecked ->
            if (isProgrammaticSwitchChange) return@setOnCheckedChangeListener
            isVoiceCoachEnabled = isChecked
            StorageManager.setVoiceCoachEnabled(this, isChecked)
            playClickSound()
            if (isChecked) {
                speakCoach("語音教練已開啟")
                Toast.makeText(this, "🔊 已開啟語音教練播報", Toast.LENGTH_SHORT).show()
            } else {
                textToSpeech?.stop()
                Toast.makeText(this, "🔇 已靜音語音播報", Toast.LENGTH_SHORT).show()
            }
        }

        // A. 組間休息計時器
        val etRestSeconds = findViewById<EditText>(R.id.etRestSeconds)
        val tvTimerDisplay = findViewById<TextView>(R.id.tvTimerDisplay)
        val btnTimerStart = findViewById<Button>(R.id.btnTimerStart)
        val btnTimerReset = findViewById<Button>(R.id.btnTimerReset)

        fun updateTimerText(seconds: Int) {
            val mins = seconds / 60
            val secs = seconds % 60
            tvTimerDisplay.text = String.format(Locale.US, "%02d:%02d", mins, secs)
        }

        val quickButtons = mapOf(
            R.id.btnSec30 to 30,
            R.id.btnSec60 to 60,
            R.id.btnSec90 to 90,
            R.id.btnSec120 to 120
        )
        for ((btnId, sec) in quickButtons) {
            findViewById<Button>(btnId).setOnClickListener {
                if (!isTimerRunning) {
                    playClickSound()
                    etRestSeconds.setText(sec.toString())
                    timeLeftInSeconds = sec
                    updateTimerText(timeLeftInSeconds)
                }
            }
        }

        etRestSeconds.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                if (!isTimerRunning) {
                    val customSec = s.toString().toIntOrNull() ?: 60
                    if (customSec > 0) {
                        timeLeftInSeconds = customSec
                        updateTimerText(timeLeftInSeconds)
                    }
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        btnTimerStart.setOnClickListener {
            if (isTimerRunning) return@setOnClickListener

            val inputSec = etRestSeconds.text.toString().toIntOrNull() ?: 60
            if (0 >= timeLeftInSeconds) timeLeftInSeconds = inputSec

            isTimerRunning = true
            btnTimerStart.text = "休息中..."
            playClickSound()
            triggerVibration(50)
            speakCoach("開始休息 $timeLeftInSeconds 秒")

            countDownTimer = object : CountDownTimer(timeLeftInSeconds * 1000L, 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    timeLeftInSeconds = (millisUntilFinished / 1000).toInt()
                    updateTimerText(timeLeftInSeconds)
                    if (timeLeftInSeconds in 1..3) {
                        playClickSound()
                        triggerVibration(70)
                        speakCoach("$timeLeftInSeconds")
                    }
                }

                override fun onFinish() {
                    isTimerRunning = false
                    btnTimerStart.text = "開始休息"
                    timeLeftInSeconds = etRestSeconds.text.toString().toIntOrNull() ?: 60
                    updateTimerText(timeLeftInSeconds)
                    playPrSound()
                    triggerVibration(350)

                    val finishVoice = if (isSeniorMode) {
                        "休息時間到，呼吸平穩後準備開始下一組，用力記得吐氣"
                    } else {
                        "休息時間到，準備開始下一組訓練"
                    }
                    speakCoach(finishVoice)

                    showCustomDialog(
                        title = "⏰ 休息時間到！",
                        message = if (isSeniorMode) {
                            "📳 呼吸平穩了嗎？準備開始下一組動作，記得用力時要吐氣喔！"
                        } else {
                            "📳 手機震動提醒：體能與 ATP 已恢復，準備開始下一組訓練吧！"
                        },
                        positiveText = "開練！"
                    )
                }
            }.start()
        }

        btnTimerReset.setOnClickListener {
            countDownTimer?.cancel()
            isTimerRunning = false
            btnTimerStart.text = "開始休息"
            timeLeftInSeconds = etRestSeconds.text.toString().toIntOrNull() ?: 60
            updateTimerText(timeLeftInSeconds)
            textToSpeech?.stop()
            playClickSound()
        }

        // B. 📳 向心／離心肌肥大節奏器 (整合 TTS 語音口令)
        val btnTempoToggle = findViewById<Button>(R.id.btnTempoToggle)
        val btnTempoReset = findViewById<Button>(R.id.btnTempoReset)
        val tvTempoPhase = findViewById<TextView>(R.id.tvTempoPhase)
        val tvTempoReps = findViewById<TextView>(R.id.tvTempoReps)

        btnTempoToggle.setOnClickListener {
            if (isTempoRunning) {
                stopTempoMetronome()
                textToSpeech?.stop()
                btnTempoToggle.text = "▶️ 啟動節奏引導"
                btnTempoToggle.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#17A2B8"))
                tvTempoPhase.text = "⏸️ 節奏器已暫停"
                tvTempoPhase.setTextColor(Color.parseColor("#FF9800"))
            } else {
                startTempoMetronome(tvTempoPhase, tvTempoReps, btnTempoToggle)
            }
        }

        btnTempoReset.setOnClickListener {
            stopTempoMetronome()
            textToSpeech?.stop()
            tempoRepCount = 0
            btnTempoToggle.text = "▶️ 啟動節奏引導"
            btnTempoToggle.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#17A2B8"))
            tvTempoPhase.text = if (isSeniorMode) {
                "準備開始（用力時吐氣 1秒 ➔ 吸氣慢放 3秒）"
            } else {
                "準備開始 (1秒向心 - 1秒頂峰 - 3秒離心)"
            }
            tvTempoPhase.setTextColor(Color.parseColor("#007BFF"))
            tvTempoReps.text = "已完成次數：0 下"
            playClickSound()
        }

        // C. 🪑 30 秒坐站肌力自測 (樂齡模式專用)
        initChairStandTestCard()
    }

    private fun initChairStandTestCard() {
        val tvChairStandTimer = findViewById<TextView>(R.id.tvChairStandTimer)
        val btnStart = findViewById<Button>(R.id.btnChairStandStart)
        val btnReset = findViewById<Button>(R.id.btnChairStandReset)
        val etReps = findViewById<EditText>(R.id.etChairStandReps)
        val btnSave = findViewById<Button>(R.id.btnChairStandSave)

        fun updateChairDisplay(sec: Int) {
            tvChairStandTimer.text = String.format(Locale.US, "00:%02d", sec)
        }

        btnStart.setOnClickListener {
            if (isChairStandRunning) {
                chairStandTimer?.cancel()
                isChairStandRunning = false
                btnStart.text = "▶️ 繼續測驗"
                btnStart.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#28A745"))
                textToSpeech?.stop()
                playClickSound()
                return@setOnClickListener
            }

            if (0 >= chairStandSecondsLeft) chairStandSecondsLeft = 30
            isChairStandRunning = true
            btnStart.text = "⏹️ 暫停測驗"
            btnStart.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#DC3545"))
            playPrSound()
            triggerVibration(100)
            speakCoach("30秒坐站測驗開始，請雙手抱胸，穩穩起立坐下")

            chairStandTimer = object : CountDownTimer(chairStandSecondsLeft * 1000L, 1000L) {
                override fun onTick(millisUntilFinished: Long) {
                    chairStandSecondsLeft = (millisUntilFinished / 1000).toInt()
                    updateChairDisplay(chairStandSecondsLeft)
                    when (chairStandSecondsLeft) {
                        15 -> {
                            playClickSound()
                            speakCoach("剩餘15秒，加油，保持自然呼吸")
                        }
                        3, 2, 1 -> {
                            playClickSound()
                            triggerVibration(70)
                            speakCoach("$chairStandSecondsLeft")
                        }
                    }
                }

                override fun onFinish() {
                    isChairStandRunning = false
                    chairStandSecondsLeft = 30
                    updateChairDisplay(30)
                    btnStart.text = "▶️ 開始 30 秒測驗"
                    btnStart.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#28A745"))
                    playPrSound()
                    triggerVibration(350)
                    speakCoach("時間到，請坐下休息，並在下方輸入剛剛完成的次數")
                    showCustomDialog(
                        title = "🪑 30 秒坐站測驗完成！",
                        message = "辛苦了！請先坐下喘口氣，並在下方輸入您剛剛完成起立坐下的總次數，系統將自動為您評估下肢肌力與防跌等級！",
                        positiveText = "去輸入次數"
                    )
                }
            }.start()
        }

        btnReset.setOnClickListener {
            chairStandTimer?.cancel()
            isChairStandRunning = false
            chairStandSecondsLeft = 30
            updateChairDisplay(30)
            btnStart.text = "▶️ 開始 30 秒測驗"
            btnStart.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#28A745"))
            textToSpeech?.stop()
            playClickSound()
        }

        btnSave.setOnClickListener {
            val reps = etReps.text.toString().trim().toIntOrNull()
            if (reps == null || 0 >= reps) {
                playClickSound()
                showCustomDialog(
                    title = "💡 請輸入完成次數",
                    message = "請在欄位中輸入您 30 秒內完成起立坐下的次數（必須大於 0）！",
                    positiveText = "好"
                )
                return@setOnClickListener
            }

            val profile = StorageManager.loadUserProfile(this)
            val record = HealthAdvisor.evaluateChairStandTest(
                profile = profile,
                reps = reps,
                dateStr = StorageManager.getShortDateStr()
            )
            StorageManager.saveChairStandRecord(this, record)
            etReps.text.clear()
            renderLatestChairStandResult()

            playPrSound()
            triggerVibration(120)
            speakCoach("評級完成，您的結果是，${record.grade}")
            showCustomDialog(
                title = "🪑 測驗結果：${record.grade}",
                message = record.advice,
                positiveText = "我知道了"
            )
        }

        renderLatestChairStandResult()
    }

    private fun renderLatestChairStandResult() {
        val tvResult = findViewById<TextView>(R.id.tvChairStandResult) ?: return
        val latest = StorageManager.loadLatestChairStandRecord(this)
        if (latest == null) {
            tvResult.text = "📋 尚未有坐站自測紀錄（將穩固椅子靠牆，雙手抱胸，計時 30 秒內可完全起立坐下的次數）"
        } else {
            tvResult.text = "📋 最近一次自測 (${latest.dateStr})：30 秒 ${latest.reps} 下｜${latest.grade}\n${latest.advice}"
        }
    }

    private fun startTempoMetronome(tvPhase: TextView, tvReps: TextView, btnToggle: Button) {
        isTempoRunning = true
        tempoTick = 0
        btnToggle.text = "⏹️ 停止節奏引導"
        btnToggle.backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#DC3545"))
        val profile = StorageManager.loadUserProfile(this)
        val useAntiValsalva = isSeniorMode || profile.hasHighBp

        tempoRunnable = object : Runnable {
            override fun run() {
                if (!isTempoRunning) return
                val step = tempoTick % 5
                when (step) {
                    0 -> {
                        tvPhase.text = if (useAntiValsalva) {
                            "🗣️ 用力並大聲吐氣！（數 1）— 切勿憋氣"
                        } else {
                            "🔥 向心發力 (1秒) — 吐氣上推/拉！"
                        }
                        tvPhase.setTextColor(Color.parseColor("#28A745"))
                        playPrSound()
                        triggerVibration(100)
                        speakCoach(if (useAntiValsalva) "用力吐氣" else "發力吐氣")
                    }
                    1 -> {
                        tvPhase.text = if (useAntiValsalva) {
                            "✨ 撐住停留（數 1）— 保持自然呼吸"
                        } else {
                            "⚡ 頂峰收縮 (1秒) — 擠壓目標肌群！"
                        }
                        tvPhase.setTextColor(Color.parseColor("#FF9800"))
                        playClickSound()
                        triggerVibration(60)
                        speakCoach(if (useAntiValsalva) "撐住" else "停留")
                    }
                    2 -> {
                        tvPhase.text = if (useAntiValsalva) {
                            "🌬️ 慢慢吸氣放回（倒數 3 秒）— 動作放慢"
                        } else {
                            "🌊 離心慢放 (倒數 3 秒) — 吸氣控制張力"
                        }
                        tvPhase.setTextColor(Color.parseColor("#007BFF"))
                        playClickSound()
                        speakCoach(if (useAntiValsalva) "慢慢吸氣，三" else "慢放，三")
                    }
                    3 -> {
                        tvPhase.text = if (useAntiValsalva) {
                            "🌬️ 慢慢吸氣放回（倒數 2 秒）— 保護關節"
                        } else {
                            "🌊 離心慢放 (倒數 2 秒) — 穩定不借力"
                        }
                        tvPhase.setTextColor(Color.parseColor("#007BFF"))
                        playClickSound()
                        speakCoach("二")
                    }
                    4 -> {
                        tempoRepCount++
                        tvPhase.text = if (useAntiValsalva) {
                            "🌬️ 慢慢吸氣放回（倒數 1 秒）— 準備下一回！"
                        } else {
                            "🌊 離心慢放 (倒數 1 秒) — 準備下一回！"
                        }
                        tvPhase.setTextColor(Color.parseColor("#007BFF"))
                        tvReps.text = "已完成次數：$tempoRepCount 下"
                        playClickSound()
                        triggerVibration(50)
                        speakCoach("一")
                    }
                }
                tempoTick++
                tempoHandler.postDelayed(this, 1000L)
            }
        }
        tempoHandler.post(tempoRunnable!!)
    }

    private fun stopTempoMetronome() {
        isTempoRunning = false
        tempoRunnable?.let { tempoHandler.removeCallbacks(it) }
    }

    // ==========================================
    // 4. 頁面二 (➕)：🎯 部位快捷標籤智慧推薦 + 🔥 暖身計算器 + 36項動作庫
    // ==========================================
    private fun initAddWorkoutPage() {
        val btnRefreshRecommend = findViewById<Button>(R.id.btnRefreshRecommend)
        val btnCatMachine = findViewById<Button>(R.id.btnCatMachine)
        val btnCatFreeWeight = findViewById<Button>(R.id.btnCatFreeWeight)
        val presetContainer = findViewById<LinearLayout>(R.id.presetContainer)
        val spinnerMuscleGroup = findViewById<Spinner>(R.id.spinnerMuscleGroup)
        val etExerciseName = findViewById<EditText>(R.id.etExerciseName)
        val tvExerciseCue = findViewById<TextView>(R.id.tvExerciseCue)
        val etWeight = findViewById<EditText>(R.id.etWeight)
        val etReps = findViewById<EditText>(R.id.etReps)
        val etSets = findViewById<EditText>(R.id.etSets)
        val tvWarmupCalculator = findViewById<TextView>(R.id.tvWarmupCalculator)
        val sbRpe = findViewById<SeekBar>(R.id.sbRpe)
        val tvRpeLabel = findViewById<TextView>(R.id.tvRpeLabel)
        val btnSubmitWorkout = findViewById<Button>(R.id.btnSubmitWorkout)

        val muscleAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, muscleGroups)
        spinnerMuscleGroup.adapter = muscleAdapter

        etWeight.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val inputW = s.toString().trim().toDoubleOrNull()
                tvWarmupCalculator.text = HealthAdvisor.calculateWarmupPlan(inputW, isSeniorMode)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        sbRpe.max = 9
        sbRpe.progress = 7
        tvRpeLabel.text = HealthAdvisor.getRpeDescription(8, isSeniorMode)
        sbRpe.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                currentRpe = progress + 1
                tvRpeLabel.text = HealthAdvisor.getRpeDescription(currentRpe, isSeniorMode)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                triggerVibration(30)
            }
        })

        fun updateCategoryUI(category: String, autoSelectFirst: Boolean = true) {
            selectedCategory = category
            val isMachine = (category == "固定式器械")

            btnCatMachine.backgroundTintList = android.content.res.ColorStateList.valueOf(
                Color.parseColor(if (isMachine) "#007BFF" else "#6C757D")
            )
            btnCatFreeWeight.backgroundTintList = android.content.res.ColorStateList.valueOf(
                Color.parseColor(if (!isMachine) "#007BFF" else "#6C757D")
            )

            presetContainer.removeAllViews()
            val filteredPresets = HealthAdvisor.getExercisesByCategory(category)

            filteredPresets.forEach { preset ->
                val btn = Button(this).apply {
                    text = preset.name
                    textSize = if (isSeniorMode) 15f else 13f
                    setOnClickListener {
                        etExerciseName.setText(preset.name)
                        spinnerMuscleGroup.setSelection(preset.muscleIndex)
                        tvExerciseCue.text = preset.cue
                        playClickSound()

                        val profile = StorageManager.loadUserProfile(this@MainActivity)
                        val suggestion = HealthAdvisor.checkInjuryRisk(profile, preset.name)
                        if (suggestion != null) {
                            triggerVibration(100)
                            showCustomDialog(
                                title = suggestion.title,
                                message = suggestion.message,
                                positiveText = "換成「${suggestion.alternativeExercise}」",
                                negativeText = "維持原動作"
                            ) {
                                updateCategoryUI(suggestion.alternativeCategory, autoSelectFirst = false)
                                etExerciseName.setText(suggestion.alternativeExercise)
                                spinnerMuscleGroup.setSelection(suggestion.targetMuscleIndex)
                                tvExerciseCue.text = HealthAdvisor.getCueForExercise(suggestion.alternativeExercise)
                                Toast.makeText(
                                    this@MainActivity,
                                    "✅ 已切換為安全替代動作：${suggestion.alternativeExercise}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
                presetContainer.addView(btn)
            }

            if (autoSelectFirst && filteredPresets.isNotEmpty()) {
                val first = filteredPresets.first()
                etExerciseName.setText(first.name)
                spinnerMuscleGroup.setSelection(first.muscleIndex)
                tvExerciseCue.text = first.cue
            }
        }

        refreshCategoryPresetsCallback = {
            updateCategoryUI(selectedCategory, autoSelectFirst = false)
        }

        applyRecommendedPresetCallback = { preset, lastWeight, lastReps ->
            playClickSound()
            triggerVibration(50)
            updateCategoryUI(preset.category, autoSelectFirst = false)
            etExerciseName.setText(preset.name)
            spinnerMuscleGroup.setSelection(preset.muscleIndex)
            tvExerciseCue.text = preset.cue
            if (lastWeight != null && lastReps != null) {
                etWeight.setText(lastWeight.toString())
                etReps.setText(lastReps.toString())
                etSets.text.clear()
                tvWarmupCalculator.text = HealthAdvisor.calculateWarmupPlan(lastWeight, isSeniorMode)
                Toast.makeText(this, "🎯 已帶入「${preset.name}」與上次重量 ($lastWeight kg)，並已算出下方暖身組！", Toast.LENGTH_SHORT).show()
            } else {
                etWeight.text.clear()
                etReps.text.clear()
                etSets.text.clear()
                tvWarmupCalculator.text = HealthAdvisor.calculateWarmupPlan(null, isSeniorMode)
                Toast.makeText(this, "🎯 已帶入「${preset.name}」，請填寫重量、次數與組數！", Toast.LENGTH_SHORT).show()
            }
        }

        btnRefreshRecommend.setOnClickListener {
            playClickSound()
            triggerVibration(40)
            recommendShuffleOffset++
            renderDailyRecommendations()
        }

        btnCatMachine.setOnClickListener {
            playClickSound()
            updateCategoryUI("固定式器械", autoSelectFirst = true)
        }

        btnCatFreeWeight.setOnClickListener {
            playClickSound()
            updateCategoryUI("自由重量", autoSelectFirst = true)
        }

        renderRecommendMuscleTags()
        updateCategoryUI("固定式器械", autoSelectFirst = true)

        btnSubmitWorkout.setOnClickListener {
            val name = etExerciseName.text.toString().trim()
            val weight = etWeight.text.toString().toDoubleOrNull()
            val reps = etReps.text.toString().toIntOrNull()
            val sets = etSets.text.toString().toIntOrNull()
            val muscle = spinnerMuscleGroup.selectedItem.toString()

            if (name.isEmpty() || weight == null || reps == null || sets == null || 0.0 >= weight || 0 >= reps || 0 >= sets) {
                playClickSound()
                showCustomDialog(
                    title = "💡 欄位未填寫完整",
                    message = "請完整填寫動作名稱，且重量、次數與組數皆必須自行填寫並大於 0！",
                    positiveText = "好，去填寫"
                )
                return@setOnClickListener
            }

            val totalVolume = weight * reps * sets
            val isPR = StorageManager.checkIfIsPR(this, name, weight)
            val todayStr = StorageManager.getTodayDateStr()

            val newRecord = WorkoutRecord(
                exerciseName = name,
                weight = weight,
                reps = reps,
                sets = sets,
                totalVolume = totalVolume,
                muscleGroup = muscle,
                isPR = isPR,
                category = selectedCategory,
                dateStr = todayStr,
                rpe = currentRpe
            )
            StorageManager.saveRecord(this, newRecord)

            selectedWorkoutChartExercise = name

            etWeight.text.clear()
            etReps.text.clear()
            etSets.text.clear()
            refreshAllDataViews()

            val profile = StorageManager.loadUserProfile(this)
            val relativeRatio = String.format(Locale.US, "%.2f", weight / max(profile.weightKg, 1.0))

            if (isPR) {
                playPrSound()
                triggerVibration(250)
                val rpeNote = if (currentRpe >= 9) "\n\n⚠️ 偵測到本組疲勞度達 $currentRpe 分，建議下一組將休息時間延長至 120 秒！" else ""
                showCustomDialog(
                    title = "🔥 恭喜突破個人最高紀錄！",
                    message = "你在「$name ($selectedCategory)」創造了全新的最高重量：\n$weight kg × $reps 下 × $sets 組（總容量 ${totalVolume.toInt()} kg）！\n相當於自身體重的 $relativeRatio 倍！$rpeNote",
                    positiveText = if (currentRpe >= 9) "延長休息至120秒" else "太棒了！",
                    negativeText = if (currentRpe >= 9) "維持原秒數" else null
                ) {
                    if (currentRpe >= 9) {
                        setRestTimerTo120Seconds()
                    }
                }
            } else if (currentRpe >= 9) {
                playClickSound()
                triggerVibration(150)
                showCustomDialog(
                    title = "⚡ 高疲勞度 ($currentRpe 分) 恢復提醒",
                    message = "已儲存 $sets 組「$name」！系統偵測到本組非常吃力，是否自動將組間休息計時器延長為 120 秒並跳轉計時？",
                    positiveText = "設為120秒並去計時",
                    negativeText = "不用，繼續紀錄"
                ) {
                    setRestTimerTo120Seconds()
                }
            } else {
                playClickSound()
                triggerVibration(50)
                Toast.makeText(this, "✅ 已儲存：$name ($weight kg × $reps 下 × $sets 組)！", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun renderRecommendMuscleTags() {
        val container = findViewById<LinearLayout>(R.id.recommendMuscleTagContainer) ?: return
        container.removeAllViews()

        val density = resources.displayMetrics.density
        val padH = (14 * density).toInt()
        val padV = (7 * density).toInt()
        val marginR = (8 * density).toInt()

        recommendMuscleTags.forEachIndexed { idx, tag ->
            val isSelected = (tag == selectedRecommendMuscle)
            val labelText = if (tag == "智慧推薦") "✨ 智慧推薦" else tag

            val pillBg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 50f * density
                if (isSelected) {
                    setColor(Color.parseColor("#007BFF"))
                } else {
                    setColor(if (isDarkMode) Color.parseColor("#2E2E2E") else Color.parseColor("#EDF2F7"))
                    setStroke((1 * density).toInt(), if (isDarkMode) Color.parseColor("#444444") else Color.parseColor("#D0D7DE"))
                }
            }

            val tvTag = TextView(this).apply {
                text = labelText
                textSize = if (isSeniorMode) 14.5f else 13f
                setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(
                    when {
                        isSelected -> Color.WHITE
                        isDarkMode -> Color.parseColor("#D0D0D0")
                        else -> Color.parseColor("#444444")
                    }
                )
                background = pillBg
                gravity = Gravity.CENTER
                setPadding(padH, padV, padH, padV)
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (recommendMuscleTags.size - 1 > idx) marginEnd = marginR
                }
                setOnClickListener {
                    if (selectedRecommendMuscle != tag) {
                        selectedRecommendMuscle = tag
                        recommendShuffleOffset = 0
                        playClickSound()
                        triggerVibration(30)
                        renderRecommendMuscleTags()
                        renderDailyRecommendations()
                    }
                }
            }
            container.addView(tvTag)
        }
    }

    private fun renderDailyRecommendations() {
        val tvRecommendReason = findViewById<TextView>(R.id.tvRecommendReason)
        val recommendListContainer = findViewById<LinearLayout>(R.id.recommendListContainer)
        recommendListContainer.removeAllViews()

        val profile = StorageManager.loadUserProfile(this)
        val workouts = StorageManager.loadRecords(this)
        val result = HealthAdvisor.generateDailyRecommendations(
            profile = profile,
            workouts = workouts,
            shuffleOffset = recommendShuffleOffset,
            isSeniorMode = isSeniorMode,
            targetMuscleGroup = selectedRecommendMuscle
        )

        tvRecommendReason.text = result.reasonText

        result.items.forEachIndexed { idx, item ->
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(20, 16, 20, 16)
                setBackgroundColor(if (isDarkMode) Color.parseColor("#2A2A2A") else Color.parseColor("#F8F9FA"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (result.items.size - 1 > idx) bottomMargin = 10
                }
            }

            val historyHint = if (item.lastWeight != null && item.lastReps != null) {
                "上次紀錄：${item.lastWeight} kg × ${item.lastReps} 下（點擊自動帶入並算暖身組）"
            } else {
                "新動作推薦｜安全軌跡訓練"
            }

            val tvItemInfo = TextView(this).apply {
                text = "${idx + 1}. [${item.preset.category}·${item.preset.muscleGroup}] ${item.preset.name}\n$historyHint"
                textSize = if (isSeniorMode) 15.5f else 13.5f
                setTextColor(if (isDarkMode) Color.parseColor("#E0E0E0") else Color.parseColor("#333333"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val btnApply = Button(this).apply {
                text = "帶入"
                textSize = if (isSeniorMode) 14f else 12f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#28A745"))
                setOnClickListener {
                    applyRecommendedPresetCallback?.invoke(item.preset, item.lastWeight, item.lastReps)
                }
            }

            rowLayout.addView(tvItemInfo)
            rowLayout.addView(btnApply)
            recommendListContainer.addView(rowLayout)
        }
    }

    private fun setRestTimerTo120Seconds() {
        if (!isTimerRunning) {
            timeLeftInSeconds = 120
            findViewById<EditText>(R.id.etRestSeconds).setText("120")
            findViewById<TextView>(R.id.tvTimerDisplay).text = "02:00"
        }
        switchPage(1)
    }

    // ==========================================
    // 5. 頁面三 (📊)：日曆熱力圖 + 動態動作成長曲線 + 推拉比 + 歷史紀錄
    // ==========================================
    private fun initHistoryPage() {
        val btnCycleWeeklyGoal = findViewById<Button>(R.id.btnCycleWeeklyGoal)
        btnCycleWeeklyGoal.setOnClickListener {
            playClickSound()
            val currGoal = StorageManager.getWeeklyGoalDays(this)
            val nextGoal = when (currGoal) {
                3 -> 4
                4 -> 5
                else -> 3
            }
            StorageManager.setWeeklyGoalDays(this, nextGoal)
            refreshAllDataViews()
        }

        val chartContainer = findViewById<FrameLayout>(R.id.chartContainer)
        val spinnerChartExercise = findViewById<Spinner>(R.id.spinnerChartExercise)
        val etSearch = findViewById<EditText>(R.id.etSearch)
        val btnClearAll = findViewById<Button>(R.id.btnClearAll)

        weightChartView = WeightChartView(this)
        chartContainer.addView(weightChartView)

        spinnerChartExercise.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val chosen = parent?.getItemAtPosition(position)?.toString()
                if (chosen != null && chosen != "尚無訓練紀錄") {
                    selectedWorkoutChartExercise = chosen
                }
                drawWorkoutChart()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { renderRecordList() }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        btnClearAll.setOnClickListener {
            val records = StorageManager.loadRecords(this)
            if (records.isEmpty()) {
                playClickSound()
                showCustomDialog(
                    title = "📋 尚無紀錄",
                    message = "目前沒有任何歷史訓練紀錄可以清除喔！",
                    positiveText = "知道了"
                )
                return@setOnClickListener
            }

            playClickSound()
            showCustomDialog(
                title = "⚠️ 確認清空全部",
                message = "確定要清空所有歷史訓練紀錄嗎？此動作無法復原！",
                positiveText = "確定清空",
                negativeText = "取消"
            ) {
                StorageManager.clearAllRecords(this)
                selectedWorkoutChartExercise = null
                refreshAllDataViews()
                Toast.makeText(this, "已清空所有歷史紀錄！", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun updateDynamicWorkoutChartSpinner(workouts: List<WorkoutRecord>) {
        val spinner = findViewById<Spinner>(R.id.spinnerChartExercise)
        val distinctExercises = workouts.map { it.exerciseName }.distinct()

        val options = if (distinctExercises.isEmpty()) {
            listOf("尚無訓練紀錄")
        } else {
            distinctExercises
        }

        val currentTarget = if (selectedWorkoutChartExercise != null && distinctExercises.contains(selectedWorkoutChartExercise)) {
            selectedWorkoutChartExercise!!
        } else {
            options.last()
        }

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, options)
        spinner.adapter = adapter
        val targetIndex = options.indexOf(currentTarget)
        if (targetIndex >= 0) {
            spinner.setSelection(targetIndex, false)
        }
        selectedWorkoutChartExercise = currentTarget
        drawWorkoutChart()
    }

    private fun drawWorkoutChart() {
        val spinner = findViewById<Spinner>(R.id.spinnerChartExercise)
        val selectedExercise = spinner.selectedItem?.toString() ?: "尚無訓練紀錄"
        if (selectedExercise == "尚無訓練紀錄") {
            weightChartView.setChartData("尚無訓練紀錄", emptyList(), isDarkMode, "kg")
            return
        }
        val records = StorageManager.loadRecords(this)
        val weights = records
            .filter { it.exerciseName.equals(selectedExercise, ignoreCase = true) }
            .map { it.weight.toFloat() }
        weightChartView.setChartData(selectedExercise, weights, isDarkMode, "kg")
    }

    // ==========================================
    // 6. 頁面四 (👤)：InBody + 高蛋白 + 曲線 + 個人資料 + 👵 樂齡友善模式與 SOS 聯絡人
    // ==========================================
    private fun initProfilePage() {
        val btnToggleInBodyInput = findViewById<Button>(R.id.btnToggleInBodyInput)
        val layoutInBodyInput = findViewById<LinearLayout>(R.id.layoutInBodyInput)
        val etInBodyWeight = findViewById<EditText>(R.id.etInBodyWeight)
        val etInBodySMM = findViewById<EditText>(R.id.etInBodySMM)
        val etInBodyPBF = findViewById<EditText>(R.id.etInBodyPBF)
        val btnSaveInBody = findViewById<Button>(R.id.btnSaveInBody)

        btnToggleInBodyInput.setOnClickListener {
            playClickSound()
            if (layoutInBodyInput.visibility == View.GONE) {
                val profile = StorageManager.loadUserProfile(this)
                etInBodyWeight.setText(profile.weightKg.toString())
                layoutInBodyInput.visibility = View.VISIBLE
                btnToggleInBodyInput.text = "🔼 收合面板"
            } else {
                layoutInBodyInput.visibility = View.GONE
                btnToggleInBodyInput.text = "➕ 紀錄 InBody"
            }
        }

        btnSaveInBody.setOnClickListener {
            val w = etInBodyWeight.text.toString().toDoubleOrNull()
            val smm = etInBodySMM.text.toString().toDoubleOrNull()
            val pbf = etInBodyPBF.text.toString().toDoubleOrNull()

            if (w == null || smm == null || pbf == null || 20.0 >= w || 5.0 >= smm || 2.0 >= pbf) {
                playClickSound()
                showCustomDialog(
                    title = "💡 請輸入完整 InBody 數值",
                    message = "請確認體重、骨骼肌重與體脂率皆已輸入正確數值！",
                    positiveText = "好"
                )
                return@setOnClickListener
            }

            val today = StorageManager.getShortDateStr()
            val oldProfile = StorageManager.loadUserProfile(this)
            StorageManager.saveInBodyRecord(
                this,
                InBodyRecord(
                    dateStr = today,
                    heightCm = oldProfile.heightCm,
                    weightKg = w,
                    smmKg = smm,
                    pbfPercent = pbf
                )
            )
            StorageManager.saveUserProfile(this, oldProfile.copy(weightKg = w))

            layoutInBodyInput.visibility = View.GONE
            btnToggleInBodyInput.text = "➕ 紀錄 InBody"
            etInBodyWeight.text.clear()
            etInBodySMM.text.clear()
            etInBodyPBF.text.clear()

            playPrSound()
            triggerVibration(100)
            applyProfileToApp()
            populateProfilePageInputs()
            refreshAllDataViews()
            showCustomDialog(
                title = "🧬 InBody 數據已更新！",
                message = "系統已同步更新您的個人體重 ($w kg)、骨骼肌重 ($smm kg) 與體脂率 ($pbf%)，並重新繪製下方身體組成趨勢曲線！",
                positiveText = "太棒了"
            )
        }

        val quickProteinFoods = listOf(
            Triple(R.id.btnProteinSoyMilk, "無糖高蛋白豆漿", 20),
            Triple(R.id.btnProteinDrink, "巧克力蛋白飲", 25),
            Triple(R.id.btnProteinBar, "高蛋白棒", 20),
            Triple(R.id.btnProteinYogurt, "希臘式優格", 15),
            Triple(R.id.btnProteinEggs, "茶葉蛋2顆", 14),
            Triple(R.id.btnProteinChicken, "舒肥雞胸肉", 24)
        )

        for ((btnId, foodName, grams) in quickProteinFoods) {
            findViewById<Button>(btnId).setOnClickListener {
                addProteinAndCheckGoal(foodName, grams)
            }
        }

        val etCustomFoodName = findViewById<EditText>(R.id.etCustomFoodName)
        val etCustomFoodProtein = findViewById<EditText>(R.id.etCustomFoodProtein)
        val btnAddCustomProtein = findViewById<Button>(R.id.btnAddCustomProtein)

        btnAddCustomProtein.setOnClickListener {
            val foodName = etCustomFoodName.text.toString().trim()
            val grams = etCustomFoodProtein.text.toString().trim().toIntOrNull()

            if (foodName.isEmpty() || grams == null || 0 >= grams) {
                playClickSound()
                showCustomDialog(
                    title = "💡 請輸入食物名稱與蛋白質克數",
                    message = "例如輸入「牛肉麵」與「25」，系統就會為您加入 25g 至今日進度並記錄在今日清單中！",
                    positiveText = "好，去輸入"
                )
                return@setOnClickListener
            }

            etCustomFoodName.text.clear()
            etCustomFoodProtein.text.clear()
            addProteinAndCheckGoal(foodName, grams)
        }

        findViewById<Button>(R.id.btnProteinReset).setOnClickListener {
            val currentFoods = StorageManager.loadTodayProteinFoods(this)
            if (currentFoods.isEmpty()) {
                playClickSound()
                Toast.makeText(this, "今日尚無蛋白質紀錄可歸零", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            playClickSound()
            showCustomDialog(
                title = "⚠️ 確認全部歸零",
                message = "確定要清空今日所有的蛋白質飲食紀錄嗎？（若只填錯單項，可直接點擊該食物右側的「刪除」按鈕）",
                positiveText = "確定歸零",
                negativeText = "取消"
            ) {
                StorageManager.resetTodayProtein(this)
                refreshAllDataViews()
                Toast.makeText(this, "已清空今日蛋白質飲食紀錄", Toast.LENGTH_SHORT).show()
            }
        }

        val inBodyChartContainer = findViewById<FrameLayout>(R.id.inBodyChartContainer)
        val spinnerInBodyMetric = findViewById<Spinner>(R.id.spinnerInBodyMetric)

        inBodyChartView = WeightChartView(this)
        inBodyChartContainer.addView(inBodyChartView)

        val inBodyChartAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, inBodyChartOptions)
        spinnerInBodyMetric.adapter = inBodyChartAdapter
        spinnerInBodyMetric.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                updateInBodyChartView()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val btnUpdateProfilePage = findViewById<Button>(R.id.btnUpdateProfilePage)
        btnUpdateProfilePage.setOnClickListener {
            val rbEditFemale = findViewById<RadioButton>(R.id.rbEditFemale)
            val age = findViewById<EditText>(R.id.etEditAge).text.toString().trim().toIntOrNull()
            val height = findViewById<EditText>(R.id.etEditHeight).text.toString().trim().toDoubleOrNull()
            val weight = findViewById<EditText>(R.id.etEditWeight).text.toString().trim().toDoubleOrNull()
            val gender = if (rbEditFemale.isChecked) "女" else "男"

            if (age == null || height == null || weight == null || 0 >= age || 50.0 >= height || 20.0 >= weight) {
                playClickSound()
                showCustomDialog(
                    title = "💡 資料格式有誤",
                    message = "請確認年齡、身高與體重皆已輸入合理數值！",
                    positiveText = "好"
                )
                return@setOnClickListener
            }

            val updatedProfile = UserProfile(
                gender = gender,
                age = age,
                heightCm = height,
                weightKg = weight,
                hasBackPain = findViewById<CheckBox>(R.id.cbEditBack).isChecked,
                hasKneePain = findViewById<CheckBox>(R.id.cbEditKnee).isChecked,
                hasShoulderPain = findViewById<CheckBox>(R.id.cbEditShoulder).isChecked,
                hasWristPain = findViewById<CheckBox>(R.id.cbEditWrist).isChecked,
                hasElbowPain = findViewById<CheckBox>(R.id.cbEditElbow).isChecked,
                hasNeckPain = findViewById<CheckBox>(R.id.cbEditNeck).isChecked,
                hasAnklePain = findViewById<CheckBox>(R.id.cbEditAnkle).isChecked,
                hasHighBp = findViewById<CheckBox>(R.id.cbEditHighBp).isChecked
            )

            StorageManager.saveUserProfile(this, updatedProfile)
            StorageManager.syncProfileWithInBody(this, updatedProfile)

            val autoTurnedOnSenior = (age >= 55)
            if (autoTurnedOnSenior) {
                isSeniorMode = true
                StorageManager.setSeniorModeEnabled(this, true)
            }

            playPrSound()
            triggerVibration(100)
            applySeniorModeUI()
            applyProfileToApp()
            populateProfilePageInputs()
            refreshAllDataViews()

            val seniorNotice = if (autoTurnedOnSenior) {
                "\n\n👵 系統偵測到您的年齡為 $age 歲，已自動為您開啟「樂齡友善模式」（若不需要可於本頁最下方開關關閉）。"
            } else {
                ""
            }

            showCustomDialog(
                title = "✅ 個人檔案已更新！",
                message = "您的年齡 (${age}歲)、身高 (${height}cm)、體重 (${weight}kg) 與傷病防護設定已同步更新至上方 InBody 評估、蛋白質目標與智慧推薦引擎！$seniorNotice",
                positiveText = "太棒了"
            )
        }

        // 🆘 緊急聯絡人儲存按鈕 (位於樂齡卡片內)
        val etSosName = findViewById<EditText>(R.id.etSosName)
        val etSosPhone = findViewById<EditText>(R.id.etSosPhone)
        val btnSaveSos = findViewById<Button>(R.id.btnSaveSos)
        btnSaveSos.setOnClickListener {
            val name = etSosName.text.toString().trim()
            val phone = etSosPhone.text.toString().trim()
            if (phone.isEmpty()) {
                playClickSound()
                showCustomDialog(
                    title = "💡 請輸入電話號碼",
                    message = "請填寫緊急聯絡人的電話號碼，方便在需要協助時透過頂部「🆘 緊急聯絡」一鍵撥號！",
                    positiveText = "好"
                )
                return@setOnClickListener
            }
            StorageManager.saveEmergencyContact(this, EmergencyContact(name.ifEmpty { "家人" }, phone))
            playPrSound()
            triggerVibration(60)
            Toast.makeText(this, "🆘 已儲存緊急聯絡人：${name.ifEmpty { "家人" }} ($phone)", Toast.LENGTH_SHORT).show()
        }

        // 👵 樂齡友善模式開關
        val switchSeniorMode = findViewById<Switch>(R.id.switchSeniorMode)
        val btnShareFamilyCard = findViewById<Button>(R.id.btnShareFamilyCard)

        isProgrammaticSwitchChange = true
        switchSeniorMode.isChecked = isSeniorMode
        isProgrammaticSwitchChange = false

        switchSeniorMode.setOnCheckedChangeListener { _, isChecked ->
            if (isProgrammaticSwitchChange) return@setOnCheckedChangeListener
            isSeniorMode = isChecked
            StorageManager.setSeniorModeEnabled(this, isChecked)
            playClickSound()
            triggerVibration(60)
            applySeniorModeUI()
            applyProfileToApp()
            refreshAllDataViews()

            val msg = if (isChecked) {
                "已開啟「👵 樂齡友善模式」！\n\n1. 全站字體放大並轉為白話文\n2. 頂部新增「🆘 緊急聯絡」一鍵求援鈕\n3. 每日進訓練頁提供「🩺 練前 3 秒安全快篩」\n4. 計時頁解鎖「🪑 30 秒坐站肌力自測」\n5. 啟動防憋氣呼吸引導與固定器械推薦"
            } else {
                "已關閉「👵 樂齡友善模式」，恢復標準運動科學介面。"
            }
            showCustomDialog(
                title = if (isChecked) "👵 樂齡友善模式已開啟" else "⚙️ 已切換為標準模式",
                message = msg,
                positiveText = "知道了"
            )
        }

        btnShareFamilyCard.setOnClickListener {
            playPrSound()
            triggerVibration(80)
            val profile = StorageManager.loadUserProfile(this)
            val workouts = StorageManager.loadRecords(this)
            val todayFoods = StorageManager.loadTodayProteinFoods(this)
            val latestChair = StorageManager.loadLatestChairStandRecord(this)
            val shareText = HealthAdvisor.generateFamilyShareCardText(
                profile = profile,
                workouts = workouts,
                todayFoods = todayFoods,
                todayDateStr = StorageManager.getTodayDateStr(),
                latestChairStand = latestChair
            )

            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("FitVaultFamilyCard", shareText))

            showCustomDialog(
                title = "💌 健康平安小卡已複製！",
                message = "$shareText\n\n（文字已自動複製到剪貼簿，點擊下方按鈕可直接傳送給家人或貼到 LINE 群組！）",
                positiveText = "📤 傳送到 LINE / 分享",
                negativeText = "完成"
            ) {
                try {
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        type = "text/plain"
                    }
                    startActivity(Intent.createChooser(sendIntent, "分享今日平安健康小卡"))
                } catch (e: Exception) {
                    Toast.makeText(this, "已複製到剪貼簿，可直接打開 LINE 貼上！", Toast.LENGTH_SHORT).show()
                }
            }
        }

        populateProfilePageInputs()
    }

    // 🔍 樂齡大字體、白話文與專屬元件顯示/隱藏動態切換
    private fun applySeniorModeUI() {
        val tvTempoTitle = findViewById<TextView>(R.id.tvTempoTitle)
        val tvTempoSub = findViewById<TextView>(R.id.tvTempoSub)
        val tvInBodyTitle = findViewById<TextView>(R.id.tvInBodyTitle)
        val tvProteinTitle = findViewById<TextView>(R.id.tvProteinTitle)
        val tvRpeLabel = findViewById<TextView>(R.id.tvRpeLabel)
        val tvWarmupCalculator = findViewById<TextView>(R.id.tvWarmupCalculator)
        val etWeight = findViewById<EditText>(R.id.etWeight)

        // 樂齡專屬元件顯示開關：頂部 SOS 鈕、30 秒坐站測驗卡片、SOS 聯絡人設定區
        findViewById<View>(R.id.btnHeaderSos)?.visibility = if (isSeniorMode) View.VISIBLE else View.GONE
        findViewById<View>(R.id.cardChairStand)?.visibility = if (isSeniorMode) View.VISIBLE else View.GONE
        findViewById<View>(R.id.layoutSosSettings)?.visibility = if (isSeniorMode) View.VISIBLE else View.GONE

        if (!isSeniorMode && isChairStandRunning) {
            chairStandTimer?.cancel()
            isChairStandRunning = false
            chairStandSecondsLeft = 30
            findViewById<TextView>(R.id.tvChairStandTimer)?.text = "00:30"
            findViewById<Button>(R.id.btnChairStandStart)?.text = "▶️ 開始 30 秒測驗"
        }

        if (isSeniorMode) {
            tvTempoTitle.text = "📳 動作慢放與防憋氣呼吸引導"
            tvTempoSub.text = "跟隨語音、震動與聲音：用力時大聲吐氣 1秒 ➔ 慢慢吸氣放回 3秒"
            tvInBodyTitle.text = "🧬 身體肌肉量與防跌健康評估"
            tvProteinTitle.text = "🥛 今日顧肌肉營養補充（豆漿、雞蛋、優格）"
        } else {
            tvTempoTitle.text = "📳 向心／離心肌肥大節奏器"
            tvTempoSub.text = "搭配語音、音效與震動：控制 1秒向心發力 - 1秒頂峰停留 - 3秒離心慢放"
            tvInBodyTitle.text = "🧬 InBody 身體組成與智慧評估"
            tvProteinTitle.text = "🥛 高蛋白補給進度"
        }

        tvRpeLabel.text = HealthAdvisor.getRpeDescription(currentRpe, isSeniorMode)
        val currentInputW = etWeight.text.toString().trim().toDoubleOrNull()
        tvWarmupCalculator.text = HealthAdvisor.calculateWarmupPlan(currentInputW, isSeniorMode)

        updateTtsSpeechRate()
        renderRecommendMuscleTags()
        refreshCategoryPresetsCallback?.invoke()

        val titleSize = if (isSeniorMode) 20f else 17f
        val bodySize = if (isSeniorMode) 15.5f else 13.5f

        val titles = listOf(
            R.id.tvTimerTitle, R.id.tvTempoTitle, R.id.tvChairStandTitle, R.id.tvRecommendTitle,
            R.id.tvAddTitle, R.id.tvCalendarTitle, R.id.tvInBodyTitle, R.id.tvProteinTitle,
            R.id.tvInBodyChartTitle, R.id.tvProfileEditTitle, R.id.tvSeniorCareTitle,
            R.id.tvChartTitle, R.id.tvStatsTitle, R.id.tvHistoryTitle
        )
        titles.forEach { id ->
            findViewById<TextView>(id)?.textSize = titleSize
        }

        val bodyViews = listOf(
            R.id.tvTimerAdvice, R.id.tvTempoSub, R.id.tvChairStandDesc, R.id.tvChairStandResult,
            R.id.tvRecommendReason, R.id.tvInjuryBanner, R.id.tvExerciseCue,
            R.id.tvWarmupCalculator, R.id.tvRpeLabel, R.id.tvInBodyMetrics,
            R.id.tvInBodyAdvice, R.id.tvProteinStatus, R.id.tvPushPullAlert,
            R.id.tvSeniorModeDesc, R.id.tvSosSectionTitle
        )
        bodyViews.forEach { id ->
            findViewById<TextView>(id)?.textSize = bodySize
        }
    }

    private fun updateInBodyChartView() {
        val spinner = findViewById<Spinner>(R.id.spinnerInBodyMetric)
        val selectedMetric = spinner.selectedItem?.toString() ?: "骨骼肌重 (kg)"
        val inBodyList = StorageManager.loadInBodyRecords(this)

        val values = inBodyList.map { rec ->
            when {
                selectedMetric.contains("骨骼肌重") -> rec.smmKg.toFloat()
                selectedMetric.contains("體脂率") -> rec.pbfPercent.toFloat()
                selectedMetric.contains("身高") -> rec.heightCm.toFloat()
                else -> rec.weightKg.toFloat()
            }
        }
        val unit = when {
            selectedMetric.contains("%") -> "%"
            selectedMetric.contains("cm") -> "cm"
            else -> "kg"
        }
        inBodyChartView.setChartData(selectedMetric, values, isDarkMode, unit)
    }

    private fun addProteinAndCheckGoal(foodName: String, grams: Int) {
        playClickSound()
        triggerVibration(50)
        val prevTotal = StorageManager.getTodayProteinTotal(this)
        val updatedTotal = StorageManager.addTodayProteinFood(this, foodName, grams)
        val profile = StorageManager.loadUserProfile(this)
        val target = HealthAdvisor.getRecommendedProteinGrams(profile, StorageManager.loadInBodyRecords(this))

        refreshAllDataViews()

        if (updatedTotal >= target && target > prevTotal) {
            playPrSound()
            triggerVibration(250)
            showCustomDialog(
                title = "🥛 今日蛋白質目標達成！",
                message = "太棒了！加入「$foodName (+${grams}g)」後，您今日已累計攝取 ${updatedTotal}g 蛋白質，完美達成建議的 ${target}g 目標！",
                positiveText = "繼續保持！"
            )
        } else {
            Toast.makeText(this, "🥛 已記錄：$foodName (+${grams}g 蛋白質)", Toast.LENGTH_SHORT).show()
        }
    }

    private fun populateProfilePageInputs() {
        val profile = StorageManager.loadUserProfile(this)
        findViewById<RadioButton>(R.id.rbEditMale).isChecked = (profile.gender == "男")
        findViewById<RadioButton>(R.id.rbEditFemale).isChecked = (profile.gender == "女")
        findViewById<EditText>(R.id.etEditAge).setText(profile.age.toString())
        findViewById<EditText>(R.id.etEditHeight).setText(profile.heightCm.toString())
        findViewById<EditText>(R.id.etEditWeight).setText(profile.weightKg.toString())

        findViewById<CheckBox>(R.id.cbEditBack).isChecked = profile.hasBackPain
        findViewById<CheckBox>(R.id.cbEditKnee).isChecked = profile.hasKneePain
        findViewById<CheckBox>(R.id.cbEditShoulder).isChecked = profile.hasShoulderPain
        findViewById<CheckBox>(R.id.cbEditWrist).isChecked = profile.hasWristPain
        findViewById<CheckBox>(R.id.cbEditElbow).isChecked = profile.hasElbowPain
        findViewById<CheckBox>(R.id.cbEditNeck).isChecked = profile.hasNeckPain
        findViewById<CheckBox>(R.id.cbEditAnkle).isChecked = profile.hasAnklePain
        findViewById<CheckBox>(R.id.cbEditHighBp).isChecked = profile.hasHighBp

        val contact = StorageManager.loadEmergencyContact(this)
        findViewById<EditText>(R.id.etSosName)?.setText(contact.name)
        findViewById<EditText>(R.id.etSosPhone)?.setText(contact.phone)

        isProgrammaticSwitchChange = true
        findViewById<Switch>(R.id.switchSeniorMode).isChecked = isSeniorMode
        isProgrammaticSwitchChange = false
    }

    // ==========================================
    // 7. 全域資料刷新與視覺渲染
    // ==========================================
    private fun refreshAllDataViews() {
        val profile = StorageManager.loadUserProfile(this)
        val inBodyList = StorageManager.loadInBodyRecords(this)
        val workouts = StorageManager.loadRecords(this)
        val todayProteinFoods = StorageManager.loadTodayProteinFoods(this)
        val todayProteinTotal = todayProteinFoods.sumOf { it.grams }

        renderLatestChairStandResult()
        renderRecommendMuscleTags()
        renderDailyRecommendations()
        renderCalendarHeatmapAndGoal(workouts)
        renderProteinProgressAndFoodLog(profile, inBodyList, todayProteinFoods, todayProteinTotal)

        findViewById<TextView>(R.id.tvInBodyMetrics).text =
            HealthAdvisor.formatInBodyMetrics(profile, inBodyList)
        findViewById<TextView>(R.id.tvInBodyAdvice).text =
            HealthAdvisor.generateSmartAdvice(profile, inBodyList, workouts, todayProteinTotal, isSeniorMode)

        findViewById<TextView>(R.id.tvPushPullAlert).text =
            HealthAdvisor.analyzePushPullBalance(workouts)

        updateDynamicWorkoutChartSpinner(workouts)
        updateInBodyChartView()
        renderMuscleStats(workouts)
        renderRecordList()
    }

    private fun renderCalendarHeatmapAndGoal(workouts: List<WorkoutRecord>) {
        val tvWeeklyGoalStatus = findViewById<TextView>(R.id.tvWeeklyGoalStatus)
        val btnCycleWeeklyGoal = findViewById<Button>(R.id.btnCycleWeeklyGoal)
        val pbWeeklyGoal = findViewById<ProgressBar>(R.id.pbWeeklyGoal)
        val heatmapContainer = findViewById<LinearLayout>(R.id.heatmapContainer)

        val goalDays = StorageManager.getWeeklyGoalDays(this)
        btnCycleWeeklyGoal.text = "目標: 每週 ${goalDays} 天"

        heatmapContainer.removeAllViews()
        val sdfFull = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val sdfShort = SimpleDateFormat("MM/dd", Locale.getDefault())
        val dayNames = arrayOf("日", "一", "二", "三", "四", "五", "六")

        var activeDaysCount = 0

        for (offset in 6 downTo 0) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val dateKey = sdfFull.format(cal.time)
            val shortLabel = sdfShort.format(cal.time)
            val dayOfWeekStr = dayNames[cal.get(Calendar.DAY_OF_WEEK) - 1]

            val setsCount = workouts.filter { it.dateStr == dateKey }.sumOf { max(it.sets, 1) }
            if (setsCount > 0) activeDaysCount++

            val cellBgColor = when {
                setsCount >= 8 -> Color.parseColor("#2E7D32")
                setsCount >= 4 -> Color.parseColor("#4CAF50")
                setsCount >= 1 -> Color.parseColor("#81C784")
                isDarkMode -> Color.parseColor("#2A2A2A")
                else -> Color.parseColor("#E9ECEF")
            }

            val textColor = when {
                setsCount >= 1 -> Color.WHITE
                isDarkMode -> Color.parseColor("#AAAAAA")
                else -> Color.parseColor("#666666")
            }

            val cellShape = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 18f
                setColor(cellBgColor)
            }

            val dayColumn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = cellShape
                setPadding(6, 16, 6, 16)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (offset > 0) marginEnd = 8
                }
            }

            val tvDayName = TextView(this).apply {
                text = "週$dayOfWeekStr"
                textSize = 11f
                setTextColor(textColor)
                gravity = Gravity.CENTER
            }

            val tvDate = TextView(this).apply {
                text = shortLabel
                textSize = 10f
                setTextColor(textColor)
                gravity = Gravity.CENTER
            }

            val tvSets = TextView(this).apply {
                text = if (setsCount > 0) "${setsCount}組" else "-"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(textColor)
                gravity = Gravity.CENTER
            }

            dayColumn.addView(tvDayName)
            dayColumn.addView(tvDate)
            dayColumn.addView(tvSets)
            heatmapContainer.addView(dayColumn)
        }

        val percent = min((activeDaysCount * 100) / max(goalDays, 1), 100)
        pbWeeklyGoal.max = 100
        pbWeeklyGoal.progress = percent
        tvWeeklyGoalStatus.text = "🔥 近 7 日訓練達成：$activeDaysCount / $goalDays 天 ($percent%)"
    }

    private fun renderProteinProgressAndFoodLog(
        profile: UserProfile,
        inBodyList: List<InBodyRecord>,
        foodList: List<ProteinFoodItem>,
        todayProteinTotal: Int
    ) {
        val tvProteinStatus = findViewById<TextView>(R.id.tvProteinStatus)
        val pbProtein = findViewById<ProgressBar>(R.id.pbProtein)
        val tvTodayProteinLogTitle = findViewById<TextView>(R.id.tvTodayProteinLogTitle)
        val proteinLogListContainer = findViewById<LinearLayout>(R.id.proteinLogListContainer)

        val target = HealthAdvisor.getRecommendedProteinGrams(profile, inBodyList)
        val percent = min((todayProteinTotal * 100) / max(target, 1), 100)

        pbProtein.max = target
        pbProtein.progress = min(todayProteinTotal, target)
        tvProteinStatus.text = "🥛 今日已補充：${todayProteinTotal}g / 建議目標 ${target}g ($percent%)"

        proteinLogListContainer.removeAllViews()

        if (foodList.isEmpty()) {
            tvTodayProteinLogTitle.text = "📋 今日已攝取蛋白質食物：尚無紀錄"
        } else {
            tvTodayProteinLogTitle.text = "📋 今日已攝取蛋白質食物（共 ${foodList.size} 項 / 合計 ${todayProteinTotal}g）："

            foodList.forEachIndexed { idx, item ->
                val rowLayout = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(20, 14, 20, 14)
                    setBackgroundColor(if (isDarkMode) Color.parseColor("#252525") else Color.parseColor("#F8F9FA"))
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = 10 }
                }

                val tvFoodInfo = TextView(this).apply {
                    text = "${idx + 1}. [${item.timeStr}] ${item.foodName} (+${item.grams}g)"
                    textSize = if (isSeniorMode) 15f else 13.5f
                    setTextColor(if (isDarkMode) Color.parseColor("#E0E0E0") else Color.parseColor("#333333"))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val btnDeleteFood = Button(this).apply {
                    text = "刪除"
                    textSize = 11.5f
                    setTextColor(Color.WHITE)
                    setBackgroundColor(Color.parseColor("#FF4D4D"))
                    setOnClickListener {
                        playClickSound()
                        StorageManager.deleteTodayProteinFoodAt(this@MainActivity, idx)
                        refreshAllDataViews()
                        Toast.makeText(this@MainActivity, "已刪除：${item.foodName} (-${item.grams}g)", Toast.LENGTH_SHORT).show()
                    }
                }

                rowLayout.addView(tvFoodInfo)
                rowLayout.addView(btnDeleteFood)
                proteinLogListContainer.addView(rowLayout)
            }
        }
    }

    private fun renderMuscleStats(records: List<WorkoutRecord>) {
        val container = findViewById<LinearLayout>(R.id.muscleStatsContainer)
        container.removeAllViews()

        val statsMap = mutableMapOf<String, Int>()
        muscleGroups.forEach { statsMap[it] = 0 }

        records.forEach { rec ->
            statsMap[rec.muscleGroup] = (statsMap[rec.muscleGroup] ?: 0) + max(rec.sets, 1)
        }

        for (row in 0..1) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
            }

            for (col in 0..2) {
                val groupName = muscleGroups[row * 3 + col]
                val count = statsMap[groupName] ?: 0

                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(16, 24, 16, 24)
                    setBackgroundColor(if (isDarkMode) Color.parseColor("#2A2A2A") else Color.parseColor("#F8F9FA"))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = if (2 > col) 12 else 0
                    }
                }

                val tvGroup = TextView(this).apply {
                    text = groupName
                    textSize = if (isSeniorMode) 15f else 13f
                    setTextColor(if (isDarkMode) Color.parseColor("#AAAAAA") else Color.parseColor("#666666"))
                    gravity = Gravity.CENTER
                }

                val tvCount = TextView(this).apply {
                    text = "$count 組"
                    textSize = if (isSeniorMode) 20f else 18f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (isDarkMode) Color.parseColor("#90CAF9") else Color.parseColor("#007BFF"))
                    gravity = Gravity.CENTER
                }

                card.addView(tvGroup)
                card.addView(tvCount)
                rowLayout.addView(card)
            }
            container.addView(rowLayout)
        }
    }

    private fun renderRecordList() {
        val listContainer = findViewById<LinearLayout>(R.id.recordListContainer)
        val searchKeyword = findViewById<EditText>(R.id.etSearch).text.toString().trim().lowercase()
        listContainer.removeAllViews()

        val records = StorageManager.loadRecords(this)

        for (i in records.indices.reversed()) {
            val rec = records[i]
            if (searchKeyword.isNotEmpty() && !rec.exerciseName.lowercase().contains(searchKeyword)) {
                continue
            }

            val itemLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(24, 24, 24, 24)
                setBackgroundColor(if (isDarkMode) Color.parseColor("#252525") else Color.parseColor("#F8F9FA"))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = 16 }
            }

            val tvInfo = TextView(this).apply {
                val prBadge = if (rec.isPR) "🔥 PR  " else ""
                val dateBadge = if (rec.dateStr.isNotEmpty()) "${rec.dateStr} | " else ""
                text = "$prBadge$dateBadge[${rec.category}·${rec.muscleGroup}] ${rec.exerciseName}\n${rec.weight} kg × ${rec.reps} reps × ${rec.sets} 組 (總容量: ${rec.totalVolume.toInt()} kg | RPE ${rec.rpe})"
                textSize = if (isSeniorMode) 16f else 14f
                setTextColor(if (isDarkMode) Color.parseColor("#E0E0E0") else Color.parseColor("#333333"))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val btnDelete = Button(this).apply {
                text = "刪除"
                textSize = 12f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#FF4D4D"))
                setOnClickListener {
                    playClickSound()
                    showCustomDialog(
                        title = "🗑️ 刪除訓練紀錄",
                        message = "確定要刪除「${rec.exerciseName} (${rec.weight} kg × ${rec.reps} reps × ${rec.sets} 組)」這筆紀錄嗎？",
                        positiveText = "刪除",
                        negativeText = "取消"
                    ) {
                        StorageManager.deleteRecordAt(this@MainActivity, i)
                        refreshAllDataViews()
                    }
                }
            }

            itemLayout.addView(tvInfo)
            itemLayout.addView(btnDelete)
            listContainer.addView(itemLayout)
        }
    }

    // ==========================================
    // 8. 同步系統顏色模式 (System Dark/Light Mode)
    // ==========================================
    private fun applySystemTheme() {
        updateSystemBarAppearance()

        val headerBar = findViewById<LinearLayout>(R.id.headerBar)
        val bottomNavBar = findViewById<LinearLayout>(R.id.bottomNavBar)
        val tvAppTitle = findViewById<TextView>(R.id.tvAppTitle)
        val tvInBodyAdvice = findViewById<TextView>(R.id.tvInBodyAdvice)
        val tvInjuryBanner = findViewById<TextView>(R.id.tvInjuryBanner)
        val tvExerciseCue = findViewById<TextView>(R.id.tvExerciseCue)
        val tvWarmupCalculator = findViewById<TextView>(R.id.tvWarmupCalculator)
        val tvPushPullAlert = findViewById<TextView>(R.id.tvPushPullAlert)
        val tvRecommendReason = findViewById<TextView>(R.id.tvRecommendReason)
        val tvChairStandResult = findViewById<TextView>(R.id.tvChairStandResult)
        val tvAccountSyncStatus = findViewById<TextView>(R.id.tvAccountSyncStatus)
        val switchSeniorMode = findViewById<Switch>(R.id.switchSeniorMode)
        val switchVoiceCoach = findViewById<Switch>(R.id.switchVoiceCoach)

        val bgColor = if (isDarkMode) Color.parseColor("#121212") else Color.parseColor("#F4F4F9")
        val cardColor = if (isDarkMode) Color.parseColor("#1E1E1E") else Color.parseColor("#FFFFFF")
        val primaryTextColor = if (isDarkMode) Color.parseColor("#E0E0E0") else Color.parseColor("#333333")
        val secondaryTextColor = if (isDarkMode) Color.parseColor("#AAAAAA") else Color.parseColor("#555555")
        val hintTextColor = if (isDarkMode) Color.parseColor("#777777") else Color.parseColor("#999999")

        rootContainer.setBackgroundColor(cardColor)
        rootLayout.setBackgroundColor(bgColor)
        headerBar.setBackgroundColor(cardColor)
        bottomNavBar.setBackgroundColor(cardColor)
        tvAppTitle.setTextColor(primaryTextColor)
        switchSeniorMode.setTextColor(primaryTextColor)
        switchVoiceCoach?.setTextColor(primaryTextColor)

        fun createRoundedCardDrawable(): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 36f
                setColor(if (isDarkMode) Color.parseColor("#252525") else Color.parseColor("#FFFFFF"))
                setStroke(2, if (isDarkMode) Color.parseColor("#444444") else Color.parseColor("#E0E0E0"))
            }
        }

        dialogCard.background = createRoundedCardDrawable()
        onboardingCard.background = createRoundedCardDrawable()
        safetyCheckCard.background = createRoundedCardDrawable()
        accountCard.background = createRoundedCardDrawable()

        tvDialogTitle.setTextColor(primaryTextColor)
        tvDialogMessage.setTextColor(secondaryTextColor)

        findViewById<TextView>(R.id.tvOnboardingTitle)?.setTextColor(primaryTextColor)
        findViewById<TextView>(R.id.tvOnboardingSub)?.setTextColor(secondaryTextColor)
        findViewById<TextView>(R.id.tvInjurySectionTitle)?.setTextColor(primaryTextColor)
        findViewById<TextView>(R.id.tvEditInjuryTitle)?.setTextColor(primaryTextColor)
        findViewById<TextView>(R.id.tvSafetyTitle)?.setTextColor(primaryTextColor)
        findViewById<TextView>(R.id.tvSafetySub)?.setTextColor(secondaryTextColor)
        findViewById<TextView>(R.id.tvAccountName)?.setTextColor(primaryTextColor)
        findViewById<TextView>(R.id.tvAccountEmail)?.setTextColor(secondaryTextColor)

        val checkBoxes = listOf(
            R.id.cbInjuryBack, R.id.cbInjuryKnee, R.id.cbInjuryShoulder, R.id.cbInjuryWrist,
            R.id.cbInjuryElbow, R.id.cbInjuryNeck, R.id.cbInjuryAnkle, R.id.cbInjuryHighBp,
            R.id.rbMale, R.id.rbFemale,
            R.id.cbEditBack, R.id.cbEditKnee, R.id.cbEditShoulder, R.id.cbEditWrist,
            R.id.cbEditElbow, R.id.cbEditNeck, R.id.cbEditAnkle, R.id.cbEditHighBp,
            R.id.rbEditMale, R.id.rbEditFemale,
            R.id.cbSafetyDizzy, R.id.cbSafetyMissedMed, R.id.cbSafetyTired
        )
        checkBoxes.forEach { id ->
            findViewById<TextView>(id)?.setTextColor(primaryTextColor)
        }

        val infoBg = if (isDarkMode) Color.parseColor("#102A3A") else Color.parseColor("#E8F4FD")
        val infoText = if (isDarkMode) Color.parseColor("#90CAF9") else Color.parseColor("#0C5460")
        val warnBg = if (isDarkMode) Color.parseColor("#332701") else Color.parseColor("#FFF3CD")
        val warnText = if (isDarkMode) Color.parseColor("#FFD54F") else Color.parseColor("#856404")

        tvInBodyAdvice.setBackgroundColor(infoBg)
        tvInBodyAdvice.setTextColor(infoText)

        tvExerciseCue.setBackgroundColor(infoBg)
        tvExerciseCue.setTextColor(infoText)

        tvPushPullAlert.setBackgroundColor(infoBg)
        tvPushPullAlert.setTextColor(infoText)

        tvRecommendReason.setBackgroundColor(infoBg)
        tvRecommendReason.setTextColor(infoText)

        tvChairStandResult?.setBackgroundColor(infoBg)
        tvChairStandResult?.setTextColor(infoText)

        tvAccountSyncStatus?.setBackgroundColor(infoBg)
        tvAccountSyncStatus?.setTextColor(infoText)

        tvInjuryBanner.setBackgroundColor(warnBg)
        tvInjuryBanner.setTextColor(warnText)

        tvWarmupCalculator.setBackgroundColor(warnBg)
        tvWarmupCalculator.setTextColor(warnText)

        val cards = listOf(
            R.id.cardVoiceCoach, R.id.cardTimer, R.id.cardTempo, R.id.cardChairStand,
            R.id.cardSmartRecommend, R.id.cardAddWorkout, R.id.cardCalendarHeatmap,
            R.id.cardInBody, R.id.cardProteinTracker, R.id.cardInBodyChart,
            R.id.cardProfileEdit, R.id.cardSeniorCare, R.id.cardChart,
            R.id.cardMuscleStats, R.id.cardHistoryList
        )
        cards.forEach { id ->
            findViewById<View>(id)?.setBackgroundColor(cardColor)
        }

        val titles = listOf(
            R.id.tvTimerTitle, R.id.tvTempoTitle, R.id.tvChairStandTitle, R.id.tvRecommendTitle,
            R.id.tvAddTitle, R.id.tvCalendarTitle, R.id.tvInBodyTitle, R.id.tvProteinTitle,
            R.id.tvInBodyChartTitle, R.id.tvProfileEditTitle, R.id.tvSeniorCareTitle,
            R.id.tvChartTitle, R.id.tvStatsTitle, R.id.tvHistoryTitle
        )
        titles.forEach { id ->
            findViewById<TextView>(id)?.setTextColor(primaryTextColor)
        }

        val labels = listOf(
            R.id.tvRestLabel, R.id.tvSecUnit, R.id.tvTempoSub, R.id.tvTempoReps,
            R.id.tvChairStandDesc, R.id.tvCategoryStepLabel, R.id.tvPresetLabel, R.id.tvRpeLabel,
            R.id.tvMuscleLabel, R.id.tvExerciseLabel, R.id.tvWeightLabel,
            R.id.tvRepsLabel, R.id.tvSetsLabel, R.id.tvInBodyMetrics, R.id.tvWeeklyGoalStatus,
            R.id.tvProteinStatus, R.id.tvQuickProteinLabel, R.id.tvCustomProteinLabel,
            R.id.tvTodayProteinLogTitle, R.id.tvSeniorModeDesc, R.id.tvSosSectionTitle
        )
        labels.forEach { id ->
            findViewById<TextView>(id)?.setTextColor(secondaryTextColor)
        }

        val inputs = listOf(
            R.id.etRestSeconds, R.id.etChairStandReps, R.id.etExerciseName, R.id.etWeight,
            R.id.etReps, R.id.etSets, R.id.etSearch,
            R.id.etProfileAge, R.id.etProfileHeight, R.id.etProfileWeight,
            R.id.etInBodyWeight, R.id.etInBodySMM, R.id.etInBodyPBF,
            R.id.etCustomFoodName, R.id.etCustomFoodProtein,
            R.id.etEditAge, R.id.etEditHeight, R.id.etEditWeight,
            R.id.etSosName, R.id.etSosPhone
        )
        inputs.forEach { id ->
            findViewById<EditText>(id)?.apply {
                setTextColor(primaryTextColor)
                setHintTextColor(hintTextColor)
            }
        }

        renderRecommendMuscleTags()
        updateAccountAvatarUI()
    }

    // ==========================================
    // 9. 原生合成音效與 📳 硬體震動引擎
    // ==========================================
    private fun playClickSound() {
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 60)
            toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun playPrSound() {
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 90)
            toneGen.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 300)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun triggerVibration(durationMs: Long) {
        try {
            window.decorView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(durationMs)
                }
            }
        } catch (e: Exception) {
            // 安全退回系統觸覺回饋
        }
    }
}