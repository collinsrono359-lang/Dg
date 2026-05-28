package com.chatworld.app.utils

import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import androidx.activity.result.ActivityResultLauncher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultAppHelper @Inject constructor(@ApplicationContext private val ctx: Context) {

    /** Returns true if ChatWorld is the default SMS app */
    fun isDefaultSmsApp(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = ctx.getSystemService(Context.ROLE_SERVICE) as RoleManager
            roleManager.isRoleHeld(RoleManager.ROLE_SMS)
        } else {
            Telephony.Sms.getDefaultSmsPackage(ctx) == ctx.packageName
        }
    }

    /** Returns true if the device even supports setting a default SMS app */
    fun canSetDefaultSmsApp(): Boolean {
        return ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    }

    /** Get the intent to request default SMS role (Android 10+) */
    fun getRequestDefaultSmsRoleIntent(): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = ctx.getSystemService(Context.ROLE_SERVICE) as RoleManager
            if (!roleManager.isRoleHeld(RoleManager.ROLE_SMS)) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
            } else null
        } else {
            if (Telephony.Sms.getDefaultSmsPackage(ctx) != ctx.packageName) {
                Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).apply {
                    putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, ctx.packageName)
                }
            } else null
        }
    }

    /** Launch default SMS app request from an activity */
    fun requestDefaultSmsApp(
        activity: Activity,
        launcher: ActivityResultLauncher<Intent>?
    ) {
        val intent = getRequestDefaultSmsRoleIntent() ?: return
        launcher?.launch(intent) ?: activity.startActivityForResult(intent, 999)
    }
}
