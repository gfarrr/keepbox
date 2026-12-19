package com.example.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Bahasa aplikasi: "id" (bawaan) atau "en". State global agar UI langsung berubah. */
object AppLanguageState {
    var code by mutableStateOf("id")
}

/** Pilih teks sesuai bahasa aplikasi aktif. */
fun tr(id: String, en: String): String = if (AppLanguageState.code == "en") en else id
