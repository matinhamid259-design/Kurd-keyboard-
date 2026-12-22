package com.example.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import com.example.ime.KurdKeyboardService

object ImeStatusHelper {

    fun isKeyboardEnabled(context: Context): Boolean {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            ?: return false
        val expectedPkg = context.packageName
        val expectedService = KurdKeyboardService::class.java.name
        return imm.enabledInputMethodList.any { info ->
            info.packageName == expectedPkg && info.serviceName == expectedService
        }
    }

    fun isKeyboardSelected(context: Context): Boolean {
        return try {
            val defaultIme = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            ).orEmpty()
            val expected = "${context.packageName}/${KurdKeyboardService::class.java.name}"
            val shortExpected = "${context.packageName}/.ime.KurdKeyboardService"
            defaultIme == expected || defaultIme == shortExpected
        } catch (_: Exception) {
            false
        }
    }

    fun openInputMethodSettings(context: Context) {
        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun showInputMethodPicker(context: Context) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.showInputMethodPicker()
    }
}
