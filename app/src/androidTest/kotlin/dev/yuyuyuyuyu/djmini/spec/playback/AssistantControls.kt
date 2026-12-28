package dev.yuyuyuyuyu.djmini.spec.playback

import android.Manifest
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import androidx.test.platform.app.InstrumentationRegistry

fun assistantControls(): MediaController.TransportControls {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val context = instrumentation.targetContext
    instrumentation.uiAutomation.adoptShellPermissionIdentity(Manifest.permission.MEDIA_CONTENT_CONTROL)
    return try {
        context
            .getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(null)
            .single { it.packageName == context.packageName }
            .transportControls
    } finally {
        instrumentation.uiAutomation.dropShellPermissionIdentity()
    }
}
