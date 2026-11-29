package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val neighborhoodId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class NeighborhoodDoc(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val name: String = "",
  val memberUids: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SosAlertDoc(
  @DocumentId val id: String = "",
  val senderUid: String = "",
  val neighborhoodId: String = "",
  val memberUids: List<String> = emptyList(),
  val status: String = "ACTIVE",
  val latitude: Double? = null,
  val longitude: Double? = null,
  val accuracyMeters: Double? = null,
  val locationLabel: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
  val resolvedAt: Timestamp? = null,
)
