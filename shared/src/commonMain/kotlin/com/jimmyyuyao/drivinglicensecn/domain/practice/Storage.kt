package com.jimmyyuyao.drivinglicensecn.domain.practice

/** A null file is absent. A null reply means the operation could not be verified. */
data class Slots(val a: String? = null, val b: String? = null)

interface PracticeStore {
    fun read(done: (Slots?) -> Unit)
    fun write(expected: Slots, slot: Int, content: String, done: (Slots?) -> Unit)
}
