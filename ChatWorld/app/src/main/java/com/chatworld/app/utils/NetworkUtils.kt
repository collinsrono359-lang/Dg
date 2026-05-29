package com.chatworld.app.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkUtils @Inject constructor(@ApplicationContext private val ctx: Context) {

    fun isOnline(): Boolean = try {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Exception) { false }

    fun requireOnline(onOffline: () -> Unit, onOnline: suspend () -> Unit): suspend () -> Unit = {
        if (!isOnline()) onOffline() else onOnline()
    }
}

/** Wraps a Supabase/network call: returns Result.failure with a friendly error if offline */
suspend fun <T> withNetwork(networkUtils: NetworkUtils, block: suspend () -> T): Result<T> {
    if (!networkUtils.isOnline()) {
        return Result.failure(NoConnectivityException())
    }
    return runCatching { block() }
}

class NoConnectivityException : Exception("No internet connection. Please check your network and try again.")
