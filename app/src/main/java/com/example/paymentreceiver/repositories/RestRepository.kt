package com.example.paymentreceiver.repositories

import com.example.paymentreceiver.data.PaymentMessage
import com.google.gson.Gson
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class MessagesWrapper(val messages: List<PaymentMessage>)

class RestRepository {
    companion object {
        const val APPLICATION_ID = "9W3lYkeIpf3JWrjroH4bE9mL5HPC9ZFybVdLgOLn"
        const val CLIENT_KEY = "wPNTqR18DRbZr7UK8jfaIQItw7t7q9xiUX96AWMe"
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun sendMessagesDirectSync(messagesList: List<PaymentMessage>): Boolean {
        if (messagesList.isEmpty()) return false

        try {
            val url = "https://parseapi.back4app.com/functions/updateTransactionStatusV1"

            val jsonWrapper = JSONObject(Gson().toJson(MessagesWrapper(messagesList)))
            val params = JSONObject()
            params.put("messages", jsonWrapper)

            val mediaType = "application/json;charset=utf-8".toMediaType()
            val requestBody = params.toString().toRequestBody(mediaType)

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .addHeader("Content-Type", "application/json")
                .addHeader("X-Parse-Application-Id", APPLICATION_ID)
                .addHeader("X-Parse-REST-API-Key", CLIENT_KEY)
                .build()

            val response = client.newCall(request).execute()
            response.use { resp ->
                if (!resp.isSuccessful) return false
                val bodyString = resp.body.string()
                val json = JSONObject(bodyString)
                if (json.has("error")) {
                    return false
                }
                return json.has("result")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        }
    }

//    fun query(params: JSONObject, listener: OnQueryListener) {
//        val url = "https://parseapi.back4app.com/functions/updateTransactionStatus"
//
//        val mediaType = "application/json;charset=utf-8".toMediaType()
//        val requestBody = params.toString().toRequestBody(mediaType)
//
//        val request = Request.Builder()
//            .url(url)
//            .post(requestBody)
//            .addHeader("Content-Type", "application/json")
//            .addHeader("X-Parse-Application-Id", APPLICATION_ID)
//            .addHeader("X-Parse-REST-API-Key", CLIENT_KEY)
//            .build()
//
//        client.newCall(request).enqueue(object : Callback {
//            override fun onFailure(call: Call, e: IOException) {
//                call.cancel()
//                listener.onError(e.localizedMessage)
//            }
//
//            override fun onResponse(call: Call, response: Response) {
//                try {
//                    val responseBody = response.body?.string().toString()
//                    val json = JSONObject(responseBody)
//
//                    if (json.has("error")) {
//                        listener.onError(json.getString("error"))
//                    } else {
//                        listener.onSuccess(json.getString("result"))
//                    }
//                } catch (e: Exception) {
//                    listener.onError(e.localizedMessage)
//                }
//            }
//        })
//    }

    interface OnQueryListener {
        fun onSuccess(result: String)
        fun onError(error: String?)
    }
}
