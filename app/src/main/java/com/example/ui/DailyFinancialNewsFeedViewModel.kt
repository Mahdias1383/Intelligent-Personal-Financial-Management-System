package com.example.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FirebaseAiGoogleSearchNewsService
import com.example.core.JalaliCalendarEngine
import com.example.domain.DailyFinancialNewsFeed
import com.example.domain.DailyFinancialNewsFeedEngine
import com.example.domain.DailyFinancialNewsTopic
import com.example.domain.DailyFinancialNewsUserContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "DailyNewsFeedVM"
private const val PREFS_NAME = "tarazino_daily_financial_news_cache"
private const val KEY_PREFIX = "feed_"

sealed interface DailyFinancialNewsUiState {
    data object Idle : DailyFinancialNewsUiState
    data class Loading(val topic: DailyFinancialNewsTopic) : DailyFinancialNewsUiState
    data class Success(val feed: DailyFinancialNewsFeed) : DailyFinancialNewsUiState
    data class Error(
        val topic: DailyFinancialNewsTopic,
        val messageFa: String
    ) : DailyFinancialNewsUiState
}

/**
 * ViewModel driving the Dashboard's Google Search-grounded Daily Financial News & Tips feed.
 *
 * Manages per-topic same-day caching in memory + SharedPreferences, cooperative coroutine
 * cancellation on topic switches, and transparent error propagation (never substituting mock news).
 */
class DailyFinancialNewsFeedViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val newsService by lazy { FirebaseAiGoogleSearchNewsService() }
    private val prefs by lazy {
        application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val memoryCache = mutableMapOf<String, DailyFinancialNewsFeed>()

    private val _selectedTopic = MutableStateFlow(DailyFinancialNewsTopic.ALL)
    val selectedTopic: StateFlow<DailyFinancialNewsTopic> = _selectedTopic.asStateFlow()

    private val _uiState = MutableStateFlow<DailyFinancialNewsUiState>(DailyFinancialNewsUiState.Idle)
    val uiState: StateFlow<DailyFinancialNewsUiState> = _uiState.asStateFlow()

    private var activeLoadJob: Job? = null

    fun ensureInitialLoaded(userContext: DailyFinancialNewsUserContext) {
        if (_uiState.value is DailyFinancialNewsUiState.Idle) {
            loadFeed(
                topic = _selectedTopic.value,
                userContext = userContext,
                forceRefresh = false
            )
        }
    }

    fun selectTopic(
        topic: DailyFinancialNewsTopic,
        userContext: DailyFinancialNewsUserContext
    ) {
        if (_selectedTopic.value == topic && _uiState.value is DailyFinancialNewsUiState.Success) {
            return
        }
        _selectedTopic.value = topic
        loadFeed(topic = topic, userContext = userContext, forceRefresh = false)
    }

    fun refreshCurrentTopic(userContext: DailyFinancialNewsUserContext) {
        loadFeed(
            topic = _selectedTopic.value,
            userContext = userContext,
            forceRefresh = true
        )
    }

    private fun loadFeed(
        topic: DailyFinancialNewsTopic,
        userContext: DailyFinancialNewsUserContext,
        forceRefresh: Boolean
    ) {
        val todayJalali = JalaliCalendarEngine.todayJalali()
        val cacheKey = "${todayJalali}_${topic.name}"

        if (!forceRefresh) {
            memoryCache[cacheKey]?.let { cached ->
                _uiState.value = DailyFinancialNewsUiState.Success(cached)
                return
            }
            readSameDayDiskCache(topic, todayJalali)?.let { diskCached ->
                memoryCache[cacheKey] = diskCached
                _uiState.value = DailyFinancialNewsUiState.Success(diskCached)
                return
            }
        }

        activeLoadJob?.cancel()
        activeLoadJob = viewModelScope.launch {
            _uiState.value = DailyFinancialNewsUiState.Loading(topic)
            try {
                val liveFeed = newsService.fetchDailyGroundedFeed(
                    topic = topic,
                    userContext = userContext
                )
                memoryCache[cacheKey] = liveFeed
                persistSameDayDiskCache(liveFeed)
                _uiState.value = DailyFinancialNewsUiState.Success(liveFeed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Google Search daily financial news timed out", e)
                _uiState.value = DailyFinancialNewsUiState.Error(
                    topic = topic,
                    messageFa = "زمان جستجوی اخبار مالی در گوگل به پایان رسید. اتصال اینترنت را بررسی کرده و دوباره تلاش کنید."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch Google Search daily financial news", e)
                val detail = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "خطا در دریافت اخبار و نکات مالی از جستجوی گوگل."
                _uiState.value = DailyFinancialNewsUiState.Error(
                    topic = topic,
                    messageFa = detail
                )
            }
        }
    }

    private fun readSameDayDiskCache(
        topic: DailyFinancialNewsTopic,
        todayJalali: String
    ): DailyFinancialNewsFeed? {
        val raw = prefs.getString("$KEY_PREFIX${topic.name}", null) ?: return null
        val parsed = DailyFinancialNewsFeedEngine.deserializeFeedFromCacheJson(raw) ?: return null
        return if (parsed.fetchedDateJalali == todayJalali && parsed.items.isNotEmpty()) {
            parsed
        } else {
            null
        }
    }

    private fun persistSameDayDiskCache(feed: DailyFinancialNewsFeed) {
        runCatching {
            val serialized = DailyFinancialNewsFeedEngine.serializeFeedToCacheJson(feed)
            prefs.edit().putString("$KEY_PREFIX${feed.topic.name}", serialized).apply()
        }.onFailure { err ->
            Log.w(TAG, "Unable to persist daily financial news cache", err)
        }
    }
}
