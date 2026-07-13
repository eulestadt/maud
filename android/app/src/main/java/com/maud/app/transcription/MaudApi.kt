package com.maud.app.transcription

import com.maud.app.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MaudApi @Inject constructor(
    private val client: OkHttpClient,
    private val moshi: Moshi,
) {
    private val baseUrl: String
        get() = BuildConfig.API_BASE_URL.trimEnd('/')

    fun transcribe(file: File): TranscribeResponse {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "audio",
                file.name,
                file.asRequestBody("audio/mp4".toMediaType()),
            )
            .build()

        val request = Request.Builder()
            .url("$baseUrl/v1/transcribe")
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("transcribe ${response.code}: $raw")
            }
            return moshi.adapter(TranscribeResponse::class.java).fromJson(raw)
                ?: throw IllegalStateException("Empty transcribe response")
        }
    }

    fun summarize(transcript: String, titleHint: String? = null): SummarizeResponse {
        val payload = moshi.adapter(SummarizeRequest::class.java).toJson(
            SummarizeRequest(transcript = transcript, titleHint = titleHint)
        )
        val request = Request.Builder()
            .url("$baseUrl/v1/summarize")
            .post(payload.toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("summarize ${response.code}: $raw")
            }
            return moshi.adapter(SummarizeResponse::class.java).fromJson(raw)
                ?: throw IllegalStateException("Empty summarize response")
        }
    }
}

@JsonClass(generateAdapter = true)
data class TranscribeResponse(
    val id: String,
    val text: String = "",
    val utterances: List<UtteranceDto> = emptyList(),
    @Json(name = "speakerCount") val speakerCount: Int = 0,
)

@JsonClass(generateAdapter = true)
data class UtteranceDto(
    val id: String,
    val speaker: String,
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

@JsonClass(generateAdapter = true)
data class SummarizeRequest(
    val transcript: String,
    val titleHint: String? = null,
)

@JsonClass(generateAdapter = true)
data class SummarizeResponse(
    val title: String,
    val gist: String,
    val bullets: List<String> = emptyList(),
    val actionItems: List<ActionItemDto> = emptyList(),
    val model: String = "",
    val generatedAt: String = "",
)

@JsonClass(generateAdapter = true)
data class ActionItemDto(
    val text: String,
    val done: Boolean = false,
)

fun defaultOkHttp(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(180, TimeUnit.SECONDS)
    .writeTimeout(180, TimeUnit.SECONDS)
    .build()
