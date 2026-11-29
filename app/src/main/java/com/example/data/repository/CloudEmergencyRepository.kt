package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.location.CapturedLocation
import com.example.data.remote.NeighborhoodDoc
import com.example.data.remote.OperationType
import com.example.data.remote.SosAlertDoc
import com.example.data.remote.UserProfileDoc
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudEmergencyRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Debes conectarte antes de usar la red en tiempo real.")

  fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
    if (userId.isBlank()) {
      emit(null)
      return@flow
    }
    val path = "users/$userId"
    emitAll(
      db.collection("users")
        .document(userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(
            UserProfileDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.GET, path, userId)
          throw error
        }
    )
  }

  fun observeUserNeighborhoods(userId: String): Flow<List<NeighborhoodDoc>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "neighborhoods"
    emitAll(
      db.collection(path)
        .whereArrayContains("memberUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            NeighborhoodDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, path, userId)
          throw error
        }
    )
  }

  fun observeSosAlerts(userId: String): Flow<List<SosAlertDoc>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val path = "sos_alerts"
    emitAll(
      db.collection(path)
        .whereArrayContains("memberUids", userId)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              SosAlertDoc::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
        .catch { error ->
          logStreamError(error, OperationType.LIST, path, userId)
          throw error
        }
    )
  }

  suspend fun ensureUserProfile(): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sin sesión"))
    val docPath = "users/$uid"
    return try {
      val docRef = db.collection("users").document(uid)
      val existing = docRef.get().await()
      if (!existing.exists()) {
        val payload =
          mapOf(
            "userId" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun createNeighborhood(name: String, rawCode: String): Result<String> {
    var docPath = "neighborhoods"
    return try {
      val uid = requireUserId()
      val cleanName = name.trim().take(60)
      require(cleanName.length >= 2) { "El nombre debe tener al menos 2 caracteres." }
      val code = sanitizeCode(rawCode)
      require(code.length in 3..64) { "Código inválido (usa letras, números o guiones)." }

      val docRef = db.collection("neighborhoods").document(code)
      docPath = docRef.path
      val existing = docRef.get().await()
      if (existing.exists()) {
        return Result.failure(IllegalStateException("Ese código de red ya existe. Usa otro o únete a él."))
      }

      val payload =
        mapOf(
          "ownerUid" to uid,
          "name" to cleanName,
          "memberUids" to listOf(uid),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      docRef.set(payload).await()
      setUserNeighborhoodId(uid, code)
      Result.success(code)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun joinNeighborhood(rawCode: String): Result<String> {
    var docPath = "neighborhoods"
    return try {
      val uid = requireUserId()
      val code = sanitizeCode(rawCode)
      require(code.isNotBlank()) { "Ingresa un código de red válido." }

      val docRef = db.collection("neighborhoods").document(code)
      docPath = docRef.path
      val snapshot = docRef.get().await()
      if (!snapshot.exists()) {
        return Result.failure(IllegalStateException("No existe ninguna red vecinal con el código $code."))
      }

      val neighborhood =
        snapshot.toObject(
          NeighborhoodDoc::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        ) ?: return Result.failure(IllegalStateException("No se pudo leer la red vecinal."))

      if (!neighborhood.memberUids.contains(uid)) {
        if (neighborhood.memberUids.size >= 50) {
          return Result.failure(IllegalStateException("Esta red vecinal alcanzó el límite de 50 miembros."))
        }
        val updatedMembers = neighborhood.memberUids + uid
        docRef
          .update(
            mapOf(
              "memberUids" to updatedMembers,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      setUserNeighborhoodId(uid, code)
      Result.success(code)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun leaveNeighborhood(code: String): Result<Unit> {
    var docPath = "neighborhoods/$code"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("neighborhoods").document(code)
      docPath = docRef.path
      val snapshot = docRef.get().await()
      val neighborhood =
        snapshot.toObject(
          NeighborhoodDoc::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      if (neighborhood != null && neighborhood.memberUids.contains(uid)) {
        val remaining = neighborhood.memberUids.filter { it != uid }
        if (remaining.isEmpty() && neighborhood.ownerUid == uid) {
          docRef.delete().await()
        } else if (remaining.isNotEmpty()) {
          docRef
            .update(
              mapOf(
                "memberUids" to remaining,
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
      }
      setUserNeighborhoodId(uid, "")
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun sendSosAlert(
    neighborhood: NeighborhoodDoc,
    location: CapturedLocation?,
    fallbackLocationLabel: String,
  ): Result<String> {
    var docPath = "sos_alerts"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("sos_alerts").document()
      docPath = docRef.path

      val recipients = (neighborhood.memberUids + uid).distinct().take(50)
      val label =
        (location?.address ?: fallbackLocationLabel).trim().ifBlank { "Ubicación desconocida" }.take(200)

      val payload =
        mapOf(
            "senderUid" to uid,
            "neighborhoodId" to neighborhood.id,
            "memberUids" to recipients,
            "status" to "ACTIVE",
            "latitude" to location?.latitude,
            "longitude" to location?.longitude,
            "accuracyMeters" to location?.accuracyMeters?.toDouble(),
            "locationLabel" to label,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
          .filterValues { it != null }

      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun resolveSosAlert(alertId: String): Result<Unit> {
    var docPath = "sos_alerts/$alertId"
    return try {
      requireUserId()
      require(alertId.isNotBlank()) { "ID de alerta inválido" }
      val docRef = db.collection("sos_alerts").document(alertId)
      docPath = docRef.path
      docRef
        .update(
          mapOf(
            "status" to "RESOLVED",
            "resolvedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteSosAlert(alertId: String): Result<Unit> {
    var docPath = "sos_alerts/$alertId"
    return try {
      requireUserId()
      require(alertId.isNotBlank()) { "ID de alerta inválido" }
      val docRef = db.collection("sos_alerts").document(alertId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  private suspend fun setUserNeighborhoodId(uid: String, neighborhoodId: String) {
    val userRef = db.collection("users").document(uid)
    val snap = userRef.get().await()
    if (snap.exists()) {
      userRef
        .update(
          mapOf(
            "neighborhoodId" to neighborhoodId,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
    } else {
      userRef
        .set(
          mapOf(
            "userId" to uid,
            "neighborhoodId" to neighborhoodId,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
    }
  }

  private fun logStreamError(
    error: Throwable,
    operationType: OperationType,
    path: String,
    expectedUid: String,
  ) {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) return
    val toLog = firestoreError ?: error
    if (auth.currentUser?.uid == expectedUid) {
      handleFirestoreError(toLog, operationType, path)
    }
  }

  companion object {
    fun sanitizeCode(raw: String): String =
      raw.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "")

    fun generateDefaultCode(): String {
      val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
      val suffix = (1..5).map { chars.random() }.joinToString("")
      return "VEC-$suffix"
    }
  }
}
