package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "neighbor_contacts")
data class NeighborContactEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val phone: String,
  val houseReference: String,
  val createdAtMillis: Long = System.currentTimeMillis(),
)
