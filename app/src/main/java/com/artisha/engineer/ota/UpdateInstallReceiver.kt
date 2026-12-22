package com.artisha.engineer.ota

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Receives PackageInstaller session status callbacks. No file URI or path is exposed to the user. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_INSTALL_STATUS) AppUpdater.get(context).handleInstallerStatus(context, intent)
    }
    companion object { const val ACTION_INSTALL_STATUS = "com.artisha.engineer.ota.INSTALL_STATUS" }
}
