package com.group2.fitvault

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object HealthAdvisor {

    // 36 項動作庫：22 項固定式器械與纜繩 + 14 項自由重量（六大肌群各 6 項）
    val exerciseLibrary = listOf(
        // ==========================================
        // ⚙️ 固定式器械與纜繩 (22 項)
        // ==========================================
        ExercisePreset(
            name = "坐姿推胸機",
            category = "固定式器械",
            muscleGroup = "胸部",
            muscleIndex = 0,
            cue = "💡 發力提示：肩胛骨後收貼緊椅背，握把對準下胸位置，吐氣向前推起，手肘微彎不鎖死。"
        ),
        ExercisePreset(
            name = "史密斯上斜臥推",
            category = "固定式器械",
            muscleGroup = "胸部",
            muscleIndex = 0,
            cue = "💡 發力提示：長凳調至 30~45 度，槓鈴下放至鎖骨下方上胸處，穩定推起強化上胸飽滿度。"
        ),
        ExercisePreset(
            name = "蝴蝶機夾胸",
            category = "固定式器械",
            muscleGroup = "胸部",
            muscleIndex = 0,
            cue = "💡 發力提示：手肘微彎固定，想像雙手環抱大樹往內收攏胸大肌，吐氣內夾 1 秒、吸氣慢放 3 秒。"
        ),
        ExercisePreset(
            name = "滑輪下拉",
            category = "固定式器械",
            muscleGroup = "背部",
            muscleIndex = 1,
            cue = "💡 發力提示：挺胸微後傾，想像手肘往身體兩側口袋方向下壓，避免聳肩與二頭肌代償。"
        ),
        ExercisePreset(
            name = "坐姿划船機",
            category = "固定式器械",
            muscleGroup = "背部",
            muscleIndex = 1,
            cue = "💡 發力提示：胸部貼穩靠墊，先啟動肩胛骨後收再帶動手肘向後拉，頂峰停留 1 秒感受背肌收縮。"
        ),
        ExercisePreset(
            name = "直臂滑輪下拉",
            category = "固定式器械",
            muscleGroup = "背部",
            muscleIndex = 1,
            cue = "💡 發力提示：手肘保持微彎固定，純粹以肩關節伸展將橫桿壓至大腿前側，孤立刺激背闊肌。"
        ),
        ExercisePreset(
            name = "器械腿推舉",
            category = "固定式器械",
            muscleGroup = "腿部",
            muscleIndex = 2,
            cue = "💡 發力提示：下背緊貼椅墊不可懸空，雙腳與肩同寬推起踏板，頂端膝蓋保持微彎不鎖死。"
        ),
        ExercisePreset(
            name = "坐姿腿伸展機",
            category = "固定式器械",
            muscleGroup = "腿部",
            muscleIndex = 2,
            cue = "💡 發力提示：雙手握穩兩側握把，吐氣向上踢直雙腿並在頂端停留 1 秒，集中訓練股四頭肌保護膝蓋。"
        ),
        ExercisePreset(
            name = "俯臥腿後勾機",
            category = "固定式器械",
            muscleGroup = "腿部",
            muscleIndex = 2,
            cue = "💡 發力提示：骨盆緊貼墊子不抬臀，吐氣將滾筒往臀部方向勾起，離心階段慢放控制腿後側張力。"
        ),
        ExercisePreset(
            name = "器械肩推機",
            category = "固定式器械",
            muscleGroup = "肩部",
            muscleIndex = 3,
            cue = "💡 發力提示：背部貼穩靠墊，核心收緊不拱腰，吐氣向上推起握把，下放至約與耳朵同高。"
        ),
        ExercisePreset(
            name = "蝴蝶機反向飛鳥",
            category = "固定式器械",
            muscleGroup = "肩部",
            muscleIndex = 3,
            cue = "💡 發力提示：面向椅背坐穩，肩部下沉不聳肩，用手肘帶動雙臂往後展開，強化後三角肌改善圓肩。"
        ),
        ExercisePreset(
            name = "器械側平舉機",
            category = "固定式器械",
            muscleGroup = "肩部",
            muscleIndex = 3,
            cue = "💡 發力提示：背部貼穩靠墊，肩胛下沉不聳肩，以手肘帶動靠墊向兩側抬起至與肩同高，精準雕塑三角肌中束。"
        ),
        ExercisePreset(
            name = "纜繩臉拉",
            category = "固定式器械",
            muscleGroup = "肩部",
            muscleIndex = 3,
            cue = "💡 發力提示：滑輪調至與臉同高，雙手握繩索往額頭方向拉開並外旋雙肩，強化後三角與旋轉肌袖、有效改善圓肩。"
        ),
        ExercisePreset(
            name = "三頭肌下壓機",
            category = "固定式器械",
            muscleGroup = "手臂",
            muscleIndex = 4,
            cue = "💡 發力提示：上臂夾緊身體兩側固定不動，僅靠前臂往下延伸至手肘打直，集中刺激肱三頭肌。"
        ),
        ExercisePreset(
            name = "二頭肌彎舉機",
            category = "固定式器械",
            muscleGroup = "手臂",
            muscleIndex = 4,
            cue = "💡 發力提示：三頭肌貼緊斜板靠墊，吐氣向上捲起握把，下放時控制速度避免手肘過度伸展。"
        ),
        ExercisePreset(
            name = "纜繩繩索下壓",
            category = "固定式器械",
            muscleGroup = "手臂",
            muscleIndex = 4,
            cue = "💡 發力提示：大臂貼緊身體兩側固定不動，吐氣將繩索向下壓並在底端向兩側撐開，充分擠壓肱三頭肌外側頭。"
        ),
        ExercisePreset(
            name = "纜繩二頭彎舉",
            category = "固定式器械",
            muscleGroup = "手臂",
            muscleIndex = 4,
            cue = "💡 發力提示：滑輪調至最低點，手肘固定於身側不前移，吐氣將橫桿向上捲起，全程維持纜繩張力刺激二頭肌。"
        ),
        ExercisePreset(
            name = "羅馬椅抬腿",
            category = "固定式器械",
            muscleGroup = "核心",
            muscleIndex = 5,
            cue = "💡 發力提示：前臂撐穩、肩部下沉，利用骨盆後傾帶動雙腿上抬，避免身體晃動借力。"
        ),
        ExercisePreset(
            name = "轉體機",
            category = "固定式器械",
            muscleGroup = "核心",
            muscleIndex = 5,
            cue = "💡 發力提示：上半身保持挺直穩定，透過腹內外斜肌控制旋轉行程，切勿用慣性猛烈扭轉腰椎。"
        ),
        ExercisePreset(
            name = "腹部捲腹機",
            category = "固定式器械",
            muscleGroup = "核心",
            muscleIndex = 5,
            cue = "💡 發力提示：吐氣時想像肋骨往骨盆方向捲動收縮腹直肌，下放時保持張力不完全放鬆。"
        ),
        ExercisePreset(
            name = "纜繩跪姿捲腹",
            category = "固定式器械",
            muscleGroup = "核心",
            muscleIndex = 5,
            cue = "💡 發力提示：雙手握繩索固定於頭兩側，臀部固定不動，吐氣時以腹直肌捲曲脊椎將手肘帶向大腿，切勿靠臀部後坐借力。"
        ),
        ExercisePreset(
            name = "纜繩抗旋轉推舉",
            category = "固定式器械",
            muscleGroup = "核心",
            muscleIndex = 5,
            cue = "💡 發力提示：側身對著滑輪站穩、雙手握把置於胸前，吐氣向前推直雙臂並對抗側向拉力不讓軀幹扭轉，保護腰椎並強化深層核心。"
        ),

        // ==========================================
        // 🏋️ 自由重量 (14 項)
        // ==========================================
        ExercisePreset(
            name = "槓鈴臥推",
            category = "自由重量",
            muscleGroup = "胸部",
            muscleIndex = 0,
            cue = "💡 發力提示：肩胛骨後收下沉貼緊臥推椅，槓鈴下放至下胸連線處，前臂保持垂直地面推起。"
        ),
        ExercisePreset(
            name = "啞鈴上斜臥推",
            category = "自由重量",
            muscleGroup = "胸部",
            muscleIndex = 0,
            cue = "💡 發力提示：手肘與身體呈約 45 度夾角避免外展夾擠，吐氣將啞鈴向胸口正上方推聚。"
        ),
        ExercisePreset(
            name = "啞鈴飛鳥",
            category = "自由重量",
            muscleGroup = "胸部",
            muscleIndex = 0,
            cue = "💡 發力提示：手肘維持微彎角度，吸氣向兩側緩慢打開感受胸肌拉伸，吐氣向中間環抱收攏。"
        ),
        ExercisePreset(
            name = "引體向上",
            category = "自由重量",
            muscleGroup = "背部",
            muscleIndex = 1,
            cue = "💡 發力提示：先啟動肩胛下壓再彎曲手肘，將上胸拉向單槓，下放時控制速度避免自由落體。"
        ),
        ExercisePreset(
            name = "傳統硬舉",
            category = "自由重量",
            muscleGroup = "背部",
            muscleIndex = 1,
            cue = "💡 發力提示：槓鈴貼近小腿脛骨，脊椎保持中立位不彎腰，想像雙腳用力將地板往下踩開。"
        ),
        ExercisePreset(
            name = "槓鈴俯身划船",
            category = "自由重量",
            muscleGroup = "背部",
            muscleIndex = 1,
            cue = "💡 發力提示：屈髖俯身約 45 度、核心繃緊保護腰椎，將槓鈴往肚臍方向拉起並夾緊肩胛骨。"
        ),
        ExercisePreset(
            name = "槓鈴深蹲",
            category = "自由重量",
            muscleGroup = "腿部",
            muscleIndex = 2,
            cue = "💡 發力提示：吸氣繃緊核心維持腹內壓，臀部與膝蓋同步啟動下蹲，膝蓋朝向腳尖方向不內夾。"
        ),
        ExercisePreset(
            name = "羅馬尼亞硬舉",
            category = "自由重量",
            muscleGroup = "腿部",
            muscleIndex = 2,
            cue = "💡 發力提示：膝蓋微彎固定，將臀部往後推感受腿後側拉伸，槓鈴貼著大腿下放至小腿中段即推回。"
        ),
        ExercisePreset(
            name = "保加利亞分腿蹲",
            category = "自由重量",
            muscleGroup = "腿部",
            muscleIndex = 2,
            cue = "💡 發力提示：後腳置於長凳上，身體微前傾將重心放在前腳足跟，穩定下蹲深度刺激臀大肌與股四頭。"
        ),
        ExercisePreset(
            name = "啞鈴肩推",
            category = "自由重量",
            muscleGroup = "肩部",
            muscleIndex = 3,
            cue = "💡 發力提示：手肘微朝前約 30 度位於肩胛骨平面，核心收緊不拱腰，吐氣向上推舉。"
        ),
        ExercisePreset(
            name = "啞鈴側平舉",
            category = "自由重量",
            muscleGroup = "肩部",
            muscleIndex = 3,
            cue = "💡 發力提示：肩胛下沉不聳肩，想像手肘帶領手臂向兩側遠方延伸抬起至與肩同高，強化三角肌中束。"
        ),
        ExercisePreset(
            name = "啞鈴二頭彎舉",
            category = "自由重量",
            muscleGroup = "手臂",
            muscleIndex = 4,
            cue = "💡 發力提示：手肘固定於身體兩側不前後擺動，掌心朝上捲起啞鈴，離心階段慢放 3 秒。"
        ),
        ExercisePreset(
            name = "過頭三頭伸展",
            category = "自由重量",
            muscleGroup = "手臂",
            muscleIndex = 4,
            cue = "💡 發力提示：雙手托住啞鈴舉過頭頂，大臂貼近耳朵保持不動，彎曲手肘下放後吐氣向上延伸。"
        ),
        ExercisePreset(
            name = "負重平板支撐",
            category = "自由重量",
            muscleGroup = "核心",
            muscleIndex = 5,
            cue = "💡 發力提示：手肘位於肩膀正下方，收緊臀部與腹肌維持頭、背、臀一直線，切勿塌腰。"
        )
    )

    fun getExercisesByCategory(category: String): List<ExercisePreset> {
        return exerciseLibrary.filter { it.category == category }
    }

    fun getCueForExercise(exerciseName: String): String {
        val found = exerciseLibrary.find { it.name == exerciseName }
        return found?.cue ?: "💡 發力提示：請保持核心穩定，發力時吐氣、回放時吸氣，專注於目標肌群收縮。"
    }

    // 支援一般模式與樂齡白話文模式的疲勞度說明
    fun getRpeDescription(rpe: Int, isSeniorMode: Boolean = false): String {
        if (isSeniorMode) {
            return when (rpe) {
                10 -> "⚡ 今天做起來覺得多喘／多累？（10分：太吃力了，建議馬上休息並減輕重量！）"
                9 -> "⚡ 今天做起來覺得多喘／多累？（9分：非常吃力，建議延長休息時間）"
                8 -> "⚡ 今天做起來覺得多喘／多累？（8分：有一點喘但動作很穩，還能再做 2 下）"
                7 -> "⚡ 今天做起來覺得多喘／多累？（7分：順暢微喘，最適合顧肌肉與防跌的強度！）"
                6 -> "⚡ 今天做起來覺得多喘／多累？（6分：輕鬆舒服，適合活絡筋骨）"
                else -> "⚡ 今天做起來覺得多喘／多累？（$rpe 分：非常輕鬆的暖身強度）"
            }
        }
        return when (rpe) {
            10 -> "⚡ 本組疲勞度 RPE 10：極限力竭（完全無法再做任何一下，建議延長休息！）"
            9 -> "⚡ 本組疲勞度 RPE 9：高度疲勞（頂多只能勉強再做 1 下）"
            8 -> "⚡ 本組疲勞度 RPE 8：標準肌肥大強度（還可保留 2 下餘力）"
            7 -> "⚡ 本組疲勞度 RPE 7：微喘穩定（還可保留 3 下餘力）"
            6 -> "⚡ 本組疲勞度 RPE 6：熱身或輕度控制（還可保留 4 下以上）"
            else -> "⚡ 本組疲勞度 RPE $rpe：輕負荷動作控制與暖身組"
        }
    }

    // ==========================================
    // 🪑 30 秒坐站肌力自測常模評級 (依據 CDC STEADI / Rikli & Jones 高齡常模)
    // ==========================================
    fun evaluateChairStandTest(profile: UserProfile, reps: Int, dateStr: String): ChairStandRecord {
        val isMale = (profile.gender == "男")
        val age = profile.age

        // 跌倒風險警戒門檻 (低於此值代表下肢肌力偏弱，具跌倒風險)
        val riskCutoff = when {
            60 > age -> if (isMale) 15 else 13
            65 > age -> if (isMale) 14 else 12
            70 > age -> if (isMale) 12 else 11
            75 > age -> if (isMale) 12 else 10
            80 > age -> if (isMale) 11 else 10
            85 > age -> if (isMale) 10 else 9
            else -> 8
        }

        // 優良門檻
        val excellentCutoff = riskCutoff + 5

        val (grade, advice) = when {
            reps >= excellentCutoff -> {
                "🌟 下肢肌力優良" to "太棒了！以您 ${age} 歲（${profile.gender}）的標準來看，30 秒完成 $reps 下表現非常出色，下肢穩定度與防跌能力極佳，請繼續保持規律訓練！"
            }
            reps >= riskCutoff -> {
                "✅ 下肢肌力達標（標準範圍）" to "很不錯！30 秒完成 $reps 下符合 ${age} 歲（${profile.gender}）的健康標準（門檻 $riskCutoff 下）。建議每週維持 2~3 次「坐姿腿伸展機」或「器械腿推舉」，讓雙腿更有力！"
            }
            else -> {
                "⚠️ 具跌倒風險（下肢肌力偏弱）" to "貼心提醒：以 ${age} 歲（${profile.gender}）常模標準需達 $riskCutoff 下以上（本次 $reps 下）。建議從輕重量「坐姿腿伸展機」與居家扶椅起立練習開始循序強化大腿肌力，日常上下樓梯請多扶穩扶手！"
            }
        }

        return ChairStandRecord(
            dateStr = dateStr,
            reps = reps,
            grade = grade,
            advice = advice
        )
    }

    // ==========================================
    // 🔥 智慧階梯暖身組計算器 (Warm-up Calculator)
    // ==========================================
    fun calculateWarmupPlan(workingWeight: Double?, isSeniorMode: Boolean = false): String {
        if (workingWeight == null || 0.0 >= workingWeight) {
            return if (isSeniorMode) {
                "🔥 暖身小幫手：在上方輸入「重量」後，系統會自動幫您算出安全的暖身重量喔！"
            } else {
                "🔥 智慧階梯暖身組計算器：輸入上方「重量 (kg)」後，系統將自動為您計算 50% 與 75% 階梯暖身重量與次數"
            }
        }

        if (12.0 >= workingWeight) {
            val halfW = max((workingWeight * 0.5).roundToInt(), 2)
            return "🔥 階梯暖身建議（正式組 ${workingWeight}kg）：\n• 暖身組：先以 ${halfW}kg 輕鬆做 10 下活絡關節與熟悉軌道，休息 60 秒後再開始 ${workingWeight}kg 正式組！"
        }

        val step1Weight = max((workingWeight * 0.5).roundToInt(), 5)
        val step2Weight = max((workingWeight * 0.75).roundToInt(), step1Weight + 2)

        return if (isSeniorMode) {
            "🔥 安全暖身步驟（正式重量 ${workingWeight}kg）：\n1️⃣ 第一步（半重活絡）：先用 $step1Weight kg 慢慢做 10 下\n2️⃣ 第二步（適應重量）：再用 $step2Weight kg 穩穩做 5 下\n➔ 休息不喘後，再開始 $workingWeight kg 正式訓練，保護關節不拉傷！"
        } else {
            "🔥 智慧階梯暖身組建議（目標正式組 ${workingWeight}kg）：\n• 第 1 組（50% 喚醒肌肉）：$step1Weight kg × 10 下\n• 第 2 組（75% 神經適應）：$step2Weight kg × 5 下\n➔ 完成後休息 60~90 秒，再進入 $workingWeight kg 正式組！"
        }
    }

    fun getInjuryBannerText(profile: UserProfile, isSeniorMode: Boolean = false): String {
        val injuries = mutableListOf<String>()
        if (profile.hasBackPain) injuries.add("下背痛")
        if (profile.hasKneePain) injuries.add("膝關節不適")
        if (profile.hasShoulderPain) injuries.add("肩關節不適")
        if (profile.hasWristPain) injuries.add("腕關節不適")
        if (profile.hasElbowPain) injuries.add("手肘不適")
        if (profile.hasNeckPain) injuries.add("頸椎不適")
        if (profile.hasAnklePain) injuries.add("踝關節不適")
        if (profile.hasHighBp) injuries.add("高血壓")

        val seniorTag = if (isSeniorMode) "👵 樂齡防憋氣與護關節模式已啟動｜" else ""

        return if (injuries.isEmpty()) {
            "${seniorTag}✅ 目前無特殊傷病標記，運動時請保持自然呼吸不憋氣"
        } else {
            "${seniorTag}🛡️ 已啟用傷病防護雷達：${injuries.joinToString("、")}"
        }
    }

    // ==========================================
    // 🎯 今日智慧推薦器材引擎 (支援「✨ 智慧推薦」與「指定部位」雙模式)
    // ==========================================
    fun generateDailyRecommendations(
        profile: UserProfile,
        workouts: List<WorkoutRecord>,
        shuffleOffset: Int = 0,
        isSeniorMode: Boolean = false,
        targetMuscleGroup: String = "智慧推薦"
    ): DailyRecommendationResult {
        val safeExercises = exerciseLibrary.filter { checkInjuryRisk(profile, it.name) == null }
        var pool = if (safeExercises.isNotEmpty()) safeExercises else exerciseLibrary

        if (isSeniorMode || profile.hasHighBp) {
            val machines = pool.filter { it.category == "固定式器械" }
            if (machines.isNotEmpty()) pool = machines
        }

        val hasAnyInjury = profile.hasBackPain || profile.hasKneePain || profile.hasShoulderPain ||
                profile.hasWristPain || profile.hasElbowPain || profile.hasNeckPain ||
                profile.hasAnklePain || profile.hasHighBp

        var candidates: List<ExercisePreset>
        val reason: String

        if (targetMuscleGroup != "智慧推薦") {
            val filteredByMuscle = pool.filter { it.muscleGroup == targetMuscleGroup }
            if (filteredByMuscle.isNotEmpty()) {
                candidates = filteredByMuscle
                reason = when {
                    isSeniorMode -> "👵 指定強化【$targetMuscleGroup】：已為您鎖定安全固定式器械並過濾傷病風險，點擊「帶入」即可開練！"
                    hasAnyInjury -> "🛡️ 指定強化【$targetMuscleGroup】：已依您的傷病檔案自動避開高風險動作，推薦以下安全器材！"
                    else -> "🎯 指定強化【$targetMuscleGroup】：已為您篩選專屬訓練器材，點擊「帶入」或右上角「🎲 換一組」自由切換！"
                }
            } else {
                val machineFallback = exerciseLibrary.filter { it.muscleGroup == targetMuscleGroup && it.category == "固定式器械" }
                candidates = if (machineFallback.isNotEmpty()) machineFallback else exerciseLibrary.filter { it.muscleGroup == targetMuscleGroup }
                reason = "⚠️ 指定強化【$targetMuscleGroup】：此部位與您勾選的傷病高度相關，已優先挑選軌道穩定的器械，請務必使用輕重量並注意關節感受！"
            }
        } else {
            val recent3 = workouts.takeLast(3)
            val highFatigue = recent3.isNotEmpty() && (recent3.sumOf { it.rpe } / recent3.size) >= 9

            val allGroups = listOf("胸部", "背部", "腿部", "肩部", "手臂", "核心")
            val groupSets = mutableMapOf<String, Int>()
            allGroups.forEach { groupSets[it] = 0 }

            var pushSets = 0
            var pullSets = 0
            workouts.forEach { rec ->
                val s = max(rec.sets, 1)
                groupSets[rec.muscleGroup] = (groupSets[rec.muscleGroup] ?: 0) + s
                when (rec.muscleGroup) {
                    "胸部" -> pushSets += s
                    "肩部" -> {
                        if (rec.exerciseName.contains("反向飛鳥") || rec.exerciseName.contains("臉拉")) {
                            pullSets += s
                        } else {
                            pushSets += s
                        }
                    }
                    "背部" -> pullSets += s
                }
            }

            val lastMuscleGroup = workouts.lastOrNull()?.muscleGroup
            val targetGroups: List<String>

            if (isSeniorMode) {
                targetGroups = listOf("腿部", "背部", "胸部")
                reason = "👵 樂齡防跌與護肌處方：已全面鎖定安全坐姿「固定式器械」，優先強化下肢股四頭肌與背部支撐力，預防肌少症並保護膝蓋！"
            } else if (workouts.isEmpty()) {
                targetGroups = listOf("胸部", "背部", "核心")
                reason = "💡 初次訓練處方：已根據您的健康檔案過濾傷病風險，推薦從軌跡穩定的大肌群與核心器械開始！"
            } else if (pushSets > pullSets * 1.5 && pushSets >= 3) {
                targetGroups = listOf("背部", "肩部", "核心")
                reason = "⚖️ 體態平衡處方：偵測到近期推類組數高於拉類，今日優先推薦「背部後側鏈與後三角」器材預防圓肩！"
            } else {
                val sortedWeakGroups = allGroups
                    .filter { it != lastMuscleGroup }
                    .sortedBy { groupSets[it] ?: 0 }
                targetGroups = sortedWeakGroups.take(3)
                val fatigueNote = if (highFatigue) "（近期 RPE 較高，已優先為您鎖定安全性高的固定式器械）" else ""
                reason = "🔄 肌群恢復與補強處方：避開剛訓練過的「$lastMuscleGroup」，今日建議針對組數較少的「${targetGroups.take(2).joinToString("、")}」強化$fatigueNote！"
            }

            candidates = pool.filter { it.muscleGroup in targetGroups }
            if (highFatigue || isSeniorMode) {
                val machineOnly = candidates.filter { it.category == "固定式器械" }
                if (machineOnly.size >= 3) candidates = machineOnly
            }
            if (3 > candidates.size) {
                candidates = pool
            }
        }

        val selected = mutableListOf<RecommendedItem>()
        val n = candidates.size
        if (n > 0) {
            val pickCount = min(3, n)
            val startIdx = when {
                n >= 6 -> (shuffleOffset * 3 + (shuffleOffset / 2)) % n
                n == 5 -> (shuffleOffset * 2) % n
                else -> shuffleOffset % n
            }
            for (i in 0 until pickCount) {
                val preset = candidates[(startIdx + i) % n]
                if (selected.none { it.preset.name == preset.name }) {
                    val lastRec = workouts.lastOrNull { it.exerciseName.equals(preset.name, ignoreCase = true) }
                    selected.add(
                        RecommendedItem(
                            preset = preset,
                            lastWeight = lastRec?.weight,
                            lastReps = lastRec?.reps
                        )
                    )
                }
            }
        }

        return DailyRecommendationResult(reasonText = reason, items = selected)
    }

    // ⚖️ 肌力失衡與體態風險預警指標 (僅顯示於「💪 肌群訓練量統計與推拉比」卡片)
    fun analyzePushPullBalance(workouts: List<WorkoutRecord>): String {
        if (workouts.isEmpty()) {
            return "⚖️ 推拉比與體態預警：尚無訓練數據，累積紀錄後系統將自動分析前後鏈肌力平衡。"
        }

        var pushSets = 0
        var pullSets = 0
        var lowerCoreSets = 0

        workouts.forEach { rec ->
            val s = max(rec.sets, 1)
            when (rec.muscleGroup) {
                "胸部" -> pushSets += s
                "肩部" -> {
                    if (rec.exerciseName.contains("反向飛鳥") || rec.exerciseName.contains("臉拉")) {
                        pullSets += s
                    } else {
                        pushSets += s
                    }
                }
                "背部" -> pullSets += s
                "手臂" -> {
                    if (rec.exerciseName.contains("三頭") || rec.exerciseName.contains("下壓")) {
                        pushSets += s
                    } else {
                        pullSets += s
                    }
                }
                "腿部", "核心" -> lowerCoreSets += s
            }
        }

        val ratioStr = if (pullSets == 0) "${pushSets} : 0" else String.format(Locale.US, "%.1f : 1", pushSets.toDouble() / pullSets.toDouble())

        return when {
            pushSets >= 3 && pullSets == 0 -> {
                "⚠️ 【體態風險預警】推拉比 $ratioStr（推 $pushSets 組 / 拉 0 組）\n您目前全數集中於推類肌群，完全缺乏背部拉類訓練！極易導致肩關節內旋與「圓肩駝背（上交叉症候群）」，建議立即加入「坐姿划船機」、「滑輪下拉」或「纜繩臉拉」！"
            }
            pushSets > pullSets * 1.5 && pushSets >= 3 -> {
                "⚠️ 【體態風險預警】推拉比 $ratioStr（推 $pushSets 組 / 拉 $pullSets 組）\n前側推類肌群總組數明顯過高，長期失衡易引發肩夾擠與圓肩體態。建議接下來優先安排「坐姿划船機」或「纜繩臉拉」強化中下斜方肌與後三角！"
            }
            pullSets > pushSets * 1.8 && pullSets >= 4 -> {
                "💡 【肌力平衡提示】推拉比 $ratioStr（推 $pushSets 組 / 拉 $pullSets 組）\n您的背部後側鏈非常強健，可適度補上「坐姿推胸機」或「蝴蝶機夾胸」提升前側胸肩飽滿度。"
            }
            else -> {
                "✅ 【推拉比平衡優良】推拉比 $ratioStr（推 $pushSets 組 / 拉 $pullSets 組 / 下肢核心 $lowerCoreSets 組）\n前後鏈肌群組數發展相當均衡，能有效保護肩關節穩定並維持挺拔體態！"
            }
        }
    }

    // 檢查動作是否觸發 8 大傷病防護規則
    fun checkInjuryRisk(profile: UserProfile, selectedExercise: String): InjurySuggestion? {
        if (profile.hasBackPain && (selectedExercise.contains("硬舉") || selectedExercise.contains("深蹲") || selectedExercise.contains("俯身划船") || selectedExercise.contains("轉體機"))) {
            val isBack = selectedExercise.contains("硬舉") || selectedExercise.contains("划船")
            val alt = if (isBack) "坐姿划船機" else if (selectedExercise.contains("轉體機")) "纜繩抗旋轉推舉" else "器械腿推舉"
            val idx = if (isBack) 1 else if (selectedExercise.contains("轉體機")) 5 else 2
            return InjurySuggestion(
                title = "🛡️ 下背傷病防護提醒",
                message = "系統注意到您勾選了「下背痛」。\n\n進行「$selectedExercise」時腰椎承受較大剪力或旋轉壓力，建議改練穩定支撐的固定式器械「$alt」！",
                alternativeExercise = alt,
                targetMuscleIndex = idx,
                alternativeCategory = "固定式器械"
            )
        }

        if (profile.hasKneePain && (selectedExercise.contains("深蹲") || selectedExercise.contains("分腿蹲") || selectedExercise.contains("腿推舉") || selectedExercise.contains("跪姿"))) {
            val isCore = selectedExercise.contains("跪姿")
            val alt = if (isCore) "腹部捲腹機" else "俯臥腿後勾機"
            val idx = if (isCore) 5 else 2
            return InjurySuggestion(
                title = "🛡️ 膝關節傷病防護提醒",
                message = "系統注意到您勾選了「膝關節不適」。\n\n「$selectedExercise」容易產生較大膝關節壓力，建議改練對膝蓋友善的「$alt」！",
                alternativeExercise = alt,
                targetMuscleIndex = idx,
                alternativeCategory = "固定式器械"
            )
        }

        if (profile.hasShoulderPain && (selectedExercise.contains("槓鈴臥推") || selectedExercise.contains("肩推") || selectedExercise.contains("引體向上"))) {
            val alt = when {
                selectedExercise.contains("臥推") -> "蝴蝶機夾胸"
                selectedExercise.contains("肩推") -> "纜繩臉拉"
                else -> "坐姿划船機"
            }
            val idx = when {
                selectedExercise.contains("臥推") -> 0
                selectedExercise.contains("肩推") -> 3
                else -> 1
            }
            return InjurySuggestion(
                title = "🛡️ 肩關節傷病防護提醒",
                message = "系統注意到您勾選了「肩關節不適」。\n\n「$selectedExercise」容易壓迫肩峰空間，建議切換為對肩關節友善的「$alt」！",
                alternativeExercise = alt,
                targetMuscleIndex = idx,
                alternativeCategory = "固定式器械"
            )
        }

        if (profile.hasWristPain && (selectedExercise.contains("槓鈴臥推") || selectedExercise.contains("啞鈴肩推") || selectedExercise.contains("啞鈴二頭彎舉"))) {
            val alt = if (selectedExercise.contains("肩推")) "器械側平舉機" else "蝴蝶機夾胸"
            val idx = if (selectedExercise.contains("肩推")) 3 else 0
            return InjurySuggestion(
                title = "🛡️ 腕關節傷病防護提醒",
                message = "系統注意到您勾選了「腕關節不適」。\n\n「$selectedExercise」會使手腕承受較大折腕壓力，建議改練免手腕負重的「$alt」！",
                alternativeExercise = alt,
                targetMuscleIndex = idx,
                alternativeCategory = "固定式器械"
            )
        }

        if (profile.hasElbowPain && (selectedExercise.contains("引體向上") || selectedExercise.contains("過頭三頭") || selectedExercise.contains("下壓"))) {
            val alt = "蝴蝶機夾胸"
            return InjurySuggestion(
                title = "🛡️ 手肘傷病防護提醒",
                message = "系統注意到您勾選了「手肘不適」。\n\n「$selectedExercise」需要手肘大量屈伸參與，建議改練單關節器械「$alt」減輕手肘負擔！",
                alternativeExercise = alt,
                targetMuscleIndex = 0,
                alternativeCategory = "固定式器械"
            )
        }

        if (profile.hasNeckPain && (selectedExercise.contains("槓鈴深蹲") || selectedExercise.contains("啞鈴肩推"))) {
            val alt = if (selectedExercise.contains("肩推")) "纜繩臉拉" else "器械腿推舉"
            val idx = if (selectedExercise.contains("肩推")) 3 else 2
            return InjurySuggestion(
                title = "🛡️ 頸椎傷病防護提醒",
                message = "系統注意到您勾選了「頸椎不適」。\n\n「$selectedExercise」容易造成斜方肌緊繃或頸椎壓迫，建議改練「$alt」！",
                alternativeExercise = alt,
                targetMuscleIndex = idx,
                alternativeCategory = "固定式器械"
            )
        }

        if (profile.hasAnklePain && (selectedExercise.contains("深蹲") || selectedExercise.contains("分腿蹲") || selectedExercise.contains("硬舉"))) {
            val alt = "坐姿腿伸展機"
            return InjurySuggestion(
                title = "🛡️ 踝關節傷病防護提醒",
                message = "系統注意到您勾選了「踝關節不適」。\n\n站姿負重「$selectedExercise」需要高度足踝穩定度，建議改練坐姿器械「$alt」！",
                alternativeExercise = alt,
                targetMuscleIndex = 2,
                alternativeCategory = "固定式器械"
            )
        }

        return null
    }

    // 計算每日建議蛋白質攝取量
    fun getRecommendedProteinGrams(profile: UserProfile, inBodyList: List<InBodyRecord>): Int {
        val currentWeight = profile.weightKg
        val heightM = max(profile.heightCm / 100.0, 1.0)
        val bmi = currentWeight / (heightM * heightM)
        val multiplier = if (18.5 > bmi) 2.0 else 1.8
        return max((currentWeight * multiplier).toInt(), 50)
    }

    // 格式化個人檔案（第一排：性別｜年齡，換行對齊冒號後第二排：身高｜體重 (BMI)）
    fun formatInBodyMetrics(profile: UserProfile, inBodyList: List<InBodyRecord>): String {
        val heightM = max(profile.heightCm / 100.0, 1.0)
        val currentWeight = profile.weightKg
        val bmi = currentWeight / (heightM * heightM)

        val profileHeader = String.format(
            Locale.US,
            "👤 個人檔案：%s ｜ %d 歲\n\u3000\u3000\u3000\u3000\u3000\u3000 %.0f cm ｜ %.1f kg (BMI: %.1f)",
            profile.gender, profile.age, profile.heightCm, currentWeight, bmi
        )

        if (inBodyList.isEmpty()) {
            return profileHeader
        }

        val latest = inBodyList.last()
        val prev = if (inBodyList.size >= 2) inBodyList[inBodyList.size - 2] else null

        fun formatDelta(curr: Double, old: Double?, unit: String): String {
            if (old == null) return ""
            val diff = curr - old
            return when {
                diff > 0.05 -> String.format(Locale.US, " ⬆️+%.1f%s", diff, unit)
                -0.05 > diff -> String.format(Locale.US, " ⬇️%.1f%s", diff, unit)
                else -> " 持平"
            }
        }

        val smmDelta = formatDelta(latest.smmKg, prev?.smmKg, "kg")
        val pbfDelta = formatDelta(latest.pbfPercent, prev?.pbfPercent, "%")

        return String.format(
            Locale.US,
            "%s\n📅 InBody (%s)：骨骼肌 %.1f kg%s ｜ 體脂率 %.1f %%%s",
            profileHeader, latest.dateStr,
            latest.smmKg, smmDelta,
            latest.pbfPercent, pbfDelta
        )
    }

    // 產生 AI 智慧健身方向評估報告
    fun generateSmartAdvice(
        profile: UserProfile,
        inBodyList: List<InBodyRecord>,
        workouts: List<WorkoutRecord>,
        todayProtein: Int,
        isSeniorMode: Boolean = false
    ): String {
        val heightM = max(profile.heightCm / 100.0, 1.0)
        val currentWeight = profile.weightKg
        val bmi = currentWeight / (heightM * heightM)
        val targetProtein = getRecommendedProteinGrams(profile, inBodyList)

        val latestPbf = inBodyList.lastOrNull()?.pbfPercent ?: if (profile.gender == "男") 16.0 else 23.0
        val latestSmm = inBodyList.lastOrNull()?.smmKg ?: (currentWeight * 0.42)
        val smmRatio = (latestSmm / max(currentWeight, 1.0)) * 100.0
        val smi = latestSmm / (heightM * heightM)

        val legSets = workouts.filter { it.muscleGroup == "腿部" }.sumOf { max(it.sets, 1) }

        val sb = StringBuilder()
        if (isSeniorMode) {
            sb.append("👵 【樂齡肌少症預防與防跌健康評估】\n")
            val lowSmmThreshold = if (profile.gender == "男") 38.0 else 33.0
            if (lowSmmThreshold > smmRatio) {
                sb.append("• 肌少症篩檢預警：您的骨骼肌比例 (${String.format(Locale.US, "%.1f", smmRatio)}% / 指數 ${String.format(Locale.US, "%.1f", smi)}) 偏低，建議每週進行 2~3 次坐姿器械阻力訓練以留住肌肉量。\n")
            } else {
                sb.append("• 肌肉量維持優良：您的骨骼肌比例 (${String.format(Locale.US, "%.1f", smmRatio)}%) 維持良好，是保護關節與維持行動力的關鍵！\n")
            }

            if (3 > legSets) {
                sb.append("• 防跌倒下肢建議：近期腿部訓練較少（目前 $legSets 組），人體有 70% 肌肉集中在下半身，推薦多練習「坐姿腿伸展機」與「器械腿推舉」強化大腿肌力，上下樓梯更穩健！\n")
            } else {
                sb.append("• 防跌倒下肢表現：近期已完成 $legSets 組下肢訓練，下肢穩定度極佳，請繼續保持！\n")
            }

            sb.append("• 🫁 防憋氣血壓保護：運動用力時請配合「大聲吐氣」，切勿憋氣（預防努責現象造成血壓瞬間升高）。\n")
        } else {
            sb.append("🎯 【系統智慧健身方向評估】\n")
            when {
                18.5 > bmi -> {
                    sb.append("• 體態方向（增肌增重）：依您目前 ${profile.heightCm.toInt()}cm / ${currentWeight}kg (BMI ${String.format(Locale.US, "%.1f", bmi)}) 評估體重偏輕，建議採取熱量盈餘 +300~400 kcal 並以固定式器械穩定提升肌肉量。\n")
                }
                (profile.gender == "男" && latestPbf > 22.0) || (profile.gender == "女" && latestPbf > 30.0) -> {
                    sb.append("• 體態方向（減脂保肌）：目前體脂率 ($latestPbf%) 偏高，建議維持重訓強度保留骨骼肌，搭配每日 300~500 kcal 熱量赤字。\n")
                }
                40.0 > smmRatio -> {
                    sb.append("• 體態方向（肌肥大強化）：您的骨骼肌佔體重比例 (${String.format(Locale.US, "%.1f", smmRatio)}%) 仍有成長空間，建議以 8~12 RM 穩定提升訓練總容量。\n")
                }
                else -> {
                    sb.append("• 體態方向（高品質增肌）：您的骨骼肌率表現優異 (${String.format(Locale.US, "%.1f", smmRatio)}%)，建議採取漸進式超負荷，持續挑戰個人 PR！\n")
                }
            }
        }

        val remainingProtein = max(targetProtein - todayProtein, 0)
        if (remainingProtein > 0) {
            sb.append("• 營養補給：今日已補充 ${todayProtein}g / 目標 ${targetProtein}g 蛋白質，還差 ${remainingProtein}g，可點擊下方豆漿、雞蛋或優格按鈕輕鬆補足！")
        } else {
            sb.append("• 營養補給：🎉 今日蛋白質營養已達標 (${todayProtein}g / ${targetProtein}g)，肌肉修復效率滿分！")
        }

        return sb.toString()
    }

    // 💌 一鍵產生「今日平安健康訓練報表」文字 (若近期有坐站肌力自測成績也會一併附上)
    fun generateFamilyShareCardText(
        profile: UserProfile,
        workouts: List<WorkoutRecord>,
        todayFoods: List<ProteinFoodItem>,
        todayDateStr: String,
        latestChairStand: ChairStandRecord? = null
    ): String {
        val todayWorkouts = workouts.filter { it.dateStr == todayDateStr }
        val todayProteinTotal = todayFoods.sumOf { it.grams }
        val targetProtein = getRecommendedProteinGrams(profile, emptyList())

        val sdfFull = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        var activeDays = 0
        for (offset in 6 downTo 0) {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -offset)
            val dKey = sdfFull.format(cal.time)
            if (workouts.any { it.dateStr == dKey }) activeDays++
        }

        val workoutSummary = if (todayWorkouts.isEmpty()) {
            "今日為休息恢復日（近 7 日已規律運動 $activeDays 天）"
        } else {
            todayWorkouts.joinToString("\n") { rec ->
                "  ✅ ${rec.exerciseName}：${rec.weight}kg × ${rec.reps}下 × ${rec.sets}組"
            }
        }

        val foodSummary = if (todayFoods.isEmpty()) {
            "尚未記錄今日蛋白質補充"
        } else {
            todayFoods.joinToString("、") { "${it.foodName}(+${it.grams}g)" }
        }

        val chairStandLine = if (latestChairStand != null) {
            "\n🪑 下肢坐站自測 (${latestChairStand.dateStr})：30秒 ${latestChairStand.reps} 下（${latestChairStand.grade}）"
        } else {
            ""
        }

        return "🌟【Fit-Vault 平安健康運動打卡】🌟\n" +
                "📅 日期：$todayDateStr\n" +
                "💪 今日完成運動：\n$workoutSummary\n" +
                "🥛 顧肌肉營養補充：累計 ${todayProteinTotal}g / 目標 ${targetProtein}g\n" +
                "   （明細：$foodSummary）$chairStandLine\n" +
                "🔥 近 7 日已活力運動：$activeDays 天！身體平安健康，請家人放心 ❤️"
    }
}