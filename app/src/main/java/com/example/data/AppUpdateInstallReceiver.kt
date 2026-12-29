package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "AppUpdateInstallRx"

sealed interface AppUpdateInstallStatus {
    data object Idle : AppUpdateInstallStatus
    data object NeedsInstallPermission : AppUpdateInstallStatus
    data class Streaming(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val percent: Int
    ) : AppUpdateInstallStatus
    data object Committing : AppUpdateInstallStatus
    data object AwaitingUserConfirmation : AppUpdateInstallStatus
    data object Success : AppUpdateInstallStatus
    data class Failed(val message: String) : AppUpdateInstallStatus

    val isBusy: Boolean
        get() = this is Streaming || this is Committing
}

class AppUpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val statusCode = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -999)
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()

        when (statusCode) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = extractConfirmIntent(intent)
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    _status.value = AppUpdateInstallStatus.AwaitingUserConfirmation
                    runCatching {
                        context.startActivity(confirmIntent)
                    }.onFailure { err ->
                        Log.e(TAG, "Failed to launch system installer confirmation", err)
                        _status.value = AppUpdateInstallStatus.Failed(
                            err.localizedMessage ?: "Could not open Android app updater."
                        )
                    }
                } else {
                    _status.value = AppUpdateInstallStatus.Failed(
                        "Android did not provide an update confirmation prompt."
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                _status.value = AppUpdateInstallStatus.Success
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                _status.value = AppUpdateInstallStatus.Failed("Update cancelled.")
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                _status.value = AppUpdateInstallStatus.Failed(
                    "Update signature differs from the installed app. Remove the old version or install the matching build."
                )
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                _status.value = AppUpdateInstallStatus.Failed(
                    "This update is incompatible with your device."
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                _status.value = AppUpdateInstallStatus.Failed(
                    "Not enough free storage to install this update."
                )
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                _status.value = AppUpdateInstallStatus.Failed(
                    "Update package was invalid or incomplete. Please try again."
                )
            }

            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                _status.value = AppUpdateInstallStatus.Failed(
                    rawMessage.ifBlank { "Update was blocked by device security settings." }
                )
            }

            else -> {
                val fallback = rawMessage.ifBlank { "Update failed (status $statusCode)." }
                Log.w(TAG, fallback)
                _status.value = AppUpdateInstallStatus.Failed(fallback)
            }
        }
    }

    private fun extractConfirmIntent(intent: Intent): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }
    }

    companion object {
        private val _status = MutableStateFlow<AppUpdateInstallStatus>(AppUpdateInstallStatus.Idle)
        val status: StateFlow<AppUpdateInstallStatus> = _status.asStateFlow()

        fun setStatus(next: AppUpdateInstallStatus) {
            _status.value = next
        }

        fun resetIfNotBusy() {
            if (!_status.value.isBusy) {
                _status.value = AppUpdateInstallStatus.Idle
            }
        }
    }
}
