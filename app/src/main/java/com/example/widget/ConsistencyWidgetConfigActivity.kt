package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.CadenceApplication
import com.example.data.local.PreferencesRepository
import com.example.ui.components.CalmCard
import com.example.ui.components.CalmPrimaryButton
import com.example.ui.components.CalmSegmentedSelector
import com.example.ui.theme.CadenceTheme
import kotlinx.coroutines.launch

class ConsistencyWidgetConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = application as CadenceApplication
        val prefsRepo = app.preferencesRepository

        setContent {
            val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.local.UserPreferences(),
            )
            var selectedDays by remember { mutableIntStateOf(14) }
            val scope = rememberCoroutineScope()

            CadenceTheme(themeMode = prefs.themeMode) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CalmCard(modifier = Modifier.widthIn(max = 460.dp)) {
                            Text(
                                text = "Consistency Widget Range",
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Choose how many days of focus consistency your home-screen graph displays.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            CalmSegmentedSelector(
                                options = listOf(14, 30),
                                selectedOption = selectedDays,
                                labelFor = { "$it Days" },
                                onSelect = { selectedDays = it },
                                testTagPrefix = "widget_range",
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                CalmPrimaryButton(
                                    text = "Save Widget",
                                    onClick = {
                                        scope.launch {
                                            PreferencesRepository(applicationContext)
                                                .setConsistencyWidgetRangeDays(appWidgetId, selectedDays)
                                            WidgetUpdateDispatcher.refreshAllWidgets(applicationContext)
                                            val resultIntent = Intent().putExtra(
                                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                                appWidgetId,
                                            )
                                            setResult(RESULT_OK, resultIntent)
                                            finish()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
