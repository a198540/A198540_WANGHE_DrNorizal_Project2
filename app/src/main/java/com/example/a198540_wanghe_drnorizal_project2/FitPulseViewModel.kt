package com.example.a198540_wanghe_drnorizal_project2

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class FitPulseUiState(
    val userName: String = "Wang He",
    val waterInput: String = "",
    val temperature: Double? = null,
    val recommendedGoal: Float = 2.5f,
    val isWeatherLoading: Boolean = false,
    val weatherError: String? = null,
    val cloudSyncMessage: String? = null
)

class FitPulseViewModel(private val repository: HealthRecordRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(FitPulseUiState())
    val uiState: StateFlow<FitPulseUiState> = _uiState.asStateFlow()

    // Firebase 是否可用（没有真实 Firebase 项目时为 false，社区页显示离线提示）
    val cloudAvailable: Boolean = repository.cloudAvailable

    val localRecords: StateFlow<List<HealthRecordEntity>> = repository.allLocalRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val communityPosts: StateFlow<List<CommunityPost>> = repository.getCommunityPosts()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadWeatherAndAdjustGoal()
    }

    // 调用 Retrofit 获取实时气温，动态调整喝水目标
    fun loadWeatherAndAdjustGoal() {
        viewModelScope.launch {
            _uiState.update { it.copy(isWeatherLoading = true, weatherError = null) }
            try {
                val temp = repository.fetchLiveTemperature()
                val dynamicGoal = if (temp >= 30.0) 3.0f else 2.5f
                _uiState.update {
                    it.copy(
                        temperature = temp,
                        recommendedGoal = dynamicGoal,
                        isWeatherLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isWeatherLoading = false,
                        weatherError = "Offline mode: Using default 2.5L target"
                    )
                }
            }
        }
    }

    fun updateName(name: String) {
        _uiState.update { it.copy(userName = name) }
    }

    fun updateWaterInput(water: String) {
        _uiState.update { it.copy(waterInput = water) }
    }

    // 保存到本地 Room，可选是否同时同步到 Firebase 云端
    fun saveRecord(shareToCloud: Boolean) {
        val state = _uiState.value
        val waterVal = state.waterInput.toFloatOrNull() ?: return
        if (state.userName.isBlank()) return

        val goalReached = waterVal >= state.recommendedGoal
        viewModelScope.launch {
            repository.insertLocal(
                HealthRecordEntity(
                    userName = state.userName.trim(),
                    waterIntake = waterVal,
                    targetWater = state.recommendedGoal,
                    isGoalReached = goalReached,
                    source = "Manual"
                )
            )
            if (shareToCloud) {
                try {
                    repository.shareToCommunityCloud(state.userName.trim(), waterVal, goalReached)
                    _uiState.update { it.copy(cloudSyncMessage = "Synced to Firebase Cloud!") }
                } catch (e: Exception) {
                    _uiState.update { it.copy(cloudSyncMessage = "Saved locally (Cloud offline)") }
                }
            }
        }
    }

    // 摇一摇传感器触发：自动写入 +0.25L 到 Room
    fun logShakeDrink() {
        val state = _uiState.value
        val name = state.userName.ifBlank { "Wang He" }
        val amount = 0.25f
        viewModelScope.launch {
            repository.insertLocal(
                HealthRecordEntity(
                    userName = name,
                    waterIntake = amount,
                    targetWater = state.recommendedGoal,
                    isGoalReached = false,
                    source = "Shake Sensor"
                )
            )
        }
    }

    fun deleteLocalRecord(record: HealthRecordEntity) {
        viewModelScope.launch {
            repository.deleteLocal(record)
        }
    }
}

class FitPulseViewModelFactory(
    private val repository: HealthRecordRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FitPulseViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FitPulseViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
