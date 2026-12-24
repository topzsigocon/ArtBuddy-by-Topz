package com.topz.artbuddy

import android.os.Bundle
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import java.io.File
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) {
            var open by rememberSaveable { mutableStateOf<String?>(null) }
            val photo = open?.let { File(photoDir(this), it) }
            if (photo?.exists() == true) key(photo.name) { ViewerScreen(photo) { open = null } }
            else GalleryScreen { open = it.name }
        } }
    }
}
