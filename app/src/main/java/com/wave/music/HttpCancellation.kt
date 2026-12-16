package com.wave.music

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resumeWithException

internal data class HttpTextResult(val code: Int, val text: String)

/**
 * Executes a read-only request with a real cancellation link: cancelling the coroutine cancels the
 * OkHttp Call, which also aborts a body read in progress. The response is always closed, including
 * when it arrives after cancellation.
 */
internal suspend fun OkHttpClient.executeTextCancellable(request: Request): HttpTextResult =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { resp ->
                        val text = resp.body.string()
                        if (continuation.isActive) continuation.resume(HttpTextResult(resp.code, text), null)
                    }
                } catch (e: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
            }
        })
    }
