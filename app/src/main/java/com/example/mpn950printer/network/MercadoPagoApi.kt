package com.example.mpn950printer.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class MercadoPagoApi(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun validateTerminal(accessToken: String, terminalId: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.mercadopago.com/terminals/v1/list")
                    .addHeader("Authorization", "Bearer ${accessToken.trim()}")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Falha na autenticação/consulta (${resp.code}): $body")
                    }
                    if (!body.contains(terminalId.trim())) {
                        error("Terminal '${terminalId.trim()}' não encontrado na lista da conta.")
                    }
                    "Conectado ao terminal ${terminalId.trim()}"
                }
            }
        }

    suspend fun printImage(
        accessToken: String,
        terminalId: String,
        externalReference: String,
        base64Content: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("type", "print")
                put("external_reference", externalReference)
                put("content", base64Content)
                put("config", JSONObject().apply {
                    put("point", JSONObject().apply {
                        put("terminal_id", terminalId.trim())
                        put("subtype", "image")
                    })
                })
            }

            val req = Request.Builder()
                .url("https://api.mercadopago.com/terminals/v1/actions")
                .addHeader("Authorization", "Bearer ${accessToken.trim()}")
                .addHeader("X-Idempotency-Key", UUID.randomUUID().toString())
                .addHeader("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Erro ao enviar impressão (${resp.code}): $body")
                }
                val actionId = JSONObject(body).optString("id", "enviado")
                "Impressão enviada (ID: $actionId)"
            }
        }
    }
}
