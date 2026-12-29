package com.hayalos.launcher

import org.junit.Assert.*
import org.junit.Test

class WidgetWeatherProviderCacheTest {
    @Test fun successfulDataSharedAcrossWidgetsAndLongerCadences(){
        val cache=WidgetWeatherProviderCache()
        val city=City("Test",0.0,0.0)
        var now=0L
        var calls=0
        val weather=Weather(20,0,50,5,emptyList(),1L)
        fun request(minutes:Int)=cache.get(city,minutes,{now}){calls++;weather}
        assertEquals(weather,request(120))
        now=30*60_000L
        assertEquals(weather,request(120))
        now=60*60_000L
        assertEquals(weather,request(120))
        assertEquals(1,calls)
        now=120*60_000L
        assertEquals(weather,request(120))
        assertEquals(2,calls)
    }
    @Test fun failuresBackOffAndCityChangesCannotBurst(){
        val cache=WidgetWeatherProviderCache()
        val a=City("A",0.0,0.0)
        val b=City("B",1.0,1.0)
        var now=0L
        var calls=0
        fun request(city:City)=cache.get(city,30,{now}){calls++;null}
        assertNull(request(a))
        now=10_000
        assertNull(request(b))
        assertNull(request(a))
        assertEquals(1,calls)
        now=120_000
        request(a)
        assertEquals(2,calls)
        now=240_000
        request(a)
        assertEquals(2,calls)
        now=360_000
        request(a)
        assertEquals(3,calls)
    }
}
