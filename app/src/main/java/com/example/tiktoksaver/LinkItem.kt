package com.example.tiktoksaver

data class LinkItem(
    val id: String,
    val url: String,
    val addedAt: Long,
    val status: String = "Saved",
    val username: String = "",
    val videoId: String = "",
    val filename: String = "",
    val downloadId: Long = 0L
)
