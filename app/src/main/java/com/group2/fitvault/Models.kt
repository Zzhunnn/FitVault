package com.group2.fitvault

// 1. 單筆訓練紀錄
data class WorkoutRecord(
    val exerciseName: String,
    val weight: Double,
    val reps: Int,
    val sets: Int,
    val totalVolume: Double,
    val muscleGroup: String,
    val isPR: Boolean,
    val category: String = "固定式器械",
    val dateStr: String = "",
    val rpe: Int = 8
)

// 2. 使用者健康檔案 (含 8 項傷病防護設定)
data class UserProfile(
    val gender: String,
    val age: Int,
    val heightCm: Double,
    val weightKg: Double,
    val hasBackPain: Boolean,
    val hasKneePain: Boolean,
    val hasShoulderPain: Boolean,
    val hasWristPain: Boolean,
    val hasElbowPain: Boolean,
    val hasNeckPain: Boolean,
    val hasAnklePain: Boolean,
    val hasHighBp: Boolean
)

// 3. InBody 身體組成紀錄
data class InBodyRecord(
    val dateStr: String,
    val heightCm: Double = 170.0,
    val weightKg: Double,
    val smmKg: Double,
    val pbfPercent: Double
)

// 4. 今日已攝取蛋白質食物項目
data class ProteinFoodItem(
    val foodName: String,
    val grams: Int,
    val timeStr: String
)

// 5. 傷病防護攔截與替代動作建議結果
data class InjurySuggestion(
    val title: String,
    val message: String,
    val alternativeExercise: String,
    val targetMuscleIndex: Int,
    val alternativeCategory: String = "固定式器械"
)

// 6. 動作庫預設項目 (含分類、肌群與發力提示)
data class ExercisePreset(
    val name: String,
    val category: String,
    val muscleGroup: String,
    val muscleIndex: Int,
    val cue: String
)

// 7. 今日智慧推薦單項結果
data class RecommendedItem(
    val preset: ExercisePreset,
    val lastWeight: Double?,
    val lastReps: Int?
)

// 8. 今日智慧推薦處方封裝
data class DailyRecommendationResult(
    val reasonText: String,
    val items: List<RecommendedItem>
)

// 9. 🪑 30 秒坐站肌力自測紀錄 (樂齡模式專用)
data class ChairStandRecord(
    val dateStr: String,
    val reps: Int,
    val grade: String,
    val advice: String
)

// 10. 🆘 緊急聯絡人設定 (樂齡模式專用)
data class EmergencyContact(
    val name: String,
    val phone: String
)