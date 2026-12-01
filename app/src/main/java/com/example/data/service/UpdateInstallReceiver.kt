package com.example.data.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log

/**
 * Receives commit results from Android's PackageInstaller session so in-app APK updates
 * report real user confirmation prompts, signature conflicts, or cancellations instead of failing silently.
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        @Suppress("DEPRECATION")
        val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }

        Log.i(TAG, "PackageInstaller status=$status message=$rawMessage hasConfirmIntent=${confirmIntent != null}")
        GitHubUpdateService.onPackageInstallerCallback(
            context = context,
            status = status,
            statusMessage = rawMessage,
            confirmIntent = confirmIntent
        )
    }

    companion object {
        private const val TAG = "UpdateInstallReceiver"
    }
}
