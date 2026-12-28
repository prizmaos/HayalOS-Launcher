package com.hayalos.launcher

/** Bounded, user-initiated round-trip; only the fresh handle may be removed. */
internal object ExternalStorageProbe {
    enum class Outcome { VERIFIED, NOT_ALLOWED, FAILED, CLEANUP_UNCONFIRMED }
    interface Port<H> {
        fun allowed(): Boolean
        fun create(name: String): H?
        fun write(handle: H, data: ByteArray)
        fun readExactly(handle: H, expectedSize: Int): ByteArray?
        fun delete(handle: H): Boolean
    }
    fun <H:Any> run(port:Port<H>, name:String, data:ByteArray):Outcome {
        if (!port.allowed() || data.isEmpty() || data.size>32 || name.isBlank()) return Outcome.NOT_ALLOWED
        val handle=runCatching{port.create(name)}.getOrNull() ?: return Outcome.FAILED
        var result=Outcome.FAILED
        var cleaned=false
        try {
            if(port.allowed()){
                port.write(handle,data)
                if(port.allowed() && port.readExactly(handle,data.size)?.contentEquals(data)==true && port.allowed()) result=Outcome.VERIFIED
            }
        }catch(_:Exception){result=Outcome.FAILED}
        finally { cleaned=runCatching{port.delete(handle)}.getOrDefault(false) }
        return if(cleaned)result else Outcome.CLEANUP_UNCONFIRMED
    }
}
