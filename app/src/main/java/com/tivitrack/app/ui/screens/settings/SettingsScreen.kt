package com.tivitrack.app.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tivitrack.app.BuildConfig
import com.tivitrack.app.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private data class OpenSourceLibraryLicense(
    val name: String,
    val license: String
)

private val openSourceLibraries = listOf(
    OpenSourceLibraryLicense("Jetpack Compose & Material 3", "Apache License 2.0"),
    OpenSourceLibraryLicense("AndroidX Core SplashScreen", "Apache License 2.0"),
    OpenSourceLibraryLicense("AndroidX Room", "Apache License 2.0"),
    OpenSourceLibraryLicense("Retrofit & OkHttp", "Apache License 2.0"),
    OpenSourceLibraryLicense("Kotlinx Serialization", "Apache License 2.0"),
    OpenSourceLibraryLicense("Coil 3", "Apache License 2.0"),
    OpenSourceLibraryLicense("Bouncy Castle (bcprov-jdk18on)", "Bouncy Castle License (MIT-like)")
)

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    bottomBarPadding: Dp,
    onUpdateUserName: (String) -> Unit,
    onExportLocationSelected: (Uri) -> Unit,
    onDismissExportDialog: () -> Unit,
    onConfirmExport: (String) -> Unit,
    onImportFileSelected: (Uri) -> Unit,
    onDismissImportDialog: () -> Unit,
    onConfirmImport: (String) -> Unit,
    onClearImageCache: () -> Unit,
    onResetLibrary: () -> Unit,
    onConsumeStatusMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var resetConfirmationStep by remember { mutableIntStateOf(0) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onConsumeStatusMessage()
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            onExportLocationSelected(uri)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportFileSelected(uri)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = bottomBarPadding + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "settings_title") {
                Text(
                    text = "Ajustes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item(key = "section_profile") {
                SettingsSectionCard(title = "Perfil") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column {
                                Text(
                                    text = uiState.userProfile.name.ifBlank { "Usuario" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Perfil local en SQLite",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        TextButton(onClick = { showEditNameDialog = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Editar")
                        }
                    }
                }
            }

            item(key = "section_backup") {
                SettingsSectionCard(title = "Respaldo y sincronización") {
                    SettingsActionRow(
                        icon = Icons.Rounded.Upload,
                        title = "Exportar respaldo (.tvtbackup)",
                        subtitle = "Cifrado con Argon2id y AES-256-GCM",
                        onClick = {
                            val dateStamp = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                            createBackupLauncher.launch("tivitrack_backup_$dateStamp.tvtbackup")
                        }
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsActionRow(
                        icon = Icons.Rounded.Download,
                        title = "Importar respaldo (.tvtbackup)",
                        subtitle = "Restaura perfil, biblioteca y capítulos vistos",
                        onClick = { openBackupLauncher.launch(arrayOf("*/*")) }
                    )
                }
            }

            item(key = "section_storage") {
                SettingsSectionCard(title = "Almacenamiento") {
                    SettingsActionRow(
                        icon = Icons.Rounded.CleaningServices,
                        title = "Limpiar caché de imágenes",
                        subtitle = "Espacio actual en disco: ${uiState.cacheSizeLabel}",
                        onClick = onClearImageCache
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsActionRow(
                        icon = Icons.Rounded.DeleteSweep,
                        title = "Reiniciar biblioteca",
                        subtitle = "Elimina tus películas, series y caché multimedia",
                        onClick = { resetConfirmationStep = 1 }
                    )
                }
            }

            item(key = "section_about") {
                SettingsSectionCard(title = "Acerca de y licencias") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = Color(0xFF030816),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                contentDescription = "tivi track",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "tivi track",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Versión ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "Este producto utiliza la API de TMDB, pero no está avalado ni certificado por TMDB.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = { showLicensesDialog = true },
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Licencias de código abierto",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomBarPadding + 12.dp, start = 16.dp, end = 16.dp)
        )
    }

    if (showEditNameDialog) {
        EditProfileNameDialog(
            initialName = uiState.userProfile.name,
            onDismiss = { showEditNameDialog = false },
            onSave = { updated ->
                showEditNameDialog = false
                onUpdateUserName(updated)
            }
        )
    }

    if (uiState.pendingExportUri != null) {
        ExportBackupPasswordDialog(
            isWorking = uiState.isBackupWorking,
            errorMessage = uiState.backupDialogError,
            onDismiss = onDismissExportDialog,
            onConfirm = onConfirmExport
        )
    }

    if (uiState.pendingImportUri != null) {
        ImportBackupPasswordDialog(
            warningText = "La importación reemplazará todos los datos actuales de tu biblioteca local y perfil.",
            isWorking = uiState.isBackupWorking,
            errorMessage = uiState.backupDialogError,
            onDismiss = onDismissImportDialog,
            onConfirm = onConfirmImport
        )
    }

    if (resetConfirmationStep == 1) {
        AlertDialog(
            onDismissRequest = { resetConfirmationStep = 0 },
            title = { Text("¿Reiniciar biblioteca?") },
            text = {
                Text(
                    "Se eliminarán todas tus películas, series y capítulos vistos guardados en SQLite junto con la caché multimedia. Tu perfil se mantendrá intacto."
                )
            },
            confirmButton = {
                TextButton(onClick = { resetConfirmationStep = 2 }) {
                    Text(
                        text = "Continuar",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { resetConfirmationStep = 0 }) {
                    Text("Cancelar")
                }
            }
        )
    } else if (resetConfirmationStep == 2) {
        AlertDialog(
            onDismissRequest = { resetConfirmationStep = 0 },
            title = { Text("Confirmación definitiva") },
            text = {
                Text(
                    "Esta acción no se puede deshacer a menos que tengas un respaldo .tvtbackup. ¿Deseas borrar tu biblioteca ahora?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        resetConfirmationStep = 0
                        onResetLibrary()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Eliminar todo")
                }
            },
            dismissButton = {
                TextButton(onClick = { resetConfirmationStep = 0 }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Licencias de código abierto") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    openSourceLibraries.forEach { lib ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = lib.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = lib.license,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text("Cerrar")
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EditProfileNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar nombre") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name) },
                enabled = name.isNotBlank()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
