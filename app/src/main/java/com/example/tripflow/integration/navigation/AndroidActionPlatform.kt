package com.example.tripflow.integration.navigation

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.tripflow.R
import java.io.File

internal class TripFileProvider : FileProvider()

internal class AndroidActionPlatform(private val context: Context) : ActionPlatform {
    override fun open(uri: String): Boolean = start(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))

    override fun chooseNavigation(destination: String, directions: String): Boolean {
        val map = Intent(Intent.ACTION_VIEW, Uri.parse(destination))
        val web = Intent(Intent.ACTION_VIEW, Uri.parse(directions))
        val targets = listOf(map, web).filter { it.resolveActivity(context.packageManager) != null }
        val primary = targets.firstOrNull() ?: return false
        val chooser = Intent.createChooser(primary, context.getString(R.string.choose_navigation_app))
        if (targets.size > 1) chooser.putExtra(Intent.EXTRA_ALTERNATE_INTENTS, arrayOf(web))
        return start(chooser)
    }

    override fun dial(number: String): Boolean =
        start(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))

    override fun message(number: String): Boolean =
        start(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null)))

    override fun copy(text: String): Boolean {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), text))
        return true
    }

    override fun launchApp(packageName: String): Boolean =
        context.packageManager.getLaunchIntentForPackage(packageName)?.let(::start) ?: false

    override fun openFile(file: File, mime: String, chooseApp: Boolean): Boolean {
        val uri = contentUri(file) ?: return false
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).grantRead(uri)
        if (!chooseApp) return start(view)
        if (view.resolveActivity(context.packageManager) == null) return false
        view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(Intent.createChooser(view, context.getString(R.string.trip_action_open_gpx)))
    }

    override fun shareFile(file: File, mime: String): Boolean {
        val uri = contentUri(file) ?: return false
        val share = Intent(Intent.ACTION_SEND).setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri).grantRead(uri)
        if (file.extension.equals("gpx", ignoreCase = true)) share.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (share.resolveActivity(context.packageManager) == null) return false
        return start(Intent.createChooser(share, null))
    }

    private fun contentUri(file: File): Uri? = try {
        FileProvider.getUriForFile(context, "${context.packageName}.tripfiles", file)
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun Intent.grantRead(uri: Uri): Intent = apply {
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
