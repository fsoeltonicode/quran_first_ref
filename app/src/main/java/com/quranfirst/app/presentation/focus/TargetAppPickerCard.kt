package com.quranfirst.app.presentation.focus

import android.graphics.Bitmap
import android.graphics.Canvas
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
import androidx.compose.ui.platform.LocalContext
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
 * provide its icon, a simple initial is shown instead of a broken image.
 */
@Composable
private fun SelectedTargetAppIcon(app: SelectableTargetApp) {
    val context = LocalContext.current
    val iconBitmap = remember(app.packageName) {
        runCatching {
            val drawable = context.packageManager.getApplicationIcon(app.packageName)
            val iconSizePx = 96
            Bitmap.createBitmap(
                iconSizePx,
                iconSizePx,
                Bitmap.Config.ARGB_8888,
            ).also { bitmap ->
                drawable.setBounds(0, 0, iconSizePx, iconSizePx)
                drawable.draw(Canvas(bitmap))
            }.asImageBitmap()
        }.getOrNull()
    }
    val iconModifier = Modifier
        .size(48.dp)
        .clip(RoundedCornerShape(12.dp))

    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = "Logo ${app.displayName}",
            modifier = iconModifier,
        )
    } else {
        Box(
            modifier = iconModifier
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .semantics { contentDescription = "Logo ${app.displayName}" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                app.displayName.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
