package kr.stonecold.clonemanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.getValue
import kr.stonecold.clonemanager.ui.CloneManagerScreen
import kr.stonecold.clonemanager.ui.CloneManagerViewModel
import kr.stonecold.clonemanager.ui.theme.AndroidTemplateTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        setContent {
            AndroidTemplateTheme {
                AppUpdateEffect()
                val model: CloneManagerViewModel = viewModel()
                val state by model.state.collectAsStateWithLifecycle()
                CloneManagerScreen(state, model)
            }
        }
    }
}
