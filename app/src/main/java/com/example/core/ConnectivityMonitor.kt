package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NetworkStatus(
    val isConnected: Boolean = false,
    val isValidated: Boolean = false,
    val transportLabelTr: String = "Bilinmiyor"
) {
    val isInternetUsable: Boolean get() = isConnected && isValidated
}

class ConnectivityMonitor(context: Context) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _status = MutableStateFlow(queryCurrentStatus())
    val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _status.value = queryCurrentStatus()
        }

        override fun onLost(network: Network) {
            _status.value = queryCurrentStatus()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _status.value = mapCapabilities(networkCapabilities)
        }
    }

    fun start() {
        if (registered || connectivityManager == null) return
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, callback)
            registered = true
            _status.value = queryCurrentStatus()
        } catch (_: Exception) {
            _status.value = queryCurrentStatus()
        }
    }

    fun stop() {
        if (!registered || connectivityManager == null) return
        try {
            connectivityManager.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        } finally {
            registered = false
        }
    }

    fun queryCurrentStatus(): NetworkStatus {
        val cm = connectivityManager ?: return NetworkStatus(false, false, "Ağ servisi yok")
        return try {
            val active = cm.activeNetwork ?: return NetworkStatus(false, false, "Bağlantı yok")
            val caps = cm.getNetworkCapabilities(active)
                ?: return NetworkStatus(false, false, "Bağlantı yok")
            mapCapabilities(caps)
        } catch (_: Exception) {
            NetworkStatus(false, false, "Ağ kontrol edilemedi")
        }
    }

    private fun mapCapabilities(caps: NetworkCapabilities): NetworkStatus {
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> if (validated) "Wi-Fi" else "Wi-Fi (Doğrulanmadı)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> if (validated) "Mobil Veri" else "Mobil Veri (Doğrulanmadı)"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> if (hasInternet) "Çevrimiçi" else "Bağlantı yok"
        }
        return NetworkStatus(
            isConnected = hasInternet,
            isValidated = validated,
            transportLabelTr = transport
        )
    }
}
