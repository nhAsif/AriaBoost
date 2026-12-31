package com.ariaboost.app.component.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NetworkState(
    val connected: Boolean = true,
    val isWifi: Boolean = false,
    val isMetered: Boolean = false,
)

class NetworkMonitor(
    context: Context,
    private val onNetworkChanged: (NetworkState) -> Unit = {},
) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val _state = MutableStateFlow(readCurrentState())
    val state: StateFlow<NetworkState> = _state.asStateFlow()

    private var lastNetworkId: String? = null
    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            val next = readCurrentState()
            val changed = lastNetworkId != null && lastNetworkId != network.toString()
            lastNetworkId = network.toString()
            _state.value = next
            if (changed) onNetworkChanged(next)
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            val next = NetworkState(
                connected = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                isWifi = networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                isMetered = !networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            )
            if (next != _state.value) {
                _state.value = next
                onNetworkChanged(next)
            }
        }

        override fun onLost(network: Network) {
            val next = readCurrentState()
            _state.value = next
            onNetworkChanged(next)
        }
    }

    fun register() {
        val manager = cm ?: return
        if (registered) return
        runCatching {
            manager.registerDefaultNetworkCallback(callback)
            registered = true
        }
    }

    fun unregister() {
        val manager = cm ?: return
        if (!registered) return
        runCatching {
            manager.unregisterNetworkCallback(callback)
            registered = false
        }
    }

    private fun readCurrentState(): NetworkState {
        val manager = cm ?: return NetworkState()
        val active = manager.activeNetwork ?: return NetworkState(connected = false)
        val caps = manager.getNetworkCapabilities(active) ?: return NetworkState(connected = false)
        return NetworkState(
            connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
            isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
        )
    }
}
