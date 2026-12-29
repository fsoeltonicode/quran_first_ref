package com.quranfirst.app.presentation.focus

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.FocusSessionRuntimeStatus
import com.quranfirst.app.application.focus.SelectableTargetApp

/**
 * Renders only applications the user explicitly selected in Android's system
 * picker. The UI never queries or enumerates installed packages.
 */
@Composable
internal fun TargetAppPickerCard(
    state: FocusPrototypeUiState,
    onAddApp: () -> Unit,
    onSelectionChanged: (String, Boolean) -> Unit,
    onRenameApp: (String, String) -> Unit,
) {
    val editingPackage = remember { mutableStateOf<String?>(null) }
    val displayNameDraft = remember { mutableStateOf("") }
    val sessionActive =
        state.focusSessionRuntimeStatus == FocusSessionRuntimeStatus.RUNNING ||
            state.focusSessionRuntimeStatus == FocusSessionRuntimeStatus.STARTING

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "Aplikasi untuk sesi ini",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Tekan Tambah aplikasi untuk membuka pemilih Android. Pilih aplikasi apa pun yang ditampilkan di sana, satu per satu; tidak ada daftar aplikasi target yang di-hardcode.",
                style = MaterialTheme.typography.bodySmall,
            )

            Button(
                onClick = onAddApp,
                enabled = !state.targetAppsLoading && !sessionActive,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.targetAppsLoading) "Menambahkan..." else "Tambah aplikasi")
            }

            if (state.targetAppsLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Text(
                state.targetAppsMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!state.targetAppsLoading && state.selectableTargetApps.isEmpty()) {
                Text(
                    "Belum ada aplikasi dipilih.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            state.selectableTargetApps.forEach { app ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SelectedTargetAppIcon(app)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    ) {
                        Text(
                            app.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (!app.metadataComplete) {
                            val hasDisplayLabel = app.customDisplayName ||
                                app.displayName != "Nama aplikasi tidak tersedia"
                            val hasOriginalIcon = app.iconPngBase64.isNotBlank()
                            val metadataMessage = when {
                                !hasDisplayLabel && !hasOriginalIcon ->
                                    "Nama dan ikon asli tidak tersedia. Atur nama tampilan agar mudah dikenali."
                                !hasDisplayLabel ->
                                    "Nama aplikasi asli tidak tersedia. Atur nama tampilan agar mudah dikenali."
                                !hasOriginalIcon ->
                                    "Ikon asli tidak tersedia; inisial dibuat dari nama tampilan."
                                else -> null
                            }
                            if (metadataMessage != null) {
                                Text(
                                    metadataMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val metadataSummary = app.metadataDiagnostics
                                .joinToString(" · ") { item -> item.stage + "=" + item.outcome }
                            if (metadataSummary.isNotBlank()) {
                                Text(
                                    "Diagnostik lokal: " + metadataSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                enabled = !sessionActive,
                                onClick = {
                                    editingPackage.value = app.packageName
                                    displayNameDraft.value = if (
                                        app.customDisplayName || app.metadataComplete
                                    ) app.displayName else ""
                                },
                            ) {
                                Text(if (app.customDisplayName) "Ubah nama" else "Atur nama")
                            }
                            TextButton(
                                enabled = !sessionActive,
                                onClick = { onSelectionChanged(app.packageName, false) },
                            ) {
                                Text("Hapus")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                "Dipilih: " + state.selectedTargetPackages.size + " aplikasi",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "Pilihan hanya tersimpan sementara di perangkat dan perlu dipilih kembali setelah Quran First ditutup.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val editingApp = state.selectableTargetApps.firstOrNull {
        it.packageName == editingPackage.value
    }
    if (editingApp != null) {
        AlertDialog(
            onDismissRequest = { editingPackage.value = null },
            title = { Text("Nama tampilan aplikasi") },
            text = {
                OutlinedTextField(
                    value = displayNameDraft.value,
                    onValueChange = { displayNameDraft.value = it.take(40) },
                    label = { Text("Nama tampilan") },
                    placeholder = { Text("Misalnya: WhatsApp") },
                    supportingText = {
                        Text("Nama ini hanya disimpan sementara di perangkat.")
                    },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = displayNameDraft.value.trim().isNotEmpty(),
                    onClick = {
                        onRenameApp(editingApp.packageName, displayNameDraft.value)
                        editingPackage.value = null
                    },
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPackage.value = null }) {
                    Text("Batal")
                }
            },
        )
    }
}

/**
 * Loads the icon only for a package the user selected. If Android cannot
 * provide it, a neutral initials placeholder is generated from the label.
 */
@Composable
private fun SelectedTargetAppIcon(app: SelectableTargetApp) {
    val iconBitmap = remember(app.iconPngBase64) {
        runCatching {
            if (app.iconPngBase64.isBlank()) {
                null
            } else {
                val bytes = Base64.decode(app.iconPngBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        }.getOrNull()
    }
    val iconModifier = Modifier
        .size(48.dp)
        .clip(RoundedCornerShape(12.dp))

    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = "Ikon aplikasi ${app.displayName}",
            modifier = iconModifier,
        )
    } else {
        // This is a neutral initials placeholder, not an app logo. It is
        // derived only from a readable label or the user's local alias.
        val initials = when {
            app.customDisplayName -> initialsFor(app.displayName)
            app.displayName == "Nama aplikasi tidak tersedia" -> "?"
            app.displayName.isNotBlank() -> initialsFor(app.displayName)
            else -> "?"
        }
        Box(
            modifier = iconModifier
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .semantics {
                    contentDescription = "Ikon inisial aplikasi ${app.displayName}: $initials"
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                initials,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

private fun initialsFor(displayName: String): String {
    val words = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val initials = when {
        words.size >= 2 -> words.take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
        words.size == 1 -> words.single().take(2).uppercase()
        else -> "?"
    }
    return initials.ifBlank { "?" }
}
