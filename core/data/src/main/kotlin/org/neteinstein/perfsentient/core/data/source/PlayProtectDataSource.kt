package org.neteinstein.perfsentient.core.data.source

import android.content.Context
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.safetynet.SafetyNet
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.neteinstein.perfsentient.core.model.HarmfulAppCategory
import org.neteinstein.perfsentient.core.model.HarmfulAppVerdict

/**
 * Apps Google Play Protect lists as potentially harmful (SafetyNet Verify Apps API). The lookup is
 * an IPC call to Google Play services on the phone: Perfsentient sends nothing and needs no network
 * permission. Phones without Play services, or with Play Protect turned off, give an empty list.
 */
class PlayProtectDataSource(private val context: Context) {
    suspend fun harmfulApps(): List<HarmfulAppVerdict> {
        val available = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
        }.getOrDefault(false)
        if (!available) return emptyList()
        val response = withTimeoutOrNull(TIMEOUT_MS) {
            runCatching { SafetyNet.getClient(context).listHarmfulApps().awaitOrNull() }.getOrNull()
        } ?: return emptyList()
        return response.harmfulAppsList.orEmpty()
            .mapNotNull { app -> app.apkPackageName?.let { HarmfulAppVerdict(it, HarmfulAppCategory.fromCode(app.apkCategory)) } }
            .distinctBy { it.packageName }
    }

    private suspend fun <T> Task<T>.awaitOrNull(): T? = suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { task -> continuation.resume(if (task.isSuccessful) task.result else null) }
    }

    private companion object {
        const val TIMEOUT_MS = 20_000L
    }
}
