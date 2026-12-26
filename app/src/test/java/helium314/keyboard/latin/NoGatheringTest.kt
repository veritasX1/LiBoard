// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode.checkAndConvertCode
import helium314.keyboard.latin.database.Database
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.getEnabledToolbarKeys
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** 2ff3e50a: HeliBoard's gathering of gestures is not in LiBoard, and what it left behind does no harm. */
@RunWith(RobolectricTestRunner::class)
class NoGatheringTest {
    private val ctx = ApplicationProvider.getApplicationContext<App>()

    @Test fun `an older database loses only the gathering table`() {
        val file = ctx.getDatabasePath("alt.db").apply { parentFile!!.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use {
            it.execSQL("CREATE TABLE CLIPBOARD (ID INTEGER PRIMARY KEY, TIMESTAMP INTEGER NOT NULL, PINNED TINYINT NOT NULL, TEXT TEXT, FILE TEXT, MIME_TYPE TEXT)")
            it.execSQL("CREATE TABLE GESTURE_DATA (ID INTEGER PRIMARY KEY, WORD TEXT)")
            it.execSQL("INSERT INTO CLIPBOARD (TIMESTAMP, PINNED, TEXT) VALUES (5, 1, 'bleibt')")
            it.version = 3
        }
        val constructor = Database::class.java.declaredConstructors.first { it.parameterCount == 2 }.apply { isAccessible = true }
        (constructor.newInstance(ctx, "alt.db") as Database).use { db ->
            val tables = db.readableDatabase.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
            assertFalse("GESTURE_DATA" in tables)
            db.readableDatabase.rawQuery("SELECT TEXT FROM CLIPBOARD", null).use { assertTrue(it.moveToFirst()); assertEquals("bleibt", it.getString(0)) }
        }
        Database.copyFromDb(file, ctx)          // a backup, too
        Database.getInstance(ctx).readableDatabase.rawQuery("SELECT TEXT FROM CLIPBOARD", null).use { assertTrue(it.moveToFirst()); assertEquals("bleibt", it.getString(0)) }
    }

    @Test fun `older settings and layouts go on working`() {
        val prefs = ctx.prefs()
        prefs.edit().putInt(Settings.PREF_VERSION_CODE, 15).putBoolean("gesture_data_background_gathering_enabled", true)
            .putString(Settings.PREF_TOOLBAR_KEYS, "BACKGROUND_GATHERING:true|UNDO:true").putString(Settings.PREF_TOOLBAR_CUSTOM_KEY_CODES, "BACKGROUND_GATHERING,-10052,-10053").commit()
        assertEquals(listOf("UNDO"), getEnabledToolbarKeys(prefs).map { it.name })
        checkVersionUpgrade(ctx)
        assertEquals(listOf("UNDO"), getEnabledToolbarKeys(prefs).map { it.name })
        assertFalse("GATHERING" in prefs.getString(Settings.PREF_TOOLBAR_KEYS, "")!!)
        assertTrue(prefs.all.keys.none { it.startsWith("gesture_data") })
        assertEquals(KeyCode.UNSPECIFIED, (-10052).checkAndConvertCode())
        assertEquals(KeyCode.UNSPECIFIED, (-10053).checkAndConvertCode())
    }

    @Test fun `the frame has no indicator`() {
        assertEquals(0, ctx.resources.getIdentifier("backgroundGatheringIndicator", "id", ctx.packageName))
    }
}
