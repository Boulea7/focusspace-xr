package io.github.boulea7.focusspace.i18n

import io.github.boulea7.focusspace.core.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * All user-visible FocusSpace copy in one bilingual data class (SPEC §9).
 *
 * Every Kotlin UI screen reads a [FocusStrings] bundle via
 * [FocusStringsBank.forLocale]; the Android resource strings files keep only
 * `app_name`. Switching language updates [FocusI18n.language] and the
 * controller's settings StateFlow, so all windows recompose instantly without
 * recreating the Activity.
 *
 * `I18nCompletenessTest` locks the ZH/EN field set parity (including the
 * parameterised lambda keys) and scans the main Kotlin sources for CJK string
 * literals outside this file.
 */
data class FocusStrings(
    // Brand / top bar
    val brandWordmark: String,
    val statsButton: String,
    val statsOpenBadgeDesc: String,
    val langLabelEnglish: String,
    val langLabelChinese: String,
    val settingsButtonDesc: String,
    val coachText: String,
    val coachDismiss: String,
    val keyboardHint: String,

    // Configuration
    val configTitle: String,
    val durationLabel: String,
    val preset25: String,
    val preset50: String,
    val presetCustom: String,
    val roundsLabel: String,
    val roundsUnit: String,
    val longBreakLabel: String,
    val longBreakMinutesLabel: String,
    val customFocusLabel: String,
    val customShortLabel: String,
    val minutesValue: (Int) -> String,
    val nextSessionHint: String,
    /** Compact wide-layout locked-config row while a session is active. */
    val configLockedSummary: (String, Int) -> String,
    val configLockedHint: String,
    /** Compact one-row today progress (completed focus rounds + focused minutes). */
    val todayFocusSummary: (Int, Int) -> String,
    val validationFocusRange: String,
    val validationShortRange: String,

    // Timer phases & controls
    val phaseReady: String,
    val phaseFocus: String,
    val phasePaused: String,
    val phaseShortBreak: String,
    val phaseLongBreak: String,
    val roundLabel: (Int, Int) -> String,
    val cycleLabel: (Int) -> String,
    val startButton: String,
    val pauseButton: String,
    val resumeButton: String,
    val endButton: String,
    val skipBreakButton: String,

    // Breathing
    val breathTitle: String,
    val breathToggleDesc: String,
    val breathModeBox: String,
    val breathMode478: String,
    val breathModeResonant: String,
    val phaseInhale: String,
    val phaseHold: String,
    val phaseExhale: String,

    // Confirm card
    val endConfirmTitle: String,
    val endConfirmBody: (Int, Int) -> String,
    val continueFocusButton: String,
    val endAndRecordButton: String,

    // Completion panels
    val focusCompleteTitle: String,
    val focusCompleteBody: (Int, Int) -> String,
    val breakCompleteTitle: String,
    val breakCompleteBody: String,
    val completionAck: String,

    // Wooden fish
    val fishTitle: String,
    val fishToday: (Int) -> String,
    val fishTotal: (Int) -> String,
    val fishCombo: (Int) -> String,
    val fishTimbreLabel: String,
    val timbreClear: String,
    val timbreDeep: String,
    val timbreBell: String,
    val fishScaleLabel: String,
    val fishScaleMinusDesc: String,
    val fishScalePlusDesc: String,
    val fishTapDesc: (Int) -> String,
    val fishHint: String,
    val fishPlusOne: String,
    val woodfishSoundEnabled: String,
    val fishComboFloat: (Int) -> String,

    // Soundscape
    val soundTitle: String,
    val soundHint: String,
    val channelRain: String,
    val channelBirds: String,
    val channelWind: String,
    val channelWhite: String,
    val channelBrown: String,
    val channelSwitchDesc: (String) -> String,
    val channelVolumeDesc: (String, Int) -> String,

    // Stats window
    val statsTitle: String,
    val statsSubtitle: String,
    val closeWindow: String,
    val statTodayMinutes: String,
    val statTodayTomatoes: String,
    val statStreak: String,
    val statTodayFish: String,
    val weekTitle: String,
    val chartBarDesc: (String, Int) -> String,
    val calendarTitle: String,
    val monthPrevDesc: String,
    val monthNextDesc: String,
    val monthLabel: (Int, Int) -> String,
    val weekdayShort: List<String>,
    /** java.time pattern for recent-record dates in this locale. */
    val datePatternShort: String,
    val calendarLegend: String,
    val recentTitle: String,
    val emptyStats: String,
    val recordFocus: (Int) -> String,
    val recordShortBreak: (Int) -> String,
    val recordLongBreak: (Int) -> String,
    val recordCompletedTag: String,
    val recordEarlyTag: String,
    val recordSkippedTag: String,
    val recordToday: String,
    val recordYesterday: String,

    // Settings subwindow
    val settingsTitle: String,
    val settingsClose: String,
    val languageSection: String,
    val languageZhName: String,
    val languageEnName: String,
    val displaySection: String,
    val reduceTransparency: String,
    val textScaleLabel: String,
    val textStandard: String,
    val textLarge: String,
    val reduceMotion: String,
    val feedbackSection: String,
    val hapticsEnabled: String,
    val cueSoundEnabled: String,
    val cueVolumeLabel: String,
    val timbreSection: String,
    val woodfishTimbreLabel: String,
    val fishScaleLabelSetting: String,
    val breathSection: String,
    val breathDefaultEnabled: String,
    val breathModeLabelSetting: String,
    val dataSection: String,
    val clearStats: String,
    val clearStatsConfirmTitle: String,
    val clearStatsConfirmBody: String,
    val clearStatsConfirmButton: String,
    val clearCancel: String,
    val aboutSection: String,
    val aboutBody: String,
    val settingsBackHint: String,

    // Augment capsule + banners
    val capsuleFocus: (String, Int, Int) -> String,
    val capsulePaused: (String, Int, Int) -> String,
    val capsuleBreak: (String, String) -> String,
    val capsuleReady: (String) -> String,
    val bannerCorrupt: String,
    val bannerRestored: String,
    val bannerUnknownVersion: String,
    val bannerDismiss: String,
)

/** Process-wide language flow; the controller mirrors [FocusSettings.locale] into it. */
object FocusI18n {
    private val _language = MutableStateFlow(AppLanguage.ZH_CN)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    fun setLanguage(language: AppLanguage) {
        _language.value = language
    }

    fun strings(language: AppLanguage): FocusStrings = FocusStringsBank.forLocale(language)
}

/** The two frozen locale bundles and the locale resolver. */
object FocusStringsBank {

    val ZH_CN: FocusStrings = FocusStrings(
        brandWordmark = "FocusSpace 专注舱",
        statsButton = "统计",
        statsOpenBadgeDesc = "统计窗口已打开",
        langLabelEnglish = "EN",
        langLabelChinese = "中",
        settingsButtonDesc = "设置",
        coachText = "注视按钮会高亮，捏合即可操作；敲一敲下面的木鱼试试。",
        coachDismiss = "知道了",
        keyboardHint = "键盘：空格 开始/暂停 · K 敲木鱼 · [ ] 缩放 · S 统计 · G 设置 · Esc 返回",

        configTitle = "番茄配置",
        durationLabel = "时长预设",
        preset25 = "25 / 5",
        preset50 = "50 / 10",
        presetCustom = "自定义",
        roundsLabel = "每多少个专注块后长休",
        roundsUnit = "块",
        longBreakLabel = "长休",
        longBreakMinutesLabel = "长休分钟",
        customFocusLabel = "专注时长（1–120 分钟）",
        customShortLabel = "短休时长（1–30 分钟）",
        minutesValue = { n -> "$n 分钟" },
        nextSessionHint = "计时进行中不可改，新配置下次专注生效",
        configLockedSummary = { preset, rounds -> "番茄配置 · $preset · $rounds 轮" },
        configLockedHint = "进行中锁定",
        todayFocusSummary = { rounds, minutes -> "今日 已完成 $rounds 轮 · 专注 $minutes 分钟" },
        validationFocusRange = "自定义专注时长须在 1–120 分钟之间",
        validationShortRange = "自定义短休时长须在 1–30 分钟之间",

        phaseReady = "准备开始",
        phaseFocus = "专注中",
        phasePaused = "已暂停",
        phaseShortBreak = "短休",
        phaseLongBreak = "长休",
        roundLabel = { current, total -> "第 $current / $total 轮" },
        cycleLabel = { n -> "第 $n 个长休周期" },
        startButton = "开始专注",
        pauseButton = "暂停",
        resumeButton = "继续",
        endButton = "结束",
        skipBreakButton = "跳过休息",

        breathTitle = "呼吸引导",
        breathToggleDesc = "开启呼吸引导（与倒计时并行）",
        breathModeBox = "方块 4-4-4-4",
        breathMode478 = "4-7-8",
        breathModeResonant = "共振 5.5 次/分",
        phaseInhale = "吸气",
        phaseHold = "屏息",
        phaseExhale = "呼气",

        endConfirmTitle = "结束本次专注？",
        endConfirmBody = { minutes, seconds ->
            "已专注 $minutes 分 $seconds 秒，将记入统计。"
        },
        continueFocusButton = "继续专注",
        endAndRecordButton = "结束并记录",

        focusCompleteTitle = "本次专注完成",
        focusCompleteBody = { minutes, round ->
            "$minutes 分钟 · 本轮第 $round 个番茄"
        },
        breakCompleteTitle = "休息结束",
        breakCompleteBody = "休息完成，准备好开始下一个专注块。",
        completionAck = "知道了",

        fishTitle = "电子木鱼",
        fishToday = { n -> "今日 $n 击" },
        fishTotal = { n -> "累计 $n 击" },
        fishCombo = { n -> "连击 x$n" },
        fishTimbreLabel = "音色",
        timbreClear = "清亮",
        timbreDeep = "低沉",
        timbreBell = "引磬轻叮",
        fishScaleLabel = "木鱼大小",
        fishScaleMinusDesc = "缩小木鱼",
        fishScalePlusDesc = "放大木鱼",
        fishTapDesc = { n -> "敲击木鱼，当前今日 $n 次" },
        fishHint = "注视木鱼，捏合或按 K 敲击",
        fishPlusOne = "+1",
        woodfishSoundEnabled = "木鱼音效",
        fishComboFloat = { n -> "连击 x$n" },

        soundTitle = "声景混音",
        soundHint = "五轨可任意叠加，拖动滑块调音量",
        channelRain = "雨",
        channelBirds = "林鸟",
        channelWind = "风",
        channelWhite = "白噪",
        channelBrown = "棕噪",
        channelSwitchDesc = { name -> "开关$name 声景" },
        channelVolumeDesc = { name, percent -> "$name 音量 $percent%" },

        statsTitle = "专注统计",
        statsSubtitle = "与主窗口共享同一状态，实时同步",
        closeWindow = "关闭窗口",
        statTodayMinutes = "今日专注（分钟）",
        statTodayTomatoes = "今日番茄",
        statStreak = "连续打卡（天）",
        statTodayFish = "今日木鱼（击）",
        weekTitle = "近 7 天专注分钟",
        chartBarDesc = { day, minutes -> "$day：$minutes 分钟" },
        calendarTitle = "月历打卡",
        monthPrevDesc = "上个月",
        monthNextDesc = "下个月",
        monthLabel = { year, month -> "$year 年 $month 月" },
        weekdayShort = listOf("一", "二", "三", "四", "五", "六", "日"),
        datePatternShort = "M月d日",
        calendarLegend = "颜色越深当日专注越多，对勾表示当天有 ≥1 分钟有效专注",
        recentTitle = "最近记录",
        emptyStats = "完成第一次专注后，这里会出现统计",
        recordFocus = { minutes -> "$minutes 分钟 · 专注" },
        recordShortBreak = { minutes -> "$minutes 分钟 · 短休" },
        recordLongBreak = { minutes -> "$minutes 分钟 · 长休" },
        recordCompletedTag = "自然完成",
        recordEarlyTag = "提前结束",
        recordSkippedTag = "已跳过",
        recordToday = "今天",
        recordYesterday = "昨天",

        settingsTitle = "设置",
        settingsClose = "关闭",
        languageSection = "语言 / Language",
        languageZhName = "简体中文",
        languageEnName = "English",
        displaySection = "显示与无障碍",
        reduceTransparency = "降低透明度（实底高对比）",
        textScaleLabel = "字号",
        textStandard = "标准",
        textLarge = "大",
        reduceMotion = "减少动效",
        feedbackSection = "触觉与音效",
        hapticsEnabled = "短触觉反馈（仅提交与敲击）",
        cueSoundEnabled = "阶段提示音",
        cueVolumeLabel = "提示音音量",
        timbreSection = "电子木鱼",
        woodfishTimbreLabel = "默认音色（切换时试敲一声）",
        fishScaleLabelSetting = "木鱼缩放",
        breathSection = "休息呼吸引导",
        breathDefaultEnabled = "进入休息时默认开启呼吸引导",
        breathModeLabelSetting = "默认呼吸模式",
        dataSection = "数据",
        clearStats = "清空全部统计",
        clearStatsConfirmTitle = "清空全部统计？",
        clearStatsConfirmBody = "将删除全部专注记录、月历打卡与木鱼计数，且无法恢复；语言与偏好设置保留。",
        clearStatsConfirmButton = "确认清空",
        clearCancel = "取消",
        aboutSection = "关于",
        aboutBody = "FocusSpace 专注舱 v0.1.0\n离线运行 · 无账号 · 无数据收集 · 不申请网络权限\n产品代码 MIT；音频为 CC0 或脚本合成，见 ASSET_CREDITS.md",
        settingsBackHint = "Esc 或手柄 B 按层级返回：设置 → 确认卡 → 主界面",

        capsuleFocus = { mmss, tomatoes, fish ->
            "专注中 $mmss · 今日 $tomatoes 番茄 · $fish 击"
        },
        capsulePaused = { mmss, tomatoes, fish ->
            "已暂停 $mmss · 今日 $tomatoes 番茄 · $fish 击"
        },
        capsuleBreak = { phase, mmss -> "$phase $mmss" },
        capsuleReady = { preset -> "准备就绪 · $preset" },
        bannerCorrupt = "本地记录文件损坏，坏文件已隔离，应用以空库启动",
        bannerRestored = "主记录不可读，已从备份恢复统计",
        bannerUnknownVersion = "本地记录由更新版本写入，当前版本仅可只读查看；升级 FocusSpace 后才能继续记录",
        bannerDismiss = "关闭提示",
    )

    val EN_US: FocusStrings = FocusStrings(
        brandWordmark = "FocusSpace",
        statsButton = "Stats",
        statsOpenBadgeDesc = "Stats window is open",
        langLabelEnglish = "EN",
        langLabelChinese = "中",
        settingsButtonDesc = "Settings",
        coachText = "Look at a control to highlight it, then pinch to activate. Try the wooden fish below.",
        coachDismiss = "Got it",
        keyboardHint = "Keyboard: Space start/pause · K fish · [ ] scale · S stats · G settings · Esc back",

        configTitle = "Pomodoro setup",
        durationLabel = "Duration preset",
        preset25 = "25 / 5",
        preset50 = "50 / 10",
        presetCustom = "Custom",
        roundsLabel = "Focus blocks before a long break",
        roundsUnit = "blocks",
        longBreakLabel = "Long break",
        longBreakMinutesLabel = "Long break minutes",
        customFocusLabel = "Focus length (1–120 min)",
        customShortLabel = "Short break length (1–30 min)",
        minutesValue = { n -> "$n min" },
        nextSessionHint = "Locked while a session runs; new config applies next focus",
        configLockedSummary = { preset, rounds -> "Pomodoro setup · $preset · $rounds rounds" },
        configLockedHint = "Locked while active",
        todayFocusSummary = { rounds, minutes -> "Today $rounds rounds completed · $minutes min focused" },
        validationFocusRange = "Custom focus length must be between 1 and 120 minutes",
        validationShortRange = "Custom short break must be between 1 and 30 minutes",

        phaseReady = "Ready",
        phaseFocus = "Focusing",
        phasePaused = "Paused",
        phaseShortBreak = "Short break",
        phaseLongBreak = "Long break",
        roundLabel = { current, total -> "Round $current / $total" },
        cycleLabel = { n -> "Long-break cycle $n" },
        startButton = "Start focus",
        pauseButton = "Pause",
        resumeButton = "Resume",
        endButton = "End",
        skipBreakButton = "Skip break",

        breathTitle = "Breathing guide",
        breathToggleDesc = "Enable breathing guide (runs alongside the countdown)",
        breathModeBox = "Box 4-4-4-4",
        breathMode478 = "4-7-8",
        breathModeResonant = "Resonant ~5.5/min",
        phaseInhale = "Inhale",
        phaseHold = "Hold",
        phaseExhale = "Exhale",

        endConfirmTitle = "End this focus session?",
        endConfirmBody = { minutes, seconds ->
            "You focused for $minutes min $seconds sec. It will be recorded."
        },
        continueFocusButton = "Continue focus",
        endAndRecordButton = "End and record",

        focusCompleteTitle = "Focus block complete",
        focusCompleteBody = { minutes, round ->
            "$minutes min · tomato #$round this cycle"
        },
        breakCompleteTitle = "Break finished",
        breakCompleteBody = "Break complete. Ready for the next focus block.",
        completionAck = "OK",

        fishTitle = "Wooden fish",
        fishToday = { n -> "$n taps today" },
        fishTotal = { n -> "$n all-time taps" },
        fishCombo = { n -> "Combo x$n" },
        fishTimbreLabel = "Timbre",
        timbreClear = "Clear",
        timbreDeep = "Deep",
        timbreBell = "Bell chime",
        fishScaleLabel = "Fish size",
        fishScaleMinusDesc = "Shrink wooden fish",
        fishScalePlusDesc = "Enlarge wooden fish",
        fishTapDesc = { n -> "Tap the wooden fish; $n taps today" },
        fishHint = "Look at the fish and pinch, or press K",
        fishPlusOne = "+1",
        woodfishSoundEnabled = "Woodfish sound",
        fishComboFloat = { n -> "Combo x$n" },

        soundTitle = "Soundscape mix",
        soundHint = "Mix all five tracks; drag a slider to adjust volume",
        channelRain = "Rain",
        channelBirds = "Forest",
        channelWind = "Wind",
        channelWhite = "White noise",
        channelBrown = "Brown noise",
        channelSwitchDesc = { name -> "Toggle $name soundscape" },
        channelVolumeDesc = { name, percent -> "$name volume $percent%" },

        statsTitle = "Focus statistics",
        statsSubtitle = "Shares one state with the main window, live",
        closeWindow = "Close window",
        statTodayMinutes = "Focus minutes today",
        statTodayTomatoes = "Tomatoes today",
        statStreak = "Day streak",
        statTodayFish = "Fish taps today",
        weekTitle = "Focus minutes · last 7 days",
        chartBarDesc = { day, minutes -> "$day: $minutes min" },
        calendarTitle = "Monthly check-in",
        monthPrevDesc = "Previous month",
        monthNextDesc = "Next month",
        monthLabel = { year, month -> "$month/$year" },
        weekdayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
        datePatternShort = "MMM d",
        calendarLegend = "Darker cells mean more focus minutes; a check marks an active day",
        recentTitle = "Recent sessions",
        emptyStats = "Complete your first focus session and stats will appear here",
        recordFocus = { minutes -> "$minutes min · Focus" },
        recordShortBreak = { minutes -> "$minutes min · Short break" },
        recordLongBreak = { minutes -> "$minutes min · Long break" },
        recordCompletedTag = "Completed",
        recordEarlyTag = "Ended early",
        recordSkippedTag = "Skipped",
        recordToday = "Today",
        recordYesterday = "Yesterday",

        settingsTitle = "Settings",
        settingsClose = "Close",
        languageSection = "Language",
        languageZhName = "简体中文",
        languageEnName = "English",
        displaySection = "Display & accessibility",
        reduceTransparency = "Reduce transparency (solid high contrast)",
        textScaleLabel = "Text size",
        textStandard = "Standard",
        textLarge = "Large",
        reduceMotion = "Reduce motion",
        feedbackSection = "Haptics & sound",
        hapticsEnabled = "Short haptics (commit and fish taps only)",
        cueSoundEnabled = "Stage cue sounds",
        cueVolumeLabel = "Cue volume",
        timbreSection = "Wooden fish",
        woodfishTimbreLabel = "Default timbre (previews one tap)",
        fishScaleLabelSetting = "Fish scale",
        breathSection = "Break breathing guide",
        breathDefaultEnabled = "Enable breathing guide by default during breaks",
        breathModeLabelSetting = "Default breathing mode",
        dataSection = "Data",
        clearStats = "Clear all statistics",
        clearStatsConfirmTitle = "Clear all statistics?",
        clearStatsConfirmBody = "All focus records, calendar check-ins and fish counts will be permanently deleted. Language and preferences are kept.",
        clearStatsConfirmButton = "Clear everything",
        clearCancel = "Cancel",
        aboutSection = "About",
        aboutBody = "FocusSpace v0.1.0\nOffline · No account · No data collection · No network permission\nMIT code; CC0 or script-synthesised audio; see ASSET_CREDITS.md",
        settingsBackHint = "Esc or controller B goes back layer by layer: settings → confirm card → main",

        capsuleFocus = { mmss, tomatoes, fish ->
            "Focus $mmss · $tomatoes tomatoes today · $fish taps"
        },
        capsulePaused = { mmss, tomatoes, fish ->
            "Paused $mmss · $tomatoes tomatoes today · $fish taps"
        },
        capsuleBreak = { phase, mmss -> "$phase $mmss" },
        capsuleReady = { preset -> "Ready · $preset" },
        bannerCorrupt = "The local log was corrupt; the bad file was quarantined and the app started with an empty library",
        bannerRestored = "The main log was unreadable; statistics were restored from backup",
        bannerUnknownVersion = "The local log was written by a newer version; this build can only read it. Upgrade FocusSpace to keep recording",
        bannerDismiss = "Dismiss",
    )

    fun forLocale(locale: AppLanguage): FocusStrings = when (locale) {
        AppLanguage.ZH_CN -> ZH_CN
        AppLanguage.EN_US -> EN_US
    }
}
