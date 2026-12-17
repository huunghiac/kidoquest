package com.example.kidoquest.story

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.kidoquest.R

@Composable
internal fun rememberQuestionVoiceAction(activity: Activity, voice: QuestionVoiceInput, beforeListening: () -> Unit): () -> Unit {
    val keyboard = LocalSoftwareKeyboardController.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val permission = Manifest.permission.RECORD_AUDIO
    val prefs = remember(activity) { activity.getSharedPreferences("story_voice_permission", Activity.MODE_PRIVATE) }
    var showPermission by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val hasPermission = { ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED }
    val start = {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            keyboard?.hide()
            beforeListening()
            voice.start()
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) start() else {
            voice.deny()
            showSettings = !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        }
    }
    DisposableEffect(voice, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) voice.cancel() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); voice.cancel() }
    }
    val continueWithPermission = {
        if (hasPermission()) start()
        else if (prefs.getBoolean("requested", false) && !ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)) {
            voice.deny()
            showSettings = true
        } else {
            prefs.edit().putBoolean("requested", true).apply()
            launcher.launch(permission)
        }
    }
    if (showPermission) AlertDialog(
        onDismissRequest = { showPermission = false },
        text = { Text(stringResource(R.string.story_voice_privacy)) },
        confirmButton = { TextButton(onClick = {
            showPermission = false
            prefs.edit().putBoolean("disclosed", true).apply()
            continueWithPermission()
        }) { Text(stringResource(R.string.story_voice_allow)) } },
        dismissButton = { TextButton(onClick = { showPermission = false }) { Text(stringResource(R.string.setup_close)) } },
    )
    if (showSettings) AlertDialog(
        onDismissRequest = { showSettings = false },
        text = { Text(stringResource(R.string.story_voice_denied)) },
        confirmButton = { TextButton(onClick = {
            showSettings = false
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.packageName, null)))
        }) { Text(stringResource(R.string.story_voice_settings)) } },
        dismissButton = { TextButton(onClick = { showSettings = false }) { Text(stringResource(R.string.setup_close)) } },
    )
    return {
        when {
            voice.listening -> voice.stop()
            voice.processing -> Unit
            !prefs.getBoolean("disclosed", false) || ActivityCompat.shouldShowRequestPermissionRationale(activity, permission) -> showPermission = true
            else -> continueWithPermission()
        }
    }
}