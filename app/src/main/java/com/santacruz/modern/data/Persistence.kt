package com.santacruz.modern.data

/** Implementations must replace the stored value atomically or throw without replacing it. */
interface Persistence {
    fun read(): String?
    fun write(value: String)
}

class MemoryPersistence(initial: String? = null) : Persistence {
    private var value: String? = initial

    @Synchronized
    override fun read(): String? = value

    @Synchronized
    override fun write(value: String) {
        this.value = value
    }
}
