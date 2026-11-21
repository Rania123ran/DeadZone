package com.deadzone.core.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.deadzone.core.data.config.AppConfig
import com.deadzone.core.domain.model.ConnectivityState
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.HttpURLConnection
import java.net.URL

class ConnectivityMonitor(
    context: Context,
    private val config: AppConfig = AppConfig(),
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _state = MutableStateFlow(ConnectivityState.OFFLINE)
    val state: StateFlow<ConnectivityState> = _state.asStateFlow()

    private var consecutiveProbeSuccesses = 0
    private var probeJob: Job? = null

    init {
        registerNetworkCallback()
        startActiveProbeLoop()
    }

    private fun registerNetworkCallback() {
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        connectivityManager.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                triggerProbe()
            }

            override fun onLost(network: Network) {
                consecutiveProbeSuccesses = 0
                _state.value = ConnectivityState.OFFLINE
            }
        })
    }

    fun triggerProbe() {
        probeJob?.cancel()
        probeJob = coroutineScope.launch {
            probeOnce()
        }
    }

    suspend fun probeOnce(): ConnectivityState = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        var success = false
        var rtt = 0L

        try {
            val url = URL(config.pingUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = config.pingTimeoutMs.toInt()
                readTimeout = config.pingTimeoutMs.toInt()
                requestMethod = "HEAD"
                useCaches = false
            }

            val responseCode = connection.responseCode
            rtt = System.currentTimeMillis() - start
            success = (responseCode in 200..399)
            connection.disconnect()
        } catch (_: Exception) {
            success = false
        }

        if (success) {
            consecutiveProbeSuccesses++
        } else {
            consecutiveProbeSuccesses = 0
        }

        val newState = when {
            consecutiveProbeSuccesses >= config.requiredConsecutiveSuccesses -> {
                if (rtt > 1500) ConnectivityState.WEAK else ConnectivityState.ONLINE
            }
            success -> ConnectivityState.WEAK
            else -> ConnectivityState.OFFLINE
        }

        _state.value = newState
        newState
    }

    private fun startActiveProbeLoop() {
        coroutineScope.launch {
            while (isActive) {
                probeOnce()
                delay(15_000L) // Active poll every 15s
            }
        }
    }
}
