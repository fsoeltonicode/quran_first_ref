package com.quranfirst.app.presentation.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.FocusSessionRuntimeStatus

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
                "Tekan Tambah aplikasi untuk membuka pilihan dari Android. Pilih aplikasi satu per satu; hanya aplikasi yang Anda pilih yang ditampilkan di sini.",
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
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp),
                    ) {
                        Text(app.displayName, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Dipilih untuk sesi ini",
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
