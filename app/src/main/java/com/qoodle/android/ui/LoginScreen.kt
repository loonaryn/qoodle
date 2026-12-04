package com.qoodle.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.qoodle.android.data.Session
import com.qoodle.android.ui.components.CookieIconBox
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.viewmodel.MoodleViewModel

@Composable
fun LoginScreen(vm: MoodleViewModel, onLoggedIn: () -> Unit) {
    var site by remember { mutableStateOf(vm.session.site ?: Session.DEFAULT_SITE) }
    var user by remember { mutableStateOf("") }
    var pw by remember { mutableStateOf("") }
    var tokenMode by remember { mutableStateOf(false) }
    var token by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(containerColor = Color.Transparent) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CookieIconBox(icon = Icons.Filled.School, selected = true, sizeDp = 76)
            Spacer(Modifier.height(16.dp))
            Text("Qoodle", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text(
                tr("Material 3 Expressive · Клиент и анализатор оценок", "Material 3 Expressive · LMS Client & Grade Analyzer"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = site,
                onValueChange = { site = it },
                label = { Text(tr("Адрес сайта", "Site URL")) },
                placeholder = { Text(Session.DEFAULT_SITE) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !loading,
            )
            Spacer(Modifier.height(12.dp))

            TabRow(selectedTabIndex = if (tokenMode) 1 else 0) {
                Tab(selected = !tokenMode, onClick = { tokenMode = false }, text = { Text(tr("Логин / пароль", "Username / Password")) })
                Tab(selected = tokenMode, onClick = { tokenMode = true }, text = { Text(tr("Токен", "Token")) })
            }
            Spacer(Modifier.height(12.dp))

            if (!tokenMode) {
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    label = { Text(tr("Логин", "Username")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !loading,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = pw,
                    onValueChange = { pw = it },
                    label = { Text(tr("Пароль (не сохраняется)", "Password (never stored)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPw = !showPw }) {
                            Icon(if (showPw) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = null)
                        }
                    },
                    enabled = !loading,
                )
            } else {
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(tr("Web-service токен", "Web-service token")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !loading,
                )
            }

            error?.let {
                Spacer(Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(it, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }

            val signInErrStr = tr("Ошибка входа", "Sign-in failed")
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    loading = true
                    error = null
                    val cb: (Result<Unit>) -> Unit = { r ->
                        loading = false
                        r.onSuccess { onLoggedIn() }.onFailure { error = it.message ?: signInErrStr }
                    }
                    if (tokenMode) vm.loginWithToken(site, token, cb) else vm.login(site, user, pw, cb)
                },
                enabled = !loading && site.isNotBlank() && (if (tokenMode) token.isNotBlank() else user.isNotBlank()),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (loading) {
                    CircularProgressIndicator(Modifier.height(22.dp).width(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Вход…", "Signing in…"))
                } else {
                    Text(tr("Войти в Qoodle", "Sign in to Qoodle"))
                }
            }
        }
    }
}
