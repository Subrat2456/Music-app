package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.model.SAInstrumentRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SA Music Studio", appName)
    }

    @Test
    fun `instrument catalog loads 112 plus instruments`() {
        val registry = SAInstrumentRegistry()
        assertTrue("Expected at least 112 instruments", registry.getAll().size >= 112)
        assertTrue(registry.getCategories().contains("Indian"))
        assertTrue(registry.getCategories().contains("Piano & Keyboard"))
    }

    @Test
    fun `activity launches cleanly in portrait mode`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertTrue(activity.findViewById<android.view.View>(R.id.screen_stage_container) != null)
        assertTrue(activity.findViewById<android.view.View>(R.id.left_panel_container) != null)
        controller.pause().stop().destroy()
    }

    @Test
    @Config(qualifiers = "land")
    fun `activity launches cleanly in landscape mode`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertEquals(Configuration.ORIENTATION_LANDSCAPE, activity.resources.configuration.orientation)
        assertTrue(activity.findViewById<android.view.View>(R.id.screen_stage_container) != null)
        assertTrue(activity.findViewById<android.view.View>(R.id.left_panel_container).visibility == android.view.View.VISIBLE)
        controller.pause().stop().destroy()
    }
}
