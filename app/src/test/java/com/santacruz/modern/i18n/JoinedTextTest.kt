package com.santacruz.modern.i18n

import org.junit.Assert.*
import org.junit.Test

class JoinedTextTest {
    @Test fun nestedTextRendersEachLeafOnceRatherThanOncePerCharacter() {
        var renders = 0
        val leaf = object : CharSequence {
            override fun toString(): String {
                check(++renders <= 20) { "Nested text repeatedly rendered the same leaf" }
                return "Fictional account"
            }
            override val length get() = toString().length
            override fun get(index: Int) = toString()[index]
            override fun subSequence(startIndex: Int, endIndex: Int) = toString().subSequence(startIndex, endIndex)
        }
        var text: CharSequence = leaf
        repeat(6) { text = joinedText("[", text, "]") }
        assertEquals("[[[[[[Fictional account]]]]]]", text.toString())
        assertEquals(1, renders)
        assertEquals('[', text[0])
        assertEquals(2, renders)
        assertEquals("[[", text.subSequence(0, 2).toString())
        assertEquals(3, renders)
    }
}
