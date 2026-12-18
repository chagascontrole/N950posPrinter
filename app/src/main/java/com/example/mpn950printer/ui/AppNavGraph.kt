package com.example.mpn950printer.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.mpn950printer.repository.PrintRepository
import com.example.mpn950printer.storage.ConfigStorage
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

    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    fun disconnectToConfig() {
        selectedImageUri = null
        statusMessage = "Desconectado do terminal."
        navController.navigate("connect") {
            popUpTo("connect") { inclusive = true }
        }
    }

    NavHost(navController = navController, startDestination = "connect") {
        composable("connect") {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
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
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri ->
                if (uri != null) {
                    selectedImageUri = uri
                    navController.navigate("print")
                }
            }

            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Selecionar imagem", style = MaterialTheme.typography.titleLarge)
                Text("Terminal ativo: ${terminalId.trim()}")

                Button(
                    onClick = { launcher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Escolher imagem no dispositivo")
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
                modifier = Modifier.fillMaxSize().padding(16.dp),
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
            visualTransformation = if (isSecret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSave) { Text("Salvar") }
            OutlinedButton(onClick = onClear) { Text("Limpar") }
        }
    }
}
