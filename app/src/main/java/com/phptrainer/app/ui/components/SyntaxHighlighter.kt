package com.phptrainer.app.ui.components

/** Token kinds produced by [SyntaxHighlighter]. */
enum class TokenKind { PLAIN, KEYWORD, STRING, COMMENT, VARIABLE, NUMBER, TYPE }

data class Token(val start: Int, val end: Int, val kind: TokenKind)

/**
 * Small single-pass highlighter for the languages used in questions
 * (PHP, TypeScript/TSX/JS, SQL, shell, YAML). It only needs to be good
 * enough for short snippets, not a full lexer.
 */
object SyntaxHighlighter {

    private val PHP_KEYWORDS = setOf(
        "abstract", "and", "array", "as", "break", "case", "catch", "class", "clone", "const", "continue",
        "declare", "default", "do", "echo", "else", "elseif", "enum", "extends", "final", "finally", "fn",
        "for", "foreach", "function", "global", "if", "implements", "include", "instanceof", "interface",
        "match", "namespace", "new", "null", "or", "parent", "print", "private", "protected", "public",
        "readonly", "require", "require_once", "return", "self", "static", "switch", "throw", "trait",
        "try", "use", "var", "while", "yield", "true", "false", "int", "string", "bool", "float", "void",
        "mixed", "never", "iterable", "object", "callable", "list", "isset", "unset", "empty", "get", "set",
    )

    private val TS_KEYWORDS = setOf(
        "async", "await", "break", "case", "catch", "class", "const", "continue", "default", "delete", "do",
        "else", "enum", "export", "extends", "false", "finally", "for", "from", "function", "if", "import",
        "in", "instanceof", "interface", "let", "new", "null", "of", "return", "static", "super", "switch",
        "this", "throw", "true", "try", "type", "typeof", "undefined", "var", "void", "while", "yield",
        "readonly", "private", "public", "protected", "implements", "as", "keyof", "string", "number",
        "boolean", "any", "unknown", "never",
    )

    private val SQL_KEYWORDS = setOf(
        "select", "from", "where", "join", "left", "right", "inner", "outer", "on", "group", "by", "order",
        "having", "limit", "offset", "insert", "into", "values", "update", "set", "delete", "create", "table",
        "index", "primary", "key", "foreign", "references", "and", "or", "not", "null", "is", "in", "as",
        "distinct", "count", "begin", "commit", "rollback", "for", "union", "all", "exists", "between", "like",
        "desc", "asc", "unique", "alter", "add", "drop", "with", "case", "when", "then", "else", "end",
    )

    private val SHELL_KEYWORDS = setOf("if", "then", "else", "fi", "for", "do", "done", "echo", "export", "run", "from", "copy", "cmd")

    fun tokenize(code: String, lang: String): List<Token> {
        val language = lang.lowercase()
        val keywords = when (language) {
            "php" -> PHP_KEYWORDS
            "ts", "tsx", "js", "jsx", "javascript", "typescript" -> TS_KEYWORDS
            "sql" -> SQL_KEYWORDS
            "bash", "sh", "dockerfile", "yaml", "yml" -> SHELL_KEYWORDS
            else -> emptySet()
        }
        val caseInsensitive = language == "sql" || language == "dockerfile"
        val hashComments = language in setOf("php", "bash", "sh", "yaml", "yml", "dockerfile")
        val dashComments = language == "sql"

        val tokens = ArrayList<Token>()
        var i = 0
        val n = code.length
        while (i < n) {
            val c = code[i]
            val next = if (i + 1 < n) code[i + 1] else '\u0000'
            when {
                c == '/' && next == '/' || (hashComments && c == '#' && next != '[') || (dashComments && c == '-' && next == '-') -> {
                    val end = code.indexOf('\n', i).let { if (it == -1) n else it }
                    tokens += Token(i, end, TokenKind.COMMENT); i = end
                }
                c == '/' && next == '*' -> {
                    val end = code.indexOf("*/", i + 2).let { if (it == -1) n else it + 2 }
                    tokens += Token(i, end, TokenKind.COMMENT); i = end
                }
                c == '"' || c == '\'' || c == '`' -> {
                    var j = i + 1
                    while (j < n && code[j] != c) {
                        if (code[j] == '\\') j++
                        j++
                    }
                    val end = minOf(j + 1, n)
                    tokens += Token(i, end, TokenKind.STRING); i = end
                }
                c == '$' && language == "php" && next.isJavaIdentifierStart() -> {
                    var j = i + 1
                    while (j < n && code[j].isJavaIdentifierPart()) j++
                    tokens += Token(i, j, TokenKind.VARIABLE); i = j
                }
                c.isDigit() -> {
                    var j = i
                    while (j < n && (code[j].isLetterOrDigit() || code[j] == '.' || code[j] == '_')) j++
                    tokens += Token(i, j, TokenKind.NUMBER); i = j
                }
                c.isJavaIdentifierStart() -> {
                    var j = i
                    while (j < n && code[j].isJavaIdentifierPart()) j++
                    val word = code.substring(i, j)
                    val kind = when {
                        (if (caseInsensitive) word.lowercase() else word) in keywords -> TokenKind.KEYWORD
                        word.first().isUpperCase() -> TokenKind.TYPE
                        else -> TokenKind.PLAIN
                    }
                    if (kind != TokenKind.PLAIN) tokens += Token(i, j, kind)
                    i = j
                }
                else -> i++
            }
        }
        return tokens
    }
}
