package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppScreen
import com.example.ui.ArtworkViewerScreen
import com.example.ui.CanvasViewModel
import com.example.ui.ChromaStudioScreen
import com.example.ui.GalleryScreen
import com.example.ui.theme.ChromaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            ChromaTheme {
                val vm: CanvasViewModel = viewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()
                Crossfade(targetState = state.screen, label = "screen") { screen ->
                    when (screen) {
                        AppScreen.GALLERY -> GalleryScreen(viewModel = vm)
                        AppScreen.VIEWER -> ArtworkViewerScreen(viewModel = vm)
                        AppScreen.EDITOR -> ChromaStudioScreen(viewModel = vm)
                    }
                }
            }
        }
    }
}
