package com.hairlosscompare.tracker

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class App : Application() {
    val diary by lazy { Diary(this) }
    override fun onCreate() {
        super.onCreate()
        Reminders.createChannel(this)
    }
}

object Site {
    private const val HOME = "https://hairlosscompare.com"
    /** FDA-approved products and FDA-cleared caps only. */
    const val PRICES = "$HOME/api/v1/tracker/android"
    val help = page("/android-app")
    val privacy = page("/legal/privacy")

    /** Every page the app opens says it came from here, so the site can count what the app brings without knowing who tapped. */
    fun page(path: String): Uri = "$HOME$path".toUri().buildUpon().appendQueryParameter("utm_source", "android-app").appendQueryParameter("utm_medium", "app").build()
}

/** Opens a page of the site in the person's own browser. */
fun Context.browse(page: Uri) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, page))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "No browser on this phone opens hairlosscompare.com", Toast.LENGTH_LONG).show()
    }
}

/** Hands one file to an app the person picks. */
fun Context.share(name: String, type: String, write: (File) -> Unit) {
    val file = File(cacheDir, "shared/$name").apply { parentFile?.mkdirs() }
    write(file)
    val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
    val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = android.content.ClipData.newRawUri(null, uri)
    startActivity(Intent.createChooser(send, null))
}

enum class Tab(val words: String) { Today("Today"), Photos("Photos"), Shedding("Shedding"), Prices("Prices") }

/** A screen over the tabs. */
sealed interface Page {
    data object Setup : Page
    data object Settings : Page
    data object MyPlan : Page
    data object Sources : Page
    data object Comb : Page
    data class Camera(val view: String) : Page
    /** A new photo to line up under the first one of its place. */
    data class Align(val view: String, val image: Bitmap, val day: String, val taken: Boolean) : Page
    data class One(val id: String) : Page
    data class Blind(val then: String, val now: String) : Page
}

class AppModel(app: Application) : AndroidViewModel(app) {
    val diary = (app as App).diary
    val prices = PriceBook(app)
    var ready by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var tab by mutableStateOf(Tab.Today)
    val pages = mutableStateListOf<Page>()

    init {
        viewModelScope.launch {
            withContext(Dispatchers.Default) { Engine.load(app.assets.open("engine.js")) }
            ready = true
        }
    }

    fun open(page: Page) { pages.add(page) }
    fun back() { pages.removeLastOrNull() }
    fun swap(page: Page) { back(); open(page) }

    fun refresh() {
        diary.today = Day.today
        viewModelScope.launch { prices.refresh() }
    }

    fun showExample() {
        if (busy) return
        busy = true
        viewModelScope.launch { diary.showExample(); tab = Tab.Today; busy = false }
    }

    fun deleteEverything() {
        pages.clear()
        tab = Tab.Today
        diary.deleteEverything()
    }
}
