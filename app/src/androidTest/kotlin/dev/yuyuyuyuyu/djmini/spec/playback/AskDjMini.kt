package dev.yuyuyuyuyu.djmini.spec.playback

import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.AppFunctionSearchSpec
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.ExecuteAppFunctionResponse
import androidx.appfunctions.metadata.AppFunctionMetadata
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

suspend fun askForAlbum(title: String) = askDjMini(functionName = "playAlbum", parameterName = "album", value = title)

suspend fun askForSong(title: String) = askDjMini(functionName = "playSong", parameterName = "title", value = title)

private suspend fun askDjMini(
    functionName: String,
    parameterName: String,
    value: String,
) {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val manager = AppFunctionManager.getInstance(context)!!
    val function = awaitRegistered(manager = manager, packageName = context.packageName, functionName = functionName)
    val response =
        manager.executeAppFunction(
            ExecuteAppFunctionRequest(
                targetPackageName = context.packageName,
                functionIdentifier = function.id,
                functionParameters =
                    AppFunctionData
                        .Builder(function.parameters, function.components)
                        .setString(parameterName, value)
                        .build(),
            ),
        )
    assertIs<ExecuteAppFunctionResponse.Success>(value = response)
}

private suspend fun awaitRegistered(
    manager: AppFunctionManager,
    packageName: String,
    functionName: String,
): AppFunctionMetadata =
    withTimeout(1.minutes) {
        var function = findFunction(manager, packageName, functionName)
        while (function == null) {
            delay(1.seconds)
            function = findFunction(manager, packageName, functionName)
        }
        function
    }

private suspend fun findFunction(
    manager: AppFunctionManager,
    packageName: String,
    functionName: String,
): AppFunctionMetadata? =
    manager
        .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(packageName)))
        .singleOrNull { it.id.endsWith("#$functionName") }
