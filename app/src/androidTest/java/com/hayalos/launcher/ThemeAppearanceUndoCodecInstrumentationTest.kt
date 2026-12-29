package com.hayalos.launcher

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemeAppearanceUndoCodecInstrumentationTest {
    @Test fun undoRoundTripPreservesAbsentValuesAndFalseMarkers(){
        val fields=listOf(
            ThemeAppearanceChangePolicy.Field("top.clock.width",ThemeAppearanceChangePolicy.FieldState(null,null),4),
            ThemeAppearanceChangePolicy.Field("dock.icon.radius",ThemeAppearanceChangePolicy.FieldState(2,false),0),
            ThemeAppearanceChangePolicy.Field("poster.background",ThemeAppearanceChangePolicy.FieldState(-1,true),0)
        )
        val undo=ThemeAppearanceChangePolicy.Undo("base",fields)
        val encoded=ThemeAppearanceUndoCodec.encode(undo)!!
        assertEquals(undo,ThemeAppearanceUndoCodec.decode(encoded,"base"))
        assertNull(ThemeAppearanceUndoCodec.decode(encoded,"another"))
        assertNull(ThemeAppearanceUndoCodec.decode(JSONObject(encoded).put("version",2).toString(),"base"))
        val row=JSONObject(encoded).getJSONArray("fields").getJSONObject(0)
        assertNull(ThemeAppearanceUndoCodec.decode(JSONObject(encoded).put("fields",JSONArray().put(row).put(row)).toString(),"base"))
        assertNull(ThemeAppearanceUndoCodec.decode(JSONObject(encoded).put("fields",JSONArray().put(JSONObject(row.toString()).put("marker",1))).toString(),"base"))
    }
}
