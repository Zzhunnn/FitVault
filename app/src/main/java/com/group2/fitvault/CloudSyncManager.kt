package com.group2.fitvault

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

object CloudSyncManager {

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    fun getCurrentUser(): FirebaseUser? = auth.currentUser

    fun isSignedIn(): Boolean = auth.currentUser != null

    private fun getNowTimestampStr(): String {
        return SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()).format(Date())
    }

    // 動態讀取由 google-services.json 自動產生的 default_web_client_id
    private fun getWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId == 0) return null
        val clientId = context.getString(resId)
        return if (clientId.isBlank()) null else clientId
    }

    // ==========================================
    // 1. 使用 Android 官方 Credential Manager 進行 Google 帳號登入
    // ==========================================
    suspend fun signInWithGoogle(
        activityContext: Context,
        onSuccess: (FirebaseUser) -> Unit,
        onError: (String) -> Unit
    ) {
        val webClientId = getWebClientId(activityContext)
        if (webClientId == null) {
            onError("找不到 Google 登入設定（default_web_client_id）。請確認已在 Firebase 後台啟用 Google 登入並重新下載 google-services.json！")
            return
        }

        try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)

                auth.signInWithCredential(firebaseCredential)
                    .addOnSuccessListener { authResult ->
                        val user = authResult.user
                        if (user != null) {
                            onSuccess(user)
                        } else {
                            onError("登入完成但無法取得使用者資訊，請稍後再試。")
                        }
                    }
                    .addOnFailureListener { e ->
                        onError("Firebase 帳號驗證失敗：${e.localizedMessage ?: "請確認網路連線與 SHA-1 設定"}")
                    }
            } else {
                onError("未取得有效的 Google 帳號憑證。")
            }
        } catch (e: GetCredentialCancellationException) {
            onError("CANCELLED")
        } catch (e: NoCredentialException) {
            onError("此裝置尚未登入任何 Google 帳號，請先至手機「設定 ➔ 帳號」新增 Google 帳號後再試。")
        } catch (e: Exception) {
            onError("Google 登入發生錯誤：${e.localizedMessage ?: "請確認模擬器含 Google Play 服務與網路連線"}")
        }
    }

    // ==========================================
    // 2. 登出 Google 帳號（本機資料保留，仍可訪客模式繼續使用）
    // ==========================================
    suspend fun signOut(context: Context, onComplete: () -> Unit) {
        auth.signOut()
        try {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            e.printStackTrace()
        }
        onComplete()
    }

    // ==========================================
    // 3. 登入後首次智慧同步：
    //    - 雲端已有資料 ➔ 下載還原至本機
    //    - 雲端尚無資料 ➔ 將本機訪客紀錄自動備份上傳至雲端
    // ==========================================
    fun syncOnLogin(
        context: Context,
        onComplete: (message: String, restoredFromCloud: Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val user = auth.currentUser ?: return
        val docRef = firestore.collection("users").document(user.uid)

        docRef.get()
            .addOnSuccessListener { snapshot ->
                val cloudData = snapshot.data
                if (snapshot.exists() && cloudData != null && cloudData.isNotEmpty()) {
                    StorageManager.importAllDataFromCloud(context, cloudData)
                    StorageManager.setLastSyncTime(context, getNowTimestampStr())
                    onComplete("☁️ 已從雲端同步還原您的健身、身高體重與 InBody 紀錄！", true)
                } else {
                    if (StorageManager.hasLocalUserData(context)) {
                        val localMap = StorageManager.exportAllDataForCloud(context)
                        docRef.set(localMap, SetOptions.merge())
                            .addOnSuccessListener {
                                StorageManager.setLastSyncTime(context, getNowTimestampStr())
                                onComplete("☁️ 登入成功！已將您原本的本機紀錄備份至雲端！", false)
                            }
                            .addOnFailureListener { e ->
                                onError("雲端初次備份失敗：${e.localizedMessage}")
                            }
                    } else {
                        StorageManager.setLastSyncTime(context, getNowTimestampStr())
                        onComplete("☁️ 登入成功！日後所有健身與身體數據將自動雲端備份！", false)
                    }
                }
            }
            .addOnFailureListener { e ->
                onError("無法連線至雲端資料庫（已先保留本機離線模式）：${e.localizedMessage}")
            }
    }

    // ==========================================
    // 4. 背景靜默自動上傳（已登入時每次儲存資料自動觸發；未登入直接略過）
    // ==========================================
    fun pushToCloudIfSignedIn(
        context: Context,
        onSuccess: (() -> Unit)? = null,
        onError: ((String) -> Unit)? = null
    ) {
        val user = auth.currentUser ?: return
        val dataMap = StorageManager.exportAllDataForCloud(context)
        firestore.collection("users")
            .document(user.uid)
            .set(dataMap, SetOptions.merge())
            .addOnSuccessListener {
                StorageManager.setLastSyncTime(context, getNowTimestampStr())
                onSuccess?.invoke()
            }
            .addOnFailureListener { e ->
                onError?.invoke(e.localizedMessage ?: "雲端上傳失敗")
            }
    }

    // ==========================================
    // 5. 手動強制從雲端拉取最新資料
    // ==========================================
    fun pullFromCloud(
        context: Context,
        onSuccess: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        val user = auth.currentUser
        if (user == null) {
            onError("請先登入 Google 帳號")
            return
        }
        firestore.collection("users")
            .document(user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val data = snapshot.data
                if (snapshot.exists() && data != null && data.isNotEmpty()) {
                    StorageManager.importAllDataFromCloud(context, data)
                    StorageManager.setLastSyncTime(context, getNowTimestampStr())
                    onSuccess(true)
                } else {
                    onSuccess(false)
                }
            }
            .addOnFailureListener { e ->
                onError(e.localizedMessage ?: "雲端讀取失敗")
            }
    }

    // ==========================================
    // 6. 下載 Google 帳號大頭貼並自動裁切為圓形 Bitmap（免安裝第三方圖片套件）
    // ==========================================
    suspend fun loadCircularAvatar(photoUrl: String?): Bitmap? {
        if (photoUrl.isNullOrBlank()) return null
        return withContext(Dispatchers.IO) {
            try {
                val connection = URL(photoUrl).openConnection()
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                val rawBitmap = connection.getInputStream().use { input ->
                    BitmapFactory.decodeStream(input)
                } ?: return@withContext null
                cropToCircle(rawBitmap)
            } catch (e: Exception) {
                null
            }
        }
    }

    private fun cropToCircle(source: Bitmap): Bitmap {
        val size = min(source.width, source.height)
        val x = (source.width - size) / 2
        val y = (source.height - size) / 2
        val squared = Bitmap.createBitmap(source, x, y, size, size)
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val radius = size / 2f
        canvas.drawCircle(radius, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(squared, 0f, 0f, paint)
        return output
    }
}