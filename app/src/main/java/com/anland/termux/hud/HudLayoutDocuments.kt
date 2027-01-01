package com.anland.termux.hud

import android.content.ActivityNotFoundException
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.anland.termux.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

internal class HudLayoutDocuments(private val activity: ComponentActivity) {
    fun interface LayoutImporter {
        @Throws(JSONException::class)
        fun replace(document: JSONObject): Boolean
    }

    private var pendingExport: JSONObject? = null
    private var pendingImport: LayoutImporter? = null

    private val createDocument = activity.registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val document = pendingExport
        pendingExport = null
        if (uri != null) activity.lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val bytes = (document ?: throw IOException("Missing HUD layout export"))
                        .toString(2).toByteArray(Charsets.UTF_8)
                    if (bytes.size > MAX_BYTES) throw IOException("HUD layout exceeds size limit")
                    val output = activity.contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Could not create HUD layout file")
                    output.use { it.write(bytes) }
                }
                showResult(R.string.hud_overlay_layout_exported)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Could not export HUD layout", error)
                showResult(R.string.hud_overlay_layout_export_failed)
            }
        }
    }

    private val openDocument = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) {
            pendingImport = null
        } else activity.lifecycleScope.launch {
            try {
                val importer = pendingImport ?: throw IOException("Missing HUD layout import target")
                val document = withContext(Dispatchers.IO) {
                    val input = activity.contentResolver.openInputStream(uri)
                        ?: throw IOException("Could not open HUD layout file")
                    input.use(::readDocument)
                }
                if (importer.replace(document)) showResult(R.string.hud_overlay_layout_imported)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Could not import HUD layout", error)
                showResult(R.string.hud_overlay_layout_import_failed)
            } finally {
                pendingImport = null
            }
        }
    }

    fun exportLayout(slot: Int, document: JSONObject) {
        if (pendingExport != null) return
        pendingExport = document
        try {
            createDocument.launch("Anland-HUD-Layout-${slot + 1}.json")
        } catch (_: ActivityNotFoundException) {
            pendingExport = null
            showResult(R.string.toast_no_picker)
        }
    }

    fun importLayout(importer: LayoutImporter) {
        if (pendingImport != null) return
        pendingImport = importer
        try {
            openDocument.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        } catch (_: ActivityNotFoundException) {
            pendingImport = null
            showResult(R.string.toast_no_picker)
        }
    }

    private fun showResult(message: Int) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show()
    }

    private fun readDocument(input: InputStream): JSONObject {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (true) {
            val count = input.read(chunk)
            if (count == -1) break
            if (buffer.size() + count > MAX_BYTES) throw IOException("HUD layout exceeds size limit")
            buffer.write(chunk, 0, count)
        }
        val tokener = JSONTokener(buffer.toString(Charsets.UTF_8.name()))
        val document = tokener.nextValue()
        if (document !is JSONObject || tokener.nextClean() != '\u0000')
            throw JSONException("Invalid HUD layout document")
        return document
    }

    private companion object {
        const val TAG = "HudLayoutDocuments"
        const val MAX_BYTES = 16 * 1024 * 1024
    }
}
