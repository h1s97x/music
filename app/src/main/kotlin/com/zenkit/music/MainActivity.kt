package com.zenkit.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.zenkit.music.ui.MusicApp
import com.zenkit.music.ui.MusicViewModel
import com.zenkit.music.ui.theme.MusicTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MusicViewModel by viewModels {
        MusicViewModel.factory(application as MusicApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MusicTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MusicApp(viewModel)
                }
            }
        }
    }
}
