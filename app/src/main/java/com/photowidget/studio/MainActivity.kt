package com.photowidget.studio

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.photowidget.studio.ui.AppRoot
import com.photowidget.studio.ui.AppViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) open(intent)
        setContent { AppRoot(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        open(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    private fun open(intent: Intent) {
        intent.getStringExtra(EXTRA_DESIGN_ID)?.let { viewModel.edit(it) }
    }

    companion object {
        const val EXTRA_DESIGN_ID = "design_id"
    }
}
