package com.qoodle.android.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qoodle.android.data.AvatarRegistry
import com.qoodle.android.data.HtmlText
import com.qoodle.android.data.orEmptyObjects
import com.qoodle.android.ui.components.CookieIconBox
import com.qoodle.android.ui.components.ExpressiveInfoChip
import com.qoodle.android.ui.components.SettingsGroup
import com.qoodle.android.ui.theme.LocalUiSettings
import com.qoodle.android.ui.theme.tr
import com.qoodle.android.viewmodel.MoodleViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    vm: MoodleViewModel,
    nav: NavController,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp,
) {
    val info by vm.siteInfo.collectAsState()
    val ui = LocalUiSettings.current
    val context = LocalContext.current
    val avatarVersion by AvatarRegistry.version.collectAsState()
    val avatarBitmap by produceState<ImageBitmap?>(null, avatarVersion) {
        value = withContext(Dispatchers.IO) {
            AvatarRegistry.current(context)?.let { file ->
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            }
        }
    }

    var badges by remember { mutableStateOf<List<String>>(emptyList()) }
    var editing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scope.launch {
            badges = try {
                vm.api.userBadges(vm.me).optJSONArray("badges").orEmptyObjects()
                    .map { HtmlText.inlineText(it.optString("name", "")) }
                    .filter { it.isNotBlank() }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    val defaultFullName = info?.fullname ?: vm.session.fullname ?: ""
    val displayName = ui.profileName.ifBlank { defaultFullName }

    if (editing) {
        EditProfileDialog(
            initialName = ui.profileName,
            fallbackName = defaultFullName,
            initialBio = ui.profileBio,
            avatarBitmap = avatarBitmap,
            onDismiss = { editing = false },
            onSave = { newName, newBio ->
                vm.updateUiSettings {
                    it.copy(
                        profileName = newName.trim(),
                        profileBio = newBio.trim(),
                    )
                }
                editing = false
            },
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            top = 12.dp,
            end = 20.dp,
            bottom = 12.dp + bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SettingsGroup(
                {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ProfileAvatar(
                            avatarBitmap = avatarBitmap,
                            sizeDp = 84,
                            showEditBadge = true,
                            onClick = { editing = true },
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = displayName.ifBlank { tr("Студент", "Student") },
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                        if (!info?.username.isNullOrBlank()) {
                            Text(
                                text = "@${info?.username}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (ui.profileBio.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = ui.profileBio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = info?.sitename ?: vm.session.siteName ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = info?.siteurl ?: vm.session.site ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "userid: ${info?.userid ?: vm.me} · Moodle ${info?.release ?: ""} · API: ${info?.functions?.size ?: 0}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(onClick = { editing = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Настроить профиль", "Customize Profile"))
                        }
                    }
                },
            )
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExpressiveInfoChip(
                    value = "Raw API",
                    icon = Icons.Filled.Code,
                    onClick = { nav.navigate(Routes.RAW) },
                )
            }
        }

        if (badges.isNotEmpty()) {
            item {
                Text(tr("Бейджи (${badges.size})", "Badges (${badges.size})"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    badges.forEach { b ->
                        ExpressiveInfoChip(value = b, icon = Icons.Filled.EmojiEvents)
                    }
                }
            }
        }

        item {
            val profileTitleStr = tr("Профиль", "Profile")
            SettingsGroup(
                {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { nav.navigate(Routes.webview("${vm.session.site}/user/profile.php?id=${vm.me}", profileTitleStr)) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Filled.Public, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Открыть полный профиль в браузере", "Open full profile in web"))
                        }
                        OutlinedButton(
                            onClick = {
                                vm.logout()
                                nav.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Выйти", "Sign Out"))
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun ProfileAvatar(
    avatarBitmap: ImageBitmap?,
    sizeDp: Int,
    showEditBadge: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (avatarBitmap != null) {
            Image(
                bitmap = avatarBitmap,
                contentDescription = tr("Фото профиля", "Profile picture"),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(sizeDp.dp)
                    .clip(CircleShape),
            )
        } else {
            CookieIconBox(
                icon = Icons.Filled.Person,
                selected = true,
                sizeDp = sizeDp,
            )
        }
        if (showEditBadge) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(26.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    fallbackName: String,
    initialBio: String,
    avatarBitmap: ImageBitmap?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(initialName) }
    var bio by remember { mutableStateOf(initialBio) }
    var photoError by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val err = withContext(Dispatchers.IO) { AvatarRegistry.set(context, uri) }
                photoError = err
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Профиль (локально)", "Profile (local)")) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProfileAvatar(
                    avatarBitmap = avatarBitmap,
                    sizeDp = 76,
                    showEditBadge = false,
                    onClick = { imagePicker.launch("image/*") },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = { imagePicker.launch("image/*") }) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Выбрать фото", "Choose Photo"))
                    }
                    if (avatarBitmap != null) {
                        IconButton(onClick = {
                            photoError = null
                            AvatarRegistry.delete(context)
                        }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = tr("Удалить фото", "Remove photo"),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
                photoError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("Имя", "Display Name")) },
                    placeholder = {
                        if (fallbackName.isNotBlank()) Text(fallbackName)
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text(tr("О себе (Bio)", "Bio")) },
                    placeholder = { Text(tr("Например: CS '28 · люблю матан", "e.g. CS '28 · Calculus enjoyer")) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, bio) }) {
                Text(tr("Сохранить", "Save"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Отмена", "Cancel"))
            }
        },
    )
}
