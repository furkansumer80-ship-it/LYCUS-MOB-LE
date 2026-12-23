package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name resolves to Lycus`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Lycus", appName)
    }

    @Test
    fun `service notification strings exist`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context.getString(R.string.service_notification_title))
        assertNotNull(context.getString(R.string.service_action_stop))
    }
}
