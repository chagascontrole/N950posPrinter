package com.example.mpn950printer.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.mpn950printer.network.MercadoPagoApi
import com.example.mpn950printer.storage.HomeShortcutsConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream

class PrintRepository(
    private val context: Context,
    private val api: MercadoPagoApi = MercadoPagoApi()
) {
    private fun sanitizeExtRef(prefix: String, suffix: String): String {
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "").ifBlank { "n950_job" }
        return "${safePrefix}_${suffix}".take(64)
    }

    suspend fun connect(accessToken: String, terminalId: String): Result<String> =
        api.validateTerminal(accessToken, terminalId)

    suspend fun sendImageToPrinter(
        accessToken: String,
        terminalId: String,
        externalRefPrefix: String,
        imageUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        val bitmap = context.contentResolver.openInputStream(imageUri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: return@withContext Result.failure(IllegalStateException("Não foi possível ler a imagem."))

        val targetWidth = 384
        val ratio = if (bitmap.width > 0) bitmap.height.toFloat() / bitmap.width.toFloat() else 1f
        val targetHeight = (ratio * targetWidth).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
        val base64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

        val extRef = sanitizeExtRef(externalRefPrefix, "img_${System.currentTimeMillis()}")
        api.printImage(accessToken, terminalId, extRef, base64)
    }

    suspend fun sendTextToPrinter(
        accessToken: String,
        terminalId: String,
        externalRefPrefix: String,
        text: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Digite um texto antes de imprimir."))
        }
        val formatted = buildString {
            appendLine("=== IMPRESSAO NEWLAND_N950 ===")
            appendLine(trimmed)
            appendLine("================================")
        }
        val extRef = sanitizeExtRef(externalRefPrefix, "txt_${System.currentTimeMillis()}")
        api.printText(accessToken, terminalId, extRef, formatted)
    }

    suspend fun applyHomeShortcutsToTerminal(
        accessToken: String,
        terminalId: String,
        externalRefPrefix: String,
        shortcuts: HomeShortcutsConfig
    ): Result<String> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("bluetooth", shortcuts.bluetooth)
            put("settings", shortcuts.settings)
            put("file_manager", shortcuts.fileManager)
            put("camera", shortcuts.camera)
            put("print", shortcuts.print)
            put("home", shortcuts.home)
        }
        val extRef = sanitizeExtRef(externalRefPrefix, "home_${System.currentTimeMillis()}")
        api.syncHomeShortcuts(accessToken, terminalId, extRef, payload)
    }
}
