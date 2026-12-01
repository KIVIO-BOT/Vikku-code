package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CloudRunResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val runtimeLabel: String
)

data class HttpTestResponse(
    val statusCode: Int,
    val durationMs: Long,
    val headers: Map<String, String>,
    val body: String,
    val error: String? = null
)

class CloudRunnerService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun runInCloudSandbox(
        endpointUrl: String,
        languageId: String,
        fileName: String,
        sourceCode: String
    ): Result<CloudRunResult> = withContext(Dispatchers.IO) {
        runCatching {
            val (pistonLang, version) = when (languageId.lowercase()) {
                "python" -> "python" to "3.10.0"
                "java" -> "java" to "15.0.2"
                "c" -> "c" to "10.2.0"
                "cpp" -> "c++" to "10.2.0"
                "php" -> "php" to "8.2.3"
                "typescript" -> "typescript" to "5.0.3"
                "nodejs", "javascript" -> "javascript" to "18.15.0"
                else -> throw IllegalArgumentException("Cloud Sandbox does not support $languageId")
            }

            val payload = JSONObject().apply {
                put("language", pistonLang)
                put("version", version)
                put("files", JSONArray().put(JSONObject().apply {
                    put("name", fileName)
                    put("content", sourceCode)
                }))
            }

            val req = Request.Builder()
                .url(endpointUrl.trim())
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Cloud Runner HTTP ${resp.code}: ${raw.take(200)}")
                }
                val json = JSONObject(raw)
                val run = json.optJSONObject("run") ?: json
                val compile = json.optJSONObject("compile")
                val compileErr = compile?.optString("stderr").orEmpty()
                val stdout = run.optString("stdout")
                val stderr = listOf(compileErr, run.optString("stderr"))
                    .filter { it.isNotBlank() }
                    .joinToString("\n")
                val exitCode = run.optInt("code", if (stderr.isEmpty()) 0 else 1)
                CloudRunResult(
                    stdout = stdout,
                    stderr = stderr,
                    exitCode = exitCode,
                    runtimeLabel = "${json.optString("language", pistonLang)} ${json.optString("version", version)}"
                )
            }
        }
    }

    suspend fun executeHttpRequest(
        method: String,
        url: String,
        headers: Map<String, String>,
        bodyText: String
    ): HttpTestResponse = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val cleanUrl = url.trim()
            require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                "URL must start with http:// or https://"
            }
            val builder = Request.Builder().url(cleanUrl)
            headers.forEach { (k, v) ->
                if (k.isNotBlank()) builder.addHeader(k.trim(), v.trim())
            }
            val upperMethod = method.uppercase()
            val reqBody = if (upperMethod in listOf("POST", "PUT", "PATCH")) {
                val contentType = headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
                    ?: "application/json"
                bodyText.toRequestBody(contentType.toMediaType())
            } else {
                null
            }
            builder.method(upperMethod, reqBody)

            client.newCall(builder.build()).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val respHeaders = mutableMapOf<String, String>()
                for (i in 0 until resp.headers.size) {
                    respHeaders[resp.headers.name(i)] = resp.headers.value(i)
                }
                HttpTestResponse(
                    statusCode = resp.code,
                    durationMs = elapsed,
                    headers = respHeaders,
                    body = resp.body?.string().orEmpty()
                )
            }
        } catch (e: Exception) {
            HttpTestResponse(
                statusCode = 0,
                durationMs = System.currentTimeMillis() - start,
                headers = emptyMap(),
                body = "",
                error = e.localizedMessage ?: e.toString()
            )
        }
    }
}
