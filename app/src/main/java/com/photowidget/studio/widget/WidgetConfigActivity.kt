package com.photowidget.studio.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.photowidget.studio.MainActivity
import com.photowidget.studio.data.Repository
import com.photowidget.studio.model.Design
import com.photowidget.studio.ui.DesignImage
import com.photowidget.studio.ui.StudioTheme

/** Shown by the launcher when a widget is added (or reconfigured): pick a saved design. */
class WidgetConfigActivity : ComponentActivity() {
    private val designs = mutableStateOf(emptyList<Design>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(Activity.RESULT_CANCELED, result(widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val repo = Repository.get(this)
        setContent {
            StudioTheme(repo.appPalette) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.systemBarsPadding().padding(16.dp)) {
                        Text("Choose a design", style = MaterialTheme.typography.headlineMedium)
                        if (designs.value.isEmpty()) {
                            Text("No saved designs yet. Create one, then come back.", Modifier.padding(vertical = 16.dp))
                            Button(onClick = { startActivity(Intent(this@WidgetConfigActivity, MainActivity::class.java)) }) {
                                Text("Create a design")
                            }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(150.dp),
                            contentPadding = PaddingValues(vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(designs.value, key = { it.id }) { design ->
                                Card(Modifier.fillMaxWidth().clickable { choose(widgetId, design) }) {
                                    Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        DesignImage(design, Modifier.fillMaxWidth(), ratio = 1f)
                                        Text(design.name, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        designs.value = Repository.get(this).designs()
    }

    private fun result(widgetId: Int) = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

    private fun choose(widgetId: Int, design: Design) {
        Repository.get(this).bind(widgetId, design.id)
        WidgetUpdater.updateAsync(this, intArrayOf(widgetId))
        setResult(Activity.RESULT_OK, result(widgetId))
        finish()
    }
}
