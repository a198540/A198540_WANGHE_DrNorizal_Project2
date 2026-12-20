package com.example.a198540_wanghe_drnorizal_project2

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

data class CommunityPost(
    val id: String = "",
    val userName: String = "",
    val waterIntake: Double = 0.0,
    val statusMessage: String = ""
)

class HealthRecordRepository(
    private val dao: HealthRecordDao,
    private val weatherApi: WeatherApiService
) {
    // 用 runCatching 包住 Firebase 初始化：没有配置真实 Firebase 项目时
    // 进入本地模式（cloudAvailable = false），App 依然能正常本地运行
    private val firestore: FirebaseFirestore? = runCatching {
        FirebaseFirestore.getInstance()
    }.getOrNull()

    val cloudAvailable: Boolean = firestore != null
    private val communityCollection = firestore?.collection("community_checkins")

    // 1. Local Room Flow
    val allLocalRecords: Flow<List<HealthRecordEntity>> = dao.getAll()

    suspend fun insertLocal(record: HealthRecordEntity) {
        dao.insert(record)
    }

    suspend fun deleteLocal(record: HealthRecordEntity) {
        dao.delete(record)
    }

    // 2. REST API Fetch
    suspend fun fetchLiveTemperature(): Double {
        return weatherApi.getCurrentWeather().current_weather.temperature
    }

    // 3. Firebase Firestore Cloud Write
    suspend fun shareToCommunityCloud(userName: String, waterIntake: Float, isGoalReached: Boolean) {
        val collection = communityCollection
            ?: throw RuntimeException("Firebase not configured")
        val post = hashMapOf(
            "userName" to userName,
            "waterIntake" to waterIntake.toDouble(),
            "statusMessage" to if (isGoalReached) "Reached Daily Goal! 💧" else "Hydrating in progress 💪",
            "timestamp" to System.currentTimeMillis()
        )
        collection.add(post).await()
    }

    // 4. Firebase Firestore Real-time Stream
    fun getCommunityPosts(): Flow<List<CommunityPost>> {
        val collection = communityCollection ?: return flowOf(emptyList())
        return callbackFlow {
            val listener = collection
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(20)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        // 监听出错时不关闭 flow，先推空列表，
                        // 等 Firestore 恢复（比如规则刚生效）后 listener 还会继续推送
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    val posts = snapshot?.documents?.map { doc ->
                        CommunityPost(
                            id = doc.id,
                            userName = doc.getString("userName") ?: "Anonymous",
                            waterIntake = doc.getDouble("waterIntake") ?: 0.0,
                            statusMessage = doc.getString("statusMessage") ?: ""
                        )
                    } ?: emptyList()
                    trySend(posts)
                }
            awaitClose { listener.remove() }
        }
    }
}
