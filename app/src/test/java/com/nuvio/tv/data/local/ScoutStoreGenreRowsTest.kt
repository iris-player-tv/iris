package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import io.mockk.mockk
import com.nuvio.tv.ui.iris.IRIS_SCOUT_EXTRAS_DEFAULT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoutStoreGenreRowsTest {
    private val store = ScoutStore(mockk(relaxed = true), mockk(relaxed = true))
    private val picked = booleanPreferencesKey("picked_row")
    private val genre = booleanPreferencesKey("genre_rows")

    @Test
    fun `genre rows start on`() {
        // Iris : defaut eteint (IRIS_SCOUT_EXTRAS_DEFAULT).
        assertEquals(IRIS_SCOUT_EXTRAS_DEFAULT, store.readSettings(mutablePreferencesOf()).genreRows)
        assertTrue(store.readSettings(mutablePreferencesOf(picked to true)).genreRows)
    }

    @Test
    fun `Scout stays in the menu until the switch is turned off`() {
        assertEquals(IRIS_SCOUT_EXTRAS_DEFAULT, store.readSettings(mutablePreferencesOf()).menuVisible)
        assertFalse(store.readSettings(mutablePreferencesOf(booleanPreferencesKey("menu_visible") to false)).menuVisible)
    }

    @Test
    fun `picked for you switched off earlier keeps the genre rows off`() {
        assertFalse(store.readSettings(mutablePreferencesOf(picked to false)).genreRows)
    }

    @Test
    fun `a saved genre switch wins over picked for you`() {
        assertTrue(store.readSettings(mutablePreferencesOf(picked to false, genre to true)).genreRows)
        assertFalse(store.readSettings(mutablePreferencesOf(picked to true, genre to false)).genreRows)
    }
}
