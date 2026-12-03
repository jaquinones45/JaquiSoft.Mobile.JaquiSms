package com.jaquisoft.jaquisms.core.utils

import java.util.UUID
import javax.inject.Inject

interface AppClock {
    fun now(): Long
}

class SystemAppClock @Inject constructor() : AppClock {
    override fun now(): Long = System.currentTimeMillis()
}

interface IdGenerator {
    fun newId(): String
}

class UuidGenerator @Inject constructor() : IdGenerator {
    override fun newId(): String = UUID.randomUUID().toString()
}