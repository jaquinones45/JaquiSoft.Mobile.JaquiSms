package com.jaquisoft.jaquisms.data.engine

/** Daily send window evaluation, including windows that cross midnight. */
object SendWindowPolicy {
    fun contains(hour: Int, startHour: Int, endHour: Int): Boolean =
        if (startHour <= endHour) {
            hour in startHour until endHour
        } else {
            hour >= startHour || hour < endHour
        }
}
