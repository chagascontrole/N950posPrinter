package com.example.mpn950printer.repository

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.example.mpn950printer.network.MercadoPagoApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PrintRepository(
    private val context: Context,
    private val api: MercadoPagoApi = MercadoPagoApi()
) {
    suspend fun connect(accessToken: String, terminalId: String): Result<String> =
        api.validateTerminal(accessToken, terminalId)

    suspend fun sendImageToPrinter(
        accessToken: String,
        terminalId: String,
        externalRefPrefix: String,
        imageUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
            ?: return@withContext Result.failure(IllegalStateException("Não foi possível ler a imagem."))

        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val extRef = "${externalRefPrefix.ifBlank { "n950-img" }}-${System.currentTimeMillis()}".take(64)
        api.printImage(accessToken, terminalId, extRef, base64)
    }
}
