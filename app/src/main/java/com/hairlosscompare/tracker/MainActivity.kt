package com.hairlosscompare.tracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier

/** The store's pictures: the example without its note, and a drawn head where the emulator has no scalp. Never in the app people get. */
var storePictures = false
    private set

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        storePictures = BuildConfig.WALK && intent.getBooleanExtra("store", false)
        enableEdgeToEdge()
        setContent { AppTheme { Root(model) } }
    }

    override fun onStart() {
        super.onStart()
        model.refresh()
    }
}

@Composable
private fun Root(model: AppModel) {
    if (!model.ready) return Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    val holder = rememberSaveableStateHolder()
    val page = model.pages.lastOrNull()
    BackHandler(enabled = page != null || (model.diary.plan != null && model.tab != Tab.Today)) { if (page != null) model.back() else model.tab = Tab.Today }

    if (model.diary.plan == null) {
        if (page == Page.Setup) SetupScreen(model) else WelcomeScreen(model)
        return
    }
    when (page) {
        null, Page.Setup -> Scaffold(
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = tab == model.tab,
                            onClick = { model.tab = tab },
                            icon = {
                                Icon(when (tab) { Tab.Today -> Icons.Outlined.CalendarMonth; Tab.Photos -> Icons.Outlined.PhotoCamera; Tab.Shedding -> Icons.AutoMirrored.Outlined.ShowChart; Tab.Prices -> Icons.Outlined.Sell }, contentDescription = null)
                            },
                            label = { Text(tab.words) },
                            colors = NavigationBarItemDefaults.colors(selectedTextColor = MaterialTheme.colorScheme.onSurface),
                        )
                    }
                }
            },
        ) { room ->
            Box(Modifier.padding(bottom = room.calculateBottomPadding())) {
                // Each tab keeps its place while another is open.
                holder.SaveableStateProvider(model.tab.name) {
                    when (model.tab) {
                        Tab.Today -> TodayScreen(model)
                        Tab.Photos -> PhotosScreen(model)
                        Tab.Shedding -> SheddingScreen(model)
                        Tab.Prices -> PricesScreen(model)
                    }
                }
            }
        }
        Page.Settings -> SettingsScreen(model)
        Page.MyPlan -> PlanScreen(model)
        Page.Sources -> SourcesScreen(model)
        Page.Comb -> CombScreen(model)
        is Page.Camera -> CameraScreen(model, page)
        is Page.Align -> AlignScreen(model, page)
        is Page.One -> OneScreen(model, page)
        is Page.Blind -> BlindScreen(model, page)
    }
}
