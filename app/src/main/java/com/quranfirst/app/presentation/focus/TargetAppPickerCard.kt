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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.FocusSessionRuntimeStatus

/**
 * Renders only the finite, supported app catalog supplied by the application
 * layer. It never queries PackageManager or inspects installed packages.
 */
@Composable
internal fun TargetAppPickerCard(
    state: FocusPrototypeUiState,
    onRefresh: () -> Unit,
    onSelectionChanged: (String, Boolean) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    val visibleApps = state.selectableTargetApps.filter {
        it.displayName.contains(searchQuery, ignoreCase = true)
    }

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
                "Pilih aplikasi yang ingin dibatasi selama sesi fokus. Katalog ini hanya menampilkan aplikasi yang sudah didukung Quran First; bukan seluruh inventaris aplikasi perangkat.",
                style = MaterialTheme.typography.bodySmall,
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Cari aplikasi") },
            )

            Button(
                onClick = onRefresh,
                enabled = !state.targetAppsLoading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.targetAppsLoading) "Memuat..." else "Muat ulang aplikasi")
            }

            if (state.targetAppsLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Text(
                state.targetAppsMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!state.targetAppsLoading && state.selectableTargetApps.isNotEmpty() && visibleApps.isEmpty()) {
                Text("Tidak ada hasil untuk pencarian ini.")
            }

            visibleApps.forEach { app ->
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
                            "Aplikasi yang didukung",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Checkbox(
                        enabled = state.focusSessionRuntimeStatus != FocusSessionRuntimeStatus.RUNNING &&
                            state.focusSessionRuntimeStatus != FocusSessionRuntimeStatus.STARTING,
                        checked = app.packageName in state.selectedTargetPackages,
                        onCheckedChange = { checked ->
                            onSelectionChanged(app.packageName, checked)
                        },
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                "Dipilih: " + state.selectedTargetPackages.size + " aplikasi",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                if (state.selectedTargetPackages.isEmpty()) {
                    "Pilih minimal satu aplikasi sebelum memulai sesi."
                } else {
                    "Pilihan berlaku untuk sesi ini dan belum disimpan setelah proses aplikasi dihentikan."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
