package com.cityguide.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Remembers who is logged in, also after the app is closed (SharedPreferences). */
class Session(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    private val _user = MutableStateFlow(read())

    /** null = nobody is logged in. MainActivity watches this to choose the first screen. */
    val user: StateFlow<LoginResult?> = _user.asStateFlow()

    private fun read(): LoginResult? {
        val token = prefs.getString("token", null) ?: return null
        return LoginResult(token, prefs.getInt("userId", 0), prefs.getString("username", "")!!)
    }

    fun save(login: LoginResult) {
        prefs.edit {
            putString("token", login.token)
            putInt("userId", login.userId)
            putString("username", login.username)
        }
        _user.value = login
    }

    fun clear() {
        prefs.edit { clear() }
        _user.value = null
    }
}
