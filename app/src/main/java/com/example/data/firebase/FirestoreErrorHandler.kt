package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun handleFirestoreError(
        error: Throwable,
        operationType: OperationType,
        path: String?,
    ) {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Throwable) {
            null
        }
        val providerArray = JSONArray()
        currentUser?.providerData?.forEach { info ->
            providerArray.put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("email", info.email ?: "")
                },
            )
        }
        val payload = JSONObject().apply {
            put("error", error.message ?: error.javaClass.simpleName)
            put("operationType", operationType.name)
            put("path", path ?: "")
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid ?: "")
                    put("email", currentUser?.email ?: "")
                    put("emailVerified", currentUser?.isEmailVerified ?: false)
                    put("providerInfo", providerArray)
                },
            )
        }
        Log.e(TAG, payload.toString(), error)
    }
}
