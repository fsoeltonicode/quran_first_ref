package com.quranfirst.app.presentation.focus

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.FocusSessionRuntimeStatus
import com.quranfirst.app.application.focus.SelectableTargetApp

/**
 * Shows selected Focus targets and, on demand, a transient in-app catalog of
 * launcher activities returned by the scoped Android package query.
 */
@Composable
internal fun TargetAppPickerCard(
    state: FocusPrototypeUiState,
    onAddApp: () -> Unit,
    onSelectionChanged: (String, Boolean) -> Unit,
    onCatalogSelectionChanged: (String, Boolean) -> Unit,
    onDismissPicker: () -> Unit,
) {
    val searchQuery = remember(state.targetAppPickerOpen) { mutableStateOf("") }
    val sessionActive =
        state.focusSessionRuntimeStatus == FocusSessionRuntimeStatus.RUNNING ||
            state.focusSessionRuntimeStatus == FocusSessionRuntimeStatus.STARTING
    val visibleApps = state.launchableTargetApps.filter { app ->
        val query = searchQuery.value.trim()
        query.isEmpty() ||
            app.displayName.contains(query, ignoreCase = true) ||
            app.packageName.contains(query, ignoreCase = true)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Aplikasi untuk sesi ini", style = MaterialTheme.typography.titleMedium)
            Text(
                "Pilih aplikasi yang memiliki entri launcher di perangkat ini.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = onAddApp,
                enabled = !state.targetAppsLoading && !sessionActive,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.targetAppsLoading) "Memuat aplikasi..." else "Tambah aplikasi")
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
                Text("Belum ada aplikasi dipilih.", style = MaterialTheme.typography.bodyMedium)
            }

            state.selectableTargetApps.forEach { app ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SelectedTargetAppIcon(app)
                    Column(
                        modifier = Modifier.weight(1f).padding(vertical = 4.dp),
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
                            Text(
                                "Nama atau ikon asli tidak tersedia dari Android.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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

            Spacer(Modifier.height(2.dp))
            Text(
                "Dipilih: " + state.selectedTargetPackages.size + " aplikasi",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "Pilihan sesi hanya tersimpan selama proses Quran First berjalan; pilih kembali setelah proses aplikasi dimulai ulang.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (state.targetAppPickerOpen) {
        AlertDialog(
            onDismissRequest = onDismissPicker,
            title = { Text("Pilih aplikasi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery.value,
                        onValueChange = { searchQuery.value = it.take(80) },
                        label = { Text("Cari aplikasi") },
                        placeholder = { Text("Nama aplikasi atau package") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Pilih satu atau beberapa aplikasi. Daftar ini hanya dimuat saat pemilih dibuka.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (visibleApps.isEmpty()) {
                        Text(
                            if (state.launchableTargetApps.isEmpty()) {
                                "Tidak ada aplikasi launcher yang ditemukan."
                            } else {
                                "Tidak ada aplikasi yang cocok dengan pencarian."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(visibleApps, key = { it.packageName }) { app ->
                                val checked = app.packageName in state.selectedTargetPackages
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .testTag("target-app-option")
                                        .toggleable(
                                            value = checked,
                                            role = Role.Checkbox,
                                            onValueChange = {
                                                onCatalogSelectionChanged(app.packageName, it)
                                            },
                                        )
                                        .semantics {
                                            contentDescription = if (checked) {
                                                "Hapus pilihan ${app.displayName}"
                                            } else {
                                                "Pilih ${app.displayName}"
                                            }
                                        }
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    SelectedTargetAppIcon(app)
                                    Column(modifier = Modifier.weight(1f)) {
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
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = null,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissPicker) { Text("Selesai") }
            },
        )
    }
}

@Composable
private fun SelectedTargetAppIcon(app: SelectableTargetApp) {
    val iconBitmap = remember(app.iconPngBase64) {
        runCatching {
            if (app.iconPngBase64.isBlank()) null else {
                val bytes = Base64.decode(app.iconPngBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        }.getOrNull()
    }
    val iconModifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = "Ikon aplikasi ${app.displayName}",
            modifier = iconModifier,
        )
    } else {
        val initials = initialsFor(app.displayName)
        Box(
            modifier = iconModifier.background(MaterialTheme.colorScheme.secondaryContainer)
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
