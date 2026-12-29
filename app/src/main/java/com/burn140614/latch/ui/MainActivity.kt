package com.burn140614.latch.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import com.burn140614.latch.core.SessionController
import com.burn140614.latch.core.VolumeComboTracker

class MainActivity : ComponentActivity() {
    private val viewModel: LatchViewModel by viewModels()
    private var combo: VolumeComboTracker? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionsResult()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0C1514"))
        )
        combo = VolumeComboTracker(
            holdMs = 900L,
            consumeSingles = { true },
            onTrigger = { viewModel.onComboPressed() }
        )
        setContent {
            LatchTheme {
                HomeRoute(
                    vm = viewModel,
                    onRequestRuntimePermissions = ::requestRuntimePermissions
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            val consumed = combo?.onKeyEvent(event) == true
            if (consumed) return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onResume() {
        super.onResume()
        SessionController.mainVisible = true
        viewModel.onResume()
    }

    override fun onPause() {
        SessionController.mainVisible = false
        viewModel.onPause()
        combo?.reset()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.refresh()
    }

    private fun requestRuntimePermissions() {
        val permissions = mutableListOf(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }
}
