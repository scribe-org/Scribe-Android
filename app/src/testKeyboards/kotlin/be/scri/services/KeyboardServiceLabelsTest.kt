// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.services

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks that every keyboard shows its language in the system keyboard list.
 * Samsung only shows the service label there, so each label must name its language.
 * The keyboards are read from the manifest, so a newly added keyboard is checked too.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeyboardServiceLabelsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private data class Keyboard(
        val className: String,
        val label: String,
    )

    private fun keyboardServices(): List<Keyboard> {
        val intent = Intent("android.view.InputMethod").setPackage(context.packageName)
        return context.packageManager
            .queryIntentServices(intent, PackageManager.GET_META_DATA)
            .map { it.serviceInfo }
            .filter { it.permission == android.Manifest.permission.BIND_INPUT_METHOD }
            .map { info: ServiceInfo ->
                Keyboard(info.name, info.loadLabel(context.packageManager).toString())
            }
    }

    @Test
    fun allKeyboardsAreFound() {
        val keyboards = keyboardServices()
        assertTrue("Expected at least the 8 Scribe keyboards, found ${keyboards.size}", keyboards.size >= 8)
    }

    @Test
    fun everyKeyboardLabelNamesItsLanguage() {
        keyboardServices().forEach { keyboard ->
            assertTrue(
                "${keyboard.className} shows \"${keyboard.label}\". " +
                    "Give its <service> in app/src/keyboards/AndroidManifest.xml its own " +
                    "\"Scribe - <Language>\" label.",
                keyboard.label.startsWith(LABEL_PREFIX) &&
                    keyboard.label.removePrefix(LABEL_PREFIX).isNotBlank(),
            )
        }
    }

    @Test
    fun keyboardLabelsAreAllDifferent() {
        val labels = keyboardServices().map { it.label }
        assertEquals("Keyboard labels must be different: $labels", labels.size, labels.toSet().size)
    }

    private companion object {
        const val LABEL_PREFIX = "Scribe - "
    }
}
