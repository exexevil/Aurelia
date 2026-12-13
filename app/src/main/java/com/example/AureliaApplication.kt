package com.example

import android.app.Application
import com.example.data.MusicLibraryRepository

class AureliaApplication : Application() {

    val libraryRepository: MusicLibraryRepository by lazy {
        MusicLibraryRepository(this)
    }
}
