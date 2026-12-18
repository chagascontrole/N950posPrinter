package com.example.mpn950printer.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.mpn950printer.repository.PrintRepository
import com.example.mpn950printer.storage.ConfigStorage
import com.example.mpn950printer.storage.HomeShortcutsConfig
import kotlinx.coroutines.launch

@Composable
fun AppNavGraph() {
    val context = LocalContext.current
    val storage = remember { ConfigStorage(context) }
    val repo = remember { PrintRepository(context) }
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(storage.load()) }
    var accessToken by remember { mutableStateOf(config.accessToken) }
    var terminalId by remember { mutableStateOf(config.terminalId) }
    var extRefPrefix by remember { mutableStateOf(config.externalReferencePrefix) }

    var shortcuts by remember { mutableStateOf(storage.loadShortcuts()) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var textToPrint by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun disconnectToConfig() {
        selectedImageUri = null
        statusMessage = "Desconectado do terminal."
        navController.navigate("connect") {
            popUpTo("connect") { inclusive = true }
        }
    }

    fun openAndroidAction(intent: Intent, label: String) {
        runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            statusMessage = "Abrindo $label..."
        }.onFailure {
            statusMessage = "Não foi possível abrir $label: ${it.message}"
        }
    }

    NavHost(navController = navController, startDestination = "connect") {
        composable("connect") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Conexão Mercado Pago NEWLAND_N950", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Certifique-se de que o hotspot do aparelho está ativo e há rota para api.mercadopago.com.",
                    style = MaterialTheme.typography.bodySmall
                )

                ConfigFieldRow(
                    label = "Access Token",
                    value = accessToken,
                    onValueChange = { accessToken = it },
                    isSecret = true,
                    onSave = {
                        storage.saveField("access_token", accessToken)
                        statusMessage = "Access Token salvo."
                    },
                    onClear = {
                        accessToken = ""
                        storage.clearField("access_token")
                        statusMessage = "Access Token limpo."
                    }
                )

                ConfigFieldRow(
                    label = "Terminal ID (ex.: NEWLAND_N950__SERIAL)",
                    value = terminalId,
                    onValueChange = { terminalId = it },
                    onSave = {
                        storage.saveField("terminal_id", terminalId)
                        statusMessage = "Terminal ID salvo."
                    },
                    onClear = {
                        terminalId = ""
                        storage.clearField("terminal_id")
                        statusMessage = "Terminal ID limpo."
                    }
                )

                ConfigFieldRow(
                    label = "Prefixo external_reference",
                    value = extRefPrefix,
                    onValueChange = { extRefPrefix = it },
                    onSave = {
                        storage.saveField("ext_ref", extRefPrefix)
                        statusMessage = "Prefixo salvo."
                    },
                    onClear = {
                        extRefPrefix = ""
                        storage.clearField("ext_ref")
                        statusMessage = "Prefixo limpo."
                    }
                )

                Button(
                    enabled = !isLoading && accessToken.isNotBlank() && terminalId.isNotBlank(),
                    onClick = {
                        isLoading = true
                        statusMessage = null
                        scope.launch {
                            val res = repo.connect(accessToken, terminalId)
                            isLoading = false
                            res.fold(
                                onSuccess = { msg ->
                                    config = storage.load()
                                    statusMessage = msg
                                    navController.navigate("picker")
                                },
                                onFailure = { err -> statusMessage = err.message }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isLoading) "Conectando..." else "Conectar")
                }

                statusMessage?.let { Text(it) }
            }
        }

        composable("picker") {
            val imageLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri ->
                if (uri != null) {
                    selectedImageUri = uri
                    navController.navigate("print")
                }
            }

            val fileManagerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    selectedImageUri = uri
                    statusMessage = "Arquivo selecionado: ${uri.lastPathSegment ?: uri}"
                    navController.navigate("print")
                }
            }

            val cameraLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.TakePicturePreview()
            ) { bitmap ->
                statusMessage = if (bitmap != null) {
                    "Foto capturada (${bitmap.width}x${bitmap.height}). Use 'Escolher imagem' para selecionar arquivo salvo ou envie texto."
                } else {
                    "Captura de câmera cancelada."
                }
            }

            val cameraPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                if (granted) {
                    cameraLauncher.launch(null)
                } else {
                    statusMessage = "Permissão de câmera negada."
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Selecionar imagem & Página Inicial", style = MaterialTheme.typography.titleLarge)
                Text("Terminal ativo: ${terminalId.trim()}")

                Button(
                    onClick = { imageLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Escolher imagem no dispositivo")
                }

                HorizontalDivider()

                Text("Impressão rápida de texto", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = textToPrint,
                    onValueChange = { textToPrint = it },
                    label = { Text("Texto para imprimir no NEWLAND_N950") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = !isLoading && textToPrint.isNotBlank(),
                    onClick = {
                        isLoading = true
                        scope.launch {
                            val res = repo.sendTextToPrinter(accessToken, terminalId, extRefPrefix, textToPrint)
                            isLoading = false
                            statusMessage = res.fold(onSuccess = { "Texto: $it" }, onFailure = { it.message ?: "Erro" })
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isLoading) "Enviando texto..." else "Imprimir texto")
                }

                HorizontalDivider()

                Text("Página inicial da máquina (habilitar / desabilitar)", style = MaterialTheme.typography.titleMedium)

                ShortcutToggleRow("Bluetooth", shortcuts.bluetooth) {
                    shortcuts = shortcuts.copy(bluetooth = it); storage.saveShortcuts(shortcuts)
                }
                ShortcutToggleRow("Configurações", shortcuts.settings) {
                    shortcuts = shortcuts.copy(settings = it); storage.saveShortcuts(shortcuts)
                }
                ShortcutToggleRow("Gerenciador de arquivos", shortcuts.fileManager) {
                    shortcuts = shortcuts.copy(fileManager = it); storage.saveShortcuts(shortcuts)
                }
                ShortcutToggleRow("Câmera", shortcuts.camera) {
                    shortcuts = shortcuts.copy(camera = it); storage.saveShortcuts(shortcuts)
                }
                ShortcutToggleRow("Impressão", shortcuts.print) {
                    shortcuts = shortcuts.copy(print = it); storage.saveShortcuts(shortcuts)
                }
                ShortcutToggleRow("Home", shortcuts.home) {
                    shortcuts = shortcuts.copy(home = it); storage.saveShortcuts(shortcuts)
                }

                OutlinedButton(
                    enabled = !isLoading,
                    onClick = {
                        isLoading = true
                        scope.launch {
                            val res = repo.applyHomeShortcutsToTerminal(accessToken, terminalId, extRefPrefix, shortcuts)
                            isLoading = false
                            statusMessage = res.fold(onSuccess = { "Página inicial: $it" }, onFailure = { it.message ?: "Erro" })
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sincronizar página inicial na máquina")
                }

                Text("Ações diretas no dispositivo", style = MaterialTheme.typography.titleMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = shortcuts.bluetooth,
                        onClick = { openAndroidAction(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth") },
                        modifier = Modifier.weight(1f)
                    ) { Text("Bluetooth") }
                    OutlinedButton(
                        enabled = shortcuts.settings,
                        onClick = { openAndroidAction(Intent(Settings.ACTION_SETTINGS), "Configurações") },
                        modifier = Modifier.weight(1f)
                    ) { Text("Configurações") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = shortcuts.fileManager,
                        onClick = { fileManagerLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Arquivos") }
                    OutlinedButton(
                        enabled = shortcuts.camera,
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            if (granted) cameraLauncher.launch(null)
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Câmera") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        enabled = shortcuts.print,
                        onClick = { navController.navigate("print") },
                        modifier = Modifier.weight(1f)
                    ) { Text("Impressão") }
                    OutlinedButton(
                        enabled = shortcuts.home,
                        onClick = {
                            openAndroidAction(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), "Home")
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Home") }
                }

                OutlinedButton(
                    onClick = { disconnectToConfig() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Desconectar e voltar")
                }

                statusMessage?.let { Text(it) }
            }
        }

        composable("print") {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Imprimir no NEWLAND_N950", style = MaterialTheme.typography.titleLarge)
                Text("Arquivo: ${selectedImageUri?.lastPathSegment ?: "nenhum"}")

                Button(
                    enabled = !isLoading && selectedImageUri != null,
                    onClick = {
                        val uri = selectedImageUri ?: return@Button
                        isLoading = true
                        scope.launch {
                            val res = repo.sendImageToPrinter(accessToken, terminalId, extRefPrefix, uri)
                            isLoading = false
                            statusMessage = res.fold(onSuccess = { it }, onFailure = { it.message ?: "Erro" })
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isLoading) "Enviando..." else "Imprimir imagem")
                }

                OutlinedTextField(
                    value = textToPrint,
                    onValueChange = { textToPrint = it },
                    label = { Text("Texto para imprimir") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    enabled = !isLoading && textToPrint.isNotBlank(),
                    onClick = {
                        isLoading = true
                        scope.launch {
                            val res = repo.sendTextToPrinter(accessToken, terminalId, extRefPrefix, textToPrint)
                            isLoading = false
                            statusMessage = res.fold(onSuccess = { it }, onFailure = { it.message ?: "Erro" })
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Imprimir texto")
                }

                OutlinedButton(
                    onClick = {
                        selectedImageUri = null
                        navController.popBackStack()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Escolher nova imagem")
                }

                OutlinedButton(
                    onClick = {
                        selectedImageUri = null
                        statusMessage = "Sessão da máquina encerrada."
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Desconectar da máquina")
                }

                OutlinedButton(
                    onClick = { disconnectToConfig() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Desconectar e conectar outra máquina")
                }

                statusMessage?.let { Text(it) }
            }
        }
    }
}

@Composable
private fun ShortcutToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ConfigFieldRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit,
    isSecret: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            visualTransformation = if (isSecret) PasswordVisualTransformation() else VisualTransformation.None,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSave) { Text("Salvar") }
            OutlinedButton(onClick = onClear) { Text("Limpar") }
        }
    }
}
