package com.example.data.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val wireName: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String,
): String {
    val user = Firebase.auth.currentUser
    val providerIds = user?.providerData?.map { it.providerId }.orEmpty()
    val payload = JSONObject().apply {
        put("error", error.message ?: error::class.java.simpleName)
        put("operationType", operationType.wireName)
        put("path", path)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("email", user?.email ?: JSONObject.NULL)
                put("emailVerified", user?.isEmailVerified ?: false)
                put("providerCount", providerIds.size)
                put("providers", JSONArray(providerIds))
            }
        )
    }
    Log.e("FirestoreError", payload.toString(), error)

    return when ((error as? FirebaseFirestoreException)?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Access denied for $path. Please verify you are signed in with the right Google account."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "Your session expired. Please sign in with Google again."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Cloud sync is temporarily offline. Changes will retry automatically."
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "Requested record was not found in cloud storage."
        else -> error.localizedMessage ?: "Cloud sync error during ${operationType.wireName}."
    }
}
