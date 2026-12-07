package com.phptrainer.app

import com.phptrainer.app.ui.components.SyntaxHighlighter
import com.phptrainer.app.ui.components.TokenKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntaxHighlighterTest {
    private fun kinds(code: String, lang: String) =
        SyntaxHighlighter.tokenize(code, lang).map { code.substring(it.start, it.end) to it.kind }

    @Test
    fun php() {
        val t = kinds("<?php\n\$x = 'a'; // hi\nreturn new Foo(42);", "php")
        assertTrue("\$x" to TokenKind.VARIABLE in t)
        assertTrue("'a'" to TokenKind.STRING in t)
        assertTrue("// hi" to TokenKind.COMMENT in t)
        assertTrue("return" to TokenKind.KEYWORD in t)
        assertTrue("Foo" to TokenKind.TYPE in t)
        assertTrue("42" to TokenKind.NUMBER in t)
    }

    @Test
    fun phpAttributeIsNotAComment() {
        val t = kinds("#[Override]\nfunction a() {}", "php")
        assertTrue(t.none { it.second == TokenKind.COMMENT })
    }

    @Test
    fun escapedQuoteStaysInString() {
        val code = "\"a\\\"b\" + c"
        val t = kinds(code, "ts")
        assertEquals("\"a\\\"b\"" to TokenKind.STRING, t.first())
    }

    @Test
    fun sqlIsCaseInsensitive() {
        val t = kinds("select id FROM users -- c", "sql")
        assertTrue("select" to TokenKind.KEYWORD in t)
        assertTrue("FROM" to TokenKind.KEYWORD in t)
        assertTrue("-- c" to TokenKind.COMMENT in t)
    }

    @Test
    fun unterminatedBlockCommentDoesNotCrash() {
        val t = kinds("/* open", "ts")
        assertEquals(TokenKind.COMMENT, t.single().second)
    }
}
