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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
) {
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
                            Text(
                                "Nama atau ikon tidak tersedia. Target tetap dipakai karena Anda memilihnya langsung.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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
                    }
                    TextButton(
                        enabled = !sessionActive,
                        onClick = { onSelectionChanged(app.packageName, false) },
                    ) {
                        Text("Hapus")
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
}

/**
 * Loads the icon only for a package the user selected. If Android cannot
 * provide its icon, a neutral generic placeholder is shown instead.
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
        // Never fabricate a brand icon from a package label. A generic
        // fallback is shown when metadata was not available; selection identity
        // remains valid because Android returned the explicit component.
        Box(
            modifier = iconModifier
                .background(MaterialTheme.colorScheme.errorContainer)
                .semantics {
                    contentDescription = "Ikon aplikasi ${app.displayName} tidak tersedia"
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "!",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}
