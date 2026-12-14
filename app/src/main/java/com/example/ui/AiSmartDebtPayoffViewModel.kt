package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FirebaseAiSmartDebtPayoffService
import com.example.domain.AiPayoffOptimizationGoal
import com.example.domain.AiSmartDebtPayoffEngine
import com.example.domain.AiSmartDebtPayoffRecommendation
import com.example.domain.SmartDebtPayoffSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AiSmartDebtPayoffVM"

sealed interface AiPayoffRecommendationUiState {
    data object Idle : AiPayoffRecommendationUiState
    data class Loading(val goal: AiPayoffOptimizationGoal) : AiPayoffRecommendationUiState
    data class Success(val recommendation: AiSmartDebtPayoffRecommendation) : AiPayoffRecommendationUiState
    data class Error(
        val goal: AiPayoffOptimizationGoal,
        val messageFa: String
    ) : AiPayoffRecommendationUiState
}

sealed interface AiPayoffFollowUpUiState {
    data object Idle : AiPayoffFollowUpUiState
    data class Loading(val questionFa: String) : AiPayoffFollowUpUiState
    data class Streaming(val questionFa: String, val partialAnswerFa: String) : AiPayoffFollowUpUiState
    data class Success(
        val questionFa: String,
        val answerFa: String,
        val modelUsed: String
    ) : AiPayoffFollowUpUiState
    data class Error(
        val questionFa: String,
        val messageFa: String
    ) : AiPayoffFollowUpUiState
}

/**
 * Dedicated ViewModel for the AI-Driven Smart Debt Payoff Recommendation Engine.
 *
 * Uses Firebase AI Logic (`FirebaseAiSmartDebtPayoffService`) with in-memory caching keyed by
 * portfolio + extra budget + goal signature, transparent error propagation, and live streaming Q&A.
 */
class AiSmartDebtPayoffViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val aiService by lazy { FirebaseAiSmartDebtPayoffService() }

    private val _selectedGoal = MutableStateFlow(AiPayoffOptimizationGoal.MINIMIZE_INTEREST)
    val selectedGoal: StateFlow<AiPayoffOptimizationGoal> = _selectedGoal.asStateFlow()

    private val _recommendationState =
        MutableStateFlow<AiPayoffRecommendationUiState>(AiPayoffRecommendationUiState.Idle)
    val recommendationState: StateFlow<AiPayoffRecommendationUiState> =
        _recommendationState.asStateFlow()

    private val _followUpState =
        MutableStateFlow<AiPayoffFollowUpUiState>(AiPayoffFollowUpUiState.Idle)
    val followUpState: StateFlow<AiPayoffFollowUpUiState> =
        _followUpState.asStateFlow()

    private val recommendationCache = mutableMapOf<String, AiSmartDebtPayoffRecommendation>()
    private var recommendationJob: Job? = null
    private var followUpJob: Job? = null

    fun selectGoal(goal: AiPayoffOptimizationGoal) {
        _selectedGoal.value = goal
    }

    fun requestSmartRecommendation(
        snapshot: SmartDebtPayoffSnapshot,
        goal: AiPayoffOptimizationGoal = _selectedGoal.value,
        anonymizeNames: Boolean = true,
        forceRefresh: Boolean = false
    ) {
        _selectedGoal.value = goal
        if (!snapshot.hasActiveLoans) {
            _recommendationState.value = AiPayoffRecommendationUiState.Error(
                goal = goal,
                messageFa = "در حال حاضر هیچ وام یا بدهی فعالی برای تحلیل وجود ندارد."
            )
            return
        }

        val cacheKey = AiSmartDebtPayoffEngine.buildSnapshotSignature(snapshot, goal)
        if (!forceRefresh) {
            recommendationCache[cacheKey]?.let { cached ->
                _recommendationState.value = AiPayoffRecommendationUiState.Success(cached)
                return
            }
        }

        recommendationJob?.cancel()
        recommendationJob = viewModelScope.launch {
            _recommendationState.value = AiPayoffRecommendationUiState.Loading(goal)
            try {
                val rec = aiService.generateSmartRecommendation(
                    snapshot = snapshot,
                    goal = goal,
                    anonymizeNames = anonymizeNames
                )
                recommendationCache[cacheKey] = rec
                _recommendationState.value = AiPayoffRecommendationUiState.Success(rec)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart debt payoff recommendation timed out after fallback", e)
                _recommendationState.value = AiPayoffRecommendationUiState.Error(
                    goal = goal,
                    messageFa = "زمان پاسخ‌دهی موتور هوشمند به پایان رسید. لطفاً اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart debt payoff recommendation failed", e)
                _recommendationState.value = AiPayoffRecommendationUiState.Error(
                    goal = goal,
                    messageFa = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "خطا در ارتباط با سرویس تحلیل هوشمند تسویه بدهی. لطفاً دوباره تلاش کنید."
                )
            }
        }
    }

    fun askFollowUpQuestion(
        questionFa: String,
        snapshot: SmartDebtPayoffSnapshot,
        anonymizeNames: Boolean = true
    ) {
        val cleanQuestion = questionFa.trim()
        if (cleanQuestion.isEmpty()) return

        val currentRec = (_recommendationState.value as? AiPayoffRecommendationUiState.Success)?.recommendation
        followUpJob?.cancel()
        followUpJob = viewModelScope.launch {
            _followUpState.value = AiPayoffFollowUpUiState.Loading(cleanQuestion)
            try {
                val (answer, modelUsed) = aiService.streamFollowUpStrategyAnswer(
                    snapshot = snapshot,
                    currentRecommendation = currentRec,
                    userQuestionFa = cleanQuestion,
                    anonymizeNames = anonymizeNames,
                    onPartialUpdate = { partial ->
                        _followUpState.value = AiPayoffFollowUpUiState.Streaming(
                            questionFa = cleanQuestion,
                            partialAnswerFa = partial
                        )
                    }
                )
                _followUpState.value = AiPayoffFollowUpUiState.Success(
                    questionFa = cleanQuestion,
                    answerFa = answer,
                    modelUsed = modelUsed
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Follow-up strategy Q&A timed out", e)
                _followUpState.value = AiPayoffFollowUpUiState.Error(
                    questionFa = cleanQuestion,
                    messageFa = "زمان پاسخ‌دهی به پرسش شما به پایان رسید. لطفاً دوباره امتحان کنید."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Follow-up strategy Q&A failed", e)
                _followUpState.value = AiPayoffFollowUpUiState.Error(
                    questionFa = cleanQuestion,
                    messageFa = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "خطا در دریافت پاسخ هوشمند."
                )
            }
        }
    }

    fun clearFollowUp() {
        followUpJob?.cancel()
        _followUpState.value = AiPayoffFollowUpUiState.Idle
    }
}
