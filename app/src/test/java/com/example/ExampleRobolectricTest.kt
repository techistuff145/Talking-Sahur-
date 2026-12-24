package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.SahurViewModel
import com.example.ui.state.BodyZone
import com.example.ui.state.SahurMood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Talking Sahur`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Talking Sahur", context.getString(R.string.app_name))
    }

    @Test
    fun `poke zones update mood and increment combo`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SahurViewModel(app)
        vm.onToggleMute() // avoid audio track creation in JVM unit test

        vm.onPoke(BodyZone.HEAD, 0.5f, 0.2f)
        assertEquals(SahurMood.POKE_HEAD, vm.uiState.value.mood)
        assertEquals(1, vm.uiState.value.comboCount)

        vm.onPoke(BodyZone.BELLY, 0.5f, 0.55f)
        assertEquals(SahurMood.POKE_BELLY, vm.uiState.value.mood)
        assertEquals(2, vm.uiState.value.comboCount)

        vm.onPoke(BodyZone.FEET, 0.5f, 0.85f)
        assertEquals(SahurMood.POKE_FEET, vm.uiState.value.mood)
        assertEquals(3, vm.uiState.value.comboCount)
    }

    @Test
    fun `insult detection flags rude words only`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SahurViewModel(app)

        assertTrue(vm.containsInsultOrNegativeWord("you are dumb"))
        assertTrue(vm.containsInsultOrNegativeWord("SHUT UP woodhead!"))
        assertFalse(vm.containsInsultOrNegativeWord("Good morning Sahur"))
        assertFalse(vm.containsInsultOrNegativeWord("tung tung tung"))
    }

    @Test
    fun `badly speaking triggers anger and dismiss returns to smirk`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = SahurViewModel(app)
        vm.onToggleMute()

        vm.triggerBadlySpeakingPrank()
        assertEquals(SahurMood.ANGRY, vm.uiState.value.mood)
        assertTrue(vm.uiState.value.isRoomDarkened)

        vm.dismissFakePrankModal()
        assertNull(vm.uiState.value.activePrankPrompt)
        assertEquals(SahurMood.SMIRK, vm.uiState.value.mood)
        assertFalse(vm.uiState.value.isRoomDarkened)
    }
}
