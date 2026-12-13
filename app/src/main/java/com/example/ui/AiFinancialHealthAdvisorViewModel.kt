package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FirebaseAiFinancialHealthAdvisorService
import com.example.domain.AiAdvisorFocusMode
import com.example.domain.AiFinancialHealthAdvice
import com.example.domain.FinancialHealthScoreSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "AiHealthAdvisorVM"

sealed interface AiHealthAdviceUiState {
    data object Idle : AiHealthAdviceUiState
    data class Loading(val focusMode: AiAdvisorFocusMode) : AiHealthAdviceUiState
    data class Success(val advice: AiFinancialHealthAdvice) : AiHealthAdviceUiState
    data class Error(
        val focusMode: AiAdvisorFocusMode,
        val messageFa: String
    ) : AiHealthAdviceUiState
}

sealed interface AiHealthFollowUpUiState {
    data object Idle : AiHealthFollowUpUiState
    data class Loading(val questionFa: String) : AiHealthFollowUpUiState
    data class Streaming(val questionFa: String, val partialAnswerFa: String) : AiHealthFollowUpUiState
    data class Success(
        val questionFa: String,
        val answerFa: String,
        val modelUsed: String
    ) : AiHealthFollowUpUiState
    data class Error(
        val questionFa: String,
        val messageFa: String
    ) : AiHealthFollowUpUiState
}

/**
 * Dedicated ViewModel managing the AI-Powered Financial Health Score & DTI Advisor.
 *
 * Uses Firebase AI Logic (`FirebaseAiFinancialHealthAdvisorService`) with:
 * - Per-focus-mode in-memory caching keyed by snapshot signature to avoid redundant API calls.
 * - Live streaming follow-up Q&A (`Streaming` -> `Success`) grounded in the user's DTI snapshot.
 * - Strict cooperative cancellation (`CancellationException` rethrow) and transparent error reporting.
 */
class AiFinancialHealthAdvisorViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val advisorService by lazy { FirebaseAiFinancialHealthAdvisorService() }

    private val _selectedFocusMode = MutableStateFlow(AiAdvisorFocusMode.BALANCED)
    val selectedFocusMode: StateFlow<AiAdvisorFocusMode> = _selectedFocusMode.asStateFlow()

    private val _adviceState = MutableStateFlow<AiHealthAdviceUiState>(AiHealthAdviceUiState.Idle)
    val adviceState: StateFlow<AiHealthAdviceUiState> = _adviceState.asStateFlow()

    private val _followUpState = MutableStateFlow<AiHealthFollowUpUiState>(AiHealthFollowUpUiState.Idle)
    val followUpState: StateFlow<AiHealthFollowUpUiState> = _followUpState.asStateFlow()

    private val adviceMemoryCache = mutableMapOf<String, AiFinancialHealthAdvice>()
    private var adviceJob: Job? = null
    private var followUpJob: Job? = null

    fun selectFocusModeAndAnalyze(
        focusMode: AiAdvisorFocusMode,
        snapshot: FinancialHealthScoreSnapshot,
        anonymizeNames: Boolean,
        forceRefresh: Boolean = false
    ) {
        _selectedFocusMode.value = focusMode
        requestHealthAdvice(
            snapshot = snapshot,
            focusMode = focusMode,
            anonymizeNames = anonymizeNames,
            forceRefresh = forceRefresh
        )
    }

    fun requestHealthAdvice(
        snapshot: FinancialHealthScoreSnapshot,
        focusMode: AiAdvisorFocusMode = _selectedFocusMode.value,
        anonymizeNames: Boolean = true,
        forceRefresh: Boolean = false
    ) {
        _selectedFocusMode.value = focusMode
        val cacheKey = buildCacheKey(snapshot, focusMode)

        if (!forceRefresh) {
            adviceMemoryCache[cacheKey]?.let { cached ->
                _adviceState.value = AiHealthAdviceUiState.Success(cached)
                return
            }
        }

        adviceJob?.cancel()
        adviceJob = viewModelScope.launch {
            _adviceState.value = AiHealthAdviceUiState.Loading(focusMode)
            try {
                val advice = advisorService.generateStructuredHealthAdvice(
                    snapshot = snapshot,
                    focusMode = focusMode,
                    anonymizeNames = anonymizeNames
                )
                adviceMemoryCache[cacheKey] = advice
                _adviceState.value = AiHealthAdviceUiState.Success(advice)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI financial health advice timed out after fallback attempt", e)
                _adviceState.value = AiHealthAdviceUiState.Error(
                    focusMode = focusMode,
                    messageFa = "زمان پاسخ‌دهی مشاور هوشمند به پایان رسید. اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI financial health advice generation failed", e)
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "خطا در دریافت تحلیل هوشمند سلامت مالی از سرور."
                _adviceState.value = AiHealthAdviceUiState.Error(
                    focusMode = focusMode,
                    messageFa = detail
                )
            }
        }
    }

    fun askFollowUpQuestion(
        snapshot: FinancialHealthScoreSnapshot,
        questionFa: String,
        anonymizeNames: Boolean = true
    ) {
        val cleaned = questionFa.trim()
        if (cleaned.isEmpty()) return

        followUpJob?.cancel()
        followUpJob = viewModelScope.launch {
            _followUpState.value = AiHealthFollowUpUiState.Loading(cleaned)
            try {
                val (fullAnswer, modelUsed) = advisorService.streamFollowUpQuestion(
                    snapshot = snapshot,
                    questionFa = cleaned,
                    anonymizeNames = anonymizeNames,
                    onStreamingUpdate = { partial ->
                        if (partial.isNotBlank()) {
                            _followUpState.value = AiHealthFollowUpUiState.Streaming(
                                questionFa = cleaned,
                                partialAnswerFa = partial
                            )
                        }
                    }
                )
                _followUpState.value = AiHealthFollowUpUiState.Success(
                    questionFa = cleaned,
                    answerFa = fullAnswer,
                    modelUsed = modelUsed
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI follow-up streaming timed out after fallback attempt", e)
                _followUpState.value = AiHealthFollowUpUiState.Error(
                    questionFa = cleaned,
                    messageFa = "زمان پاسخ‌گویی به پرسش شما به پایان رسید. لطفاً مجدداً تلاش کنید."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI follow-up streaming failed", e)
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "پاسخ‌گویی مشاور هوشمند با خطا مواجه شد."
                _followUpState.value = AiHealthFollowUpUiState.Error(
                    questionFa = cleaned,
                    messageFa = detail
                )
            }
        }
    }

    fun clearFollowUp() {
        followUpJob?.cancel()
        _followUpState.value = AiHealthFollowUpUiState.Idle
    }

    private fun buildCacheKey(
        snapshot: FinancialHealthScoreSnapshot,
        focusMode: AiAdvisorFocusMode
    ): String = listOf(
        focusMode.id,
        snapshot.evaluatedDateJalali,
        snapshot.overallScore,
        snapshot.dtiPercent,
        snapshot.monthlyIncomeToman,
        snapshot.monthlyDebtServiceToman,
        snapshot.totalRemainingDebtToman,
        snapshot.overdueInstallmentCount
    ).joinToString("|")
}
