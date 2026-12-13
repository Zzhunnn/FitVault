package com.group2.fitvault

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StorageManager {

    private const val PREF_NAME = "FitVaultPrefs"
    private var isImportingFromCloud = false

    fun getTodayDateStr(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    fun getShortDateStr(): String {
        return SimpleDateFormat("MM/dd", Locale.getDefault()).format(Date())
    }

    fun getCurrentTimeStr(): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
    }

    fun hasCompletedOnboarding(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("hasCompletedOnboarding", false)
    }

    fun hasLocalUserData(context: Context): Boolean {
        return hasCompletedOnboarding(context) ||
                loadRecords(context).isNotEmpty() ||
                loadInBodyRecords(context).isNotEmpty()
    }

    private fun triggerAutoCloudSync(context: Context) {
        if (!isImportingFromCloud) {
            CloudSyncManager.pushToCloudIfSignedIn(context)
        }
    }

    // ==========================================
    // ☁️ 雲端同步時間與完整資料打包 / 還原
    // ==========================================
    fun getLastSyncTime(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString("lastCloudSyncTime", "尚未同步") ?: "尚未同步"
    }

    fun setLastSyncTime(context: Context, timeStr: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("lastCloudSyncTime", timeStr)
            .apply()
    }

    fun exportAllDataForCloud(context: Context): Map<String, Any> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val map = mutableMapOf<String, Any>(
            "hasCompletedOnboarding" to prefs.getBoolean("hasCompletedOnboarding", false),
            "seniorModeEnabled" to prefs.getBoolean("seniorModeEnabled", false),
            "voiceCoachEnabled" to prefs.getBoolean("voiceCoachEnabled", true),
            "safetyCheckDate" to (prefs.getString("safetyCheckDate", "") ?: ""),
            "weeklyGoalDays" to prefs.getInt("weeklyGoalDays", 4),
            "inBodyRecords" to (prefs.getString("inBodyRecords", "[]") ?: "[]"),
            "fitVaultRecords" to (prefs.getString("fitVaultRecords", "[]") ?: "[]"),
            "proteinDate" to (prefs.getString("proteinDate", "") ?: ""),
            "proteinFoodList" to (prefs.getString("proteinFoodList", "[]") ?: "[]"),
            "updatedAt" to System.currentTimeMillis()
        )
        prefs.getString("userProfile", null)?.let { map["userProfile"] = it }
        prefs.getString("latestChairStand", null)?.let { map["latestChairStand"] = it }
        prefs.getString("emergencyContact", null)?.let { map["emergencyContact"] = it }
        return map
    }

    fun importAllDataFromCloud(context: Context, data: Map<String, Any>) {
        isImportingFromCloud = true
        try {
            val editor = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            (data["hasCompletedOnboarding"] as? Boolean)?.let { editor.putBoolean("hasCompletedOnboarding", it) }
            (data["seniorModeEnabled"] as? Boolean)?.let { editor.putBoolean("seniorModeEnabled", it) }
            (data["voiceCoachEnabled"] as? Boolean)?.let { editor.putBoolean("voiceCoachEnabled", it) }
            (data["safetyCheckDate"] as? String)?.let { editor.putString("safetyCheckDate", it) }
            (data["weeklyGoalDays"] as? Number)?.let { editor.putInt("weeklyGoalDays", it.toInt()) }
            (data["userProfile"] as? String)?.let { editor.putString("userProfile", it) }
            (data["inBodyRecords"] as? String)?.let { editor.putString("inBodyRecords", it) }
            (data["fitVaultRecords"] as? String)?.let { editor.putString("fitVaultRecords", it) }
            (data["proteinDate"] as? String)?.let { editor.putString("proteinDate", it) }
            (data["proteinFoodList"] as? String)?.let { editor.putString("proteinFoodList", it) }
            (data["latestChairStand"] as? String)?.let { editor.putString("latestChairStand", it) }
            (data["emergencyContact"] as? String)?.let { editor.putString("emergencyContact", it) }
            editor.apply()
        } finally {
            isImportingFromCloud = false
        }
    }

    // ==========================================
    // 👵 樂齡友善模式開關狀態存取
    // ==========================================
    fun isSeniorModeEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("seniorModeEnabled", false)
    }

    fun setSeniorModeEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("seniorModeEnabled", enabled)
            .apply()
        triggerAutoCloudSync(context)
    }

    // ==========================================
    // 🔊 全年齡語音教練 (TTS) 播報開關存取
    // ==========================================
    fun isVoiceCoachEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean("voiceCoachEnabled", true)
    }

    fun setVoiceCoachEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("voiceCoachEnabled", enabled)
            .apply()
        triggerAutoCloudSync(context)
    }

    // ==========================================
    // 🩺 樂齡練前 3 秒安全快篩 (每日一次，跨日自動重置)
    // ==========================================
    fun hasCompletedSafetyCheckToday(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString("safetyCheckDate", "") == getTodayDateStr()
    }

    fun markSafetyCheckCompletedToday(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("safetyCheckDate", getTodayDateStr())
            .apply()
        triggerAutoCloudSync(context)
    }

    // ==========================================
    // 🪑 30 秒坐站肌力自測最新成績存取
    // ==========================================
    fun saveChairStandRecord(context: Context, record: ChairStandRecord) {
        val obj = JSONObject().apply {
            put("dateStr", record.dateStr)
            put("reps", record.reps)
            put("grade", record.grade)
            put("advice", record.advice)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("latestChairStand", obj.toString())
            .apply()
        triggerAutoCloudSync(context)
    }

    fun loadLatestChairStandRecord(context: Context): ChairStandRecord? {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val str = prefs.getString("latestChairStand", null) ?: return null
        return try {
            val obj = JSONObject(str)
            ChairStandRecord(
                dateStr = obj.optString("dateStr", ""),
                reps = obj.optInt("reps", 0),
                grade = obj.optString("grade", ""),
                advice = obj.optString("advice", "")
            )
        } catch (e: Exception) {
            null
        }
    }

    // ==========================================
    // 🆘 緊急聯絡人設定存取
    // ==========================================
    fun saveEmergencyContact(context: Context, contact: EmergencyContact) {
        val obj = JSONObject().apply {
            put("name", contact.name)
            put("phone", contact.phone)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("emergencyContact", obj.toString())
            .apply()
        triggerAutoCloudSync(context)
    }

    fun loadEmergencyContact(context: Context): EmergencyContact {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val str = prefs.getString("emergencyContact", null) ?: return EmergencyContact("", "")
        return try {
            val obj = JSONObject(str)
            EmergencyContact(
                name = obj.optString("name", ""),
                phone = obj.optString("phone", "")
            )
        } catch (e: Exception) {
            EmergencyContact("", "")
        }
    }

    // ==========================================
    // 個人健康檔案存取與 InBody 同步
    // ==========================================
    fun saveUserProfile(context: Context, profile: UserProfile) {
        val obj = JSONObject().apply {
            put("gender", profile.gender)
            put("age", profile.age)
            put("heightCm", profile.heightCm)
            put("weightKg", profile.weightKg)
            put("hasBackPain", profile.hasBackPain)
            put("hasKneePain", profile.hasKneePain)
            put("hasShoulderPain", profile.hasShoulderPain)
            put("hasWristPain", profile.hasWristPain)
            put("hasElbowPain", profile.hasElbowPain)
            put("hasNeckPain", profile.hasNeckPain)
            put("hasAnklePain", profile.hasAnklePain)
            put("hasHighBp", profile.hasHighBp)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("userProfile", obj.toString())
            .putBoolean("hasCompletedOnboarding", true)
            .apply()
        triggerAutoCloudSync(context)
    }

    fun syncProfileWithInBody(context: Context, profile: UserProfile) {
        val list = loadInBodyRecords(context)
        val today = getShortDateStr()
        if (list.isEmpty()) {
            val estSmm = String.format(Locale.US, "%.1f", profile.weightKg * if (profile.gender == "男") 0.45 else 0.36).toDouble()
            val estPbf = if (profile.gender == "男") 16.0 else 23.0
            saveInBodyRecord(context, InBodyRecord(today, profile.heightCm, profile.weightKg, estSmm, estPbf))
        } else {
            val lastIdx = list.size - 1
            val lastRec = list[lastIdx]
            if (list.size == 1) {
                val estSmm = String.format(Locale.US, "%.1f", profile.weightKg * if (profile.gender == "男") 0.45 else 0.36).toDouble()
                val estPbf = if (profile.gender == "男") 16.0 else 23.0
                list[lastIdx] = lastRec.copy(
                    dateStr = today,
                    heightCm = profile.heightCm,
                    weightKg = profile.weightKg,
                    smmKg = estSmm,
                    pbfPercent = estPbf
                )
            } else {
                if (lastRec.heightCm != profile.heightCm || lastRec.weightKg != profile.weightKg) {
                    list.add(
                        InBodyRecord(
                            dateStr = today,
                            heightCm = profile.heightCm,
                            weightKg = profile.weightKg,
                            smmKg = lastRec.smmKg,
                            pbfPercent = lastRec.pbfPercent
                        )
                    )
                }
            }
            saveInBodyList(context, list)
        }
    }

    fun loadUserProfile(context: Context): UserProfile {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val str = prefs.getString("userProfile", null) ?: return UserProfile(
            gender = "男", age = 20, heightCm = 170.0, weightKg = 60.0,
            hasBackPain = false, hasKneePain = false, hasShoulderPain = false,
            hasWristPain = false, hasElbowPain = false, hasNeckPain = false,
            hasAnklePain = false, hasHighBp = false
        )
        return try {
            val obj = JSONObject(str)
            UserProfile(
                gender = obj.optString("gender", "男"),
                age = obj.optInt("age", 20),
                heightCm = obj.optDouble("heightCm", 170.0),
                weightKg = obj.optDouble("weightKg", 60.0),
                hasBackPain = obj.optBoolean("hasBackPain", false),
                hasKneePain = obj.optBoolean("hasKneePain", false),
                hasShoulderPain = obj.optBoolean("hasShoulderPain", false),
                hasWristPain = obj.optBoolean("hasWristPain", false),
                hasElbowPain = obj.optBoolean("hasElbowPain", false),
                hasNeckPain = obj.optBoolean("hasNeckPain", false),
                hasAnklePain = obj.optBoolean("hasAnklePain", false),
                hasHighBp = obj.optBoolean("hasHighBp", false)
            )
        } catch (e: Exception) {
            UserProfile("男", 20, 170.0, 60.0, false, false, false, false, false, false, false, false)
        }
    }

    // ==========================================
    // InBody 身體組成紀錄存取
    // ==========================================
    fun loadInBodyRecords(context: Context): MutableList<InBodyRecord> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString("inBodyRecords", "[]") ?: "[]"
        val defaultHeight = loadUserProfile(context).heightCm
        val list = mutableListOf<InBodyRecord>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    InBodyRecord(
                        dateStr = obj.optString("dateStr", ""),
                        heightCm = obj.optDouble("heightCm", defaultHeight),
                        weightKg = obj.optDouble("weightKg", 60.0),
                        smmKg = obj.optDouble("smmKg", 25.0),
                        pbfPercent = obj.optDouble("pbfPercent", 15.0)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun saveInBodyRecord(context: Context, record: InBodyRecord) {
        val list = loadInBodyRecords(context)
        list.add(record)
        saveInBodyList(context, list)
    }

    private fun saveInBodyList(context: Context, list: List<InBodyRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            val obj = JSONObject().apply {
                put("dateStr", r.dateStr)
                put("heightCm", r.heightCm)
                put("weightKg", r.weightKg)
                put("smmKg", r.smmKg)
                put("pbfPercent", r.pbfPercent)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("inBodyRecords", arr.toString())
            .apply()
        triggerAutoCloudSync(context)
    }

    // ==========================================
    // 今日高蛋白飲食紀錄清單 (支援單筆刪除與歸零)
    // ==========================================
    fun loadTodayProteinFoods(context: Context): MutableList<ProteinFoodItem> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val savedDate = prefs.getString("proteinDate", "")
        val today = getTodayDateStr()
        if (savedDate != today) {
            return mutableListOf()
        }
        val jsonStr = prefs.getString("proteinFoodList", "[]") ?: "[]"
        val list = mutableListOf<ProteinFoodItem>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ProteinFoodItem(
                        foodName = obj.optString("foodName", "蛋白質補給"),
                        grams = obj.optInt("grams", 0),
                        timeStr = obj.optString("timeStr", "")
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun addTodayProteinFood(context: Context, foodName: String, grams: Int): Int {
        val list = loadTodayProteinFoods(context)
        list.add(ProteinFoodItem(foodName = foodName, grams = grams, timeStr = getCurrentTimeStr()))
        saveTodayProteinFoods(context, list)
        return list.sumOf { it.grams }
    }

    fun deleteTodayProteinFoodAt(context: Context, index: Int) {
        val list = loadTodayProteinFoods(context)
        if (index in list.indices) {
            list.removeAt(index)
            saveTodayProteinFoods(context, list)
        }
    }

    fun getTodayProteinTotal(context: Context): Int {
        return loadTodayProteinFoods(context).sumOf { it.grams }
    }

    fun resetTodayProtein(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("proteinDate", getTodayDateStr())
            .putString("proteinFoodList", "[]")
            .apply()
        triggerAutoCloudSync(context)
    }

    private fun saveTodayProteinFoods(context: Context, list: List<ProteinFoodItem>) {
        val arr = JSONArray()
        list.forEach { item ->
            val obj = JSONObject().apply {
                put("foodName", item.foodName)
                put("grams", item.grams)
                put("timeStr", item.timeStr)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("proteinDate", getTodayDateStr())
            .putString("proteinFoodList", arr.toString())
            .apply()
        triggerAutoCloudSync(context)
    }

    // ==========================================
    // 每週訓練目標天數設定
    // ==========================================
    fun getWeeklyGoalDays(context: Context): Int {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getInt("weeklyGoalDays", 4)
    }

    fun setWeeklyGoalDays(context: Context, days: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt("weeklyGoalDays", days)
            .apply()
        triggerAutoCloudSync(context)
    }

    // ==========================================
    // 訓練紀錄存取與 PR 檢查
    // ==========================================
    fun loadRecords(context: Context): MutableList<WorkoutRecord> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString("fitVaultRecords", "[]") ?: "[]"
        val list = mutableListOf<WorkoutRecord>()
        val fallbackDate = getTodayDateStr()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val weight = obj.optDouble("weight", 0.0)
                val reps = obj.optInt("reps", 0)
                val sets = obj.optInt("sets", 1)
                val savedVolume = obj.optDouble("totalVolume", weight * reps * sets)
                list.add(
                    WorkoutRecord(
                        exerciseName = obj.optString("exerciseName"),
                        weight = weight,
                        reps = reps,
                        sets = sets,
                        totalVolume = savedVolume,
                        muscleGroup = obj.optString("muscleGroup", "胸部"),
                        isPR = obj.optBoolean("isPR", false),
                        category = obj.optString("category", "固定式器械"),
                        dateStr = obj.optString("dateStr", fallbackDate),
                        rpe = obj.optInt("rpe", 8)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun saveRecord(context: Context, record: WorkoutRecord) {
        val records = loadRecords(context)
        records.add(record)
        saveRecordList(context, records)
    }

    fun deleteRecordAt(context: Context, index: Int) {
        val records = loadRecords(context)
        if (index in records.indices) {
            records.removeAt(index)
            saveRecordList(context, records)
        }
    }

    fun clearAllRecords(context: Context) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove("fitVaultRecords")
            .apply()
        triggerAutoCloudSync(context)
    }

    private fun saveRecordList(context: Context, records: List<WorkoutRecord>) {
        val arr = JSONArray()
        records.forEach { rec ->
            val obj = JSONObject().apply {
                put("exerciseName", rec.exerciseName)
                put("weight", rec.weight)
                put("reps", rec.reps)
                put("sets", rec.sets)
                put("totalVolume", rec.totalVolume)
                put("muscleGroup", rec.muscleGroup)
                put("isPR", rec.isPR)
                put("category", rec.category)
                put("dateStr", rec.dateStr)
                put("rpe", rec.rpe)
            }
            arr.put(obj)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("fitVaultRecords", arr.toString())
            .apply()
        triggerAutoCloudSync(context)
    }

    fun checkIfIsPR(context: Context, exerciseName: String, currentWeight: Double): Boolean {
        val sameExercise = loadRecords(context).filter {
            it.exerciseName.equals(exerciseName, ignoreCase = true)
        }
        if (sameExercise.isEmpty()) return true
        val maxWeight = sameExercise.maxOf { it.weight }
        return currentWeight > maxWeight
    }
}