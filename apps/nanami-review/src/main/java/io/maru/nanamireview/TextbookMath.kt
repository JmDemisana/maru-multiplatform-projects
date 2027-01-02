package io.maru.nanamireview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Pure Kotlin + Compose Multiplatform Textbook Display Math Engine.
 * Works 1:1 on Android and Windows Desktop with real stacked fractions, stretched square-root
 * radicals, raised superscripts, lowered subscripts, Greek letters, and serif typography.
 */
sealed class MathNode {
    data class RowNode(val items: List<MathNode>) : MathNode()
    data class FractionNode(val numerator: MathNode, val denominator: MathNode) : MathNode()
    data class SqrtNode(val radicand: MathNode, val index: MathNode? = null) : MathNode()
    data class ScriptNode(val base: MathNode, val sup: MathNode? = null, val sub: MathNode? = null) : MathNode()
    data class DelimNode(val open: String, val close: String, val inner: MathNode) : MathNode()
    data class BigOpNode(val symbol: String, val lower: MathNode? = null, val upper: MathNode? = null) : MathNode()
    data class TokenNode(
        val text: String,
        val italic: Boolean = false,
        val bold: Boolean = false,
        val spaced: Boolean = false
    ) : MathNode()
}

object TextbookMathParser {
    private val greekAndSymbols: Map<String, String> = mapOf(
        "alpha" to "\u03B1",
        "beta" to "\u03B2",
        "gamma" to "\u03B3",
        "delta" to "\u03B4",
        "Delta" to "\u0394",
        "epsilon" to "\u03B5",
        "varepsilon" to "\u03B5",
        "zeta" to "\u03B6",
        "eta" to "\u03B7",
        "theta" to "\u03B8",
        "Theta" to "\u0398",
        "lambda" to "\u03BB",
        "mu" to "\u03BC",
        "pi" to "\u03C0",
        "rho" to "\u03C1",
        "sigma" to "\u03C3",
        "Sigma" to "\u03A3",
        "tau" to "\u03C4",
        "phi" to "\u03C6",
        "varphi" to "\u03C6",
        "Phi" to "\u03A6",
        "omega" to "\u03C9",
        "Omega" to "\u03A9",
        "infty" to "\u221E",
        "inf" to "\u221E",
        "pm" to "\u00B1",
        "mp" to "\u2213",
        "times" to "\u00D7",
        "cdot" to "\u00B7",
        "div" to "\u00F7",
        "approx" to "\u2248",
        "neq" to "\u2260",
        "ne" to "\u2260",
        "le" to "\u2264",
        "leq" to "\u2264",
        "ge" to "\u2265",
        "geq" to "\u2265",
        "propto" to "\u221D",
        "implies" to "\u21D2",
        "Rightarrow" to "\u21D2",
        "to" to "\u2192",
        "rightarrow" to "\u2192",
        "leftrightarrow" to "\u2194",
        "iff" to "\u21D4",
        "angle" to "\u2220",
        "parallel" to "\u2225",
        "circ" to "\u00B0",
        "deg" to "\u00B0",
        "nabla" to "\u2207",
        "partial" to "\u2202",
        "ll" to "\u226A",
        "gg" to "\u226B",
        "sum" to "\u2211",
        "int" to "\u222B",
        "oint" to "\u222E"
    )

    private val uprightFunctions = setOf(
        "sin", "cos", "tan", "cot", "sec", "csc",
        "arcsin", "arccos", "arctan", "ln", "log", "exp", "max", "min", "lim", "Re", "Im"
    )

    private val spacedBinaryOps = setOf(
        "=", "+", "\u2212", "\u00B1", "\u2213", "\u00D7", "\u00B7", "\u00F7",
        "\u2248", "\u2260", "\u2264", "\u2265", "<", ">", "\u221D",
        "\u21D2", "\u2192", "\u2194", "\u21D4", "\u2225", "\u226A", "\u226B", ":"
    )

    /**
     * Splits a multi-equation string (separated by newlines, `\\`, or ` | `) into individual
     * display equations so each equation gets its own centered textbook display row.
     */
    fun splitDisplayEquations(raw: String): List<String> {
        val cleaned = raw
            .replace("$$", "")
            .replace("\\\\", "\n")
            .replace("\\quad", "   ")
            .replace("\\qquad", "\n")
        return cleaned
            .split("\n")
            .flatMap { line ->
                // Split explicit "  |  " equation separators without breaking absolute value |x|
                line.split(Regex("\\s{2,}\\|\\s{2,}|\\s+\\|\\s+"))
            }
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }

    /**
     * Parses a LaTeX or lightly ASCII-formatted mathematical expression into a MathNode AST.
     */
    fun parse(rawInput: String): MathNode {
        val normalized = normalizeAsciiToLatex(rawInput.trim())
        val parser = RecursiveLatexParser(normalized)
        val parsed = parser.parseExpression(stopChar = null)
        return flatten(parsed)
    }

    /**
     * Gently upgrades common ASCII math notations (e.g. `sqrt(LC)`, `+/-`, `>=`, `ohm`, `e^(-t/tau)`)
     * into LaTeX so even imported legacy text/CSV decks render as textbook math.
     */
    internal fun normalizeAsciiToLatex(input: String): String {
        var s = input
            .replace("$$", "")
            .replace("$", "")
            .replace("\\,", " ")
            .replace("\\;", " ")
            .replace("\\:", " ")
            .replace("\\!", "")
            .replace("\\ ", " ")
            .trim()

        // Convert plain `sqrt(...)` into `\sqrt{...}`
        s = replaceFuncParensWithBraces(s, "sqrt", "\\sqrt")
        // Convert plain `+/-`, `=>`, `->`, `>=`, `<=`, `!=`, `||`
        s = s
            .replace("+/-", "\\pm ")
            .replace("<=>", "\\iff ")
            .replace("<->", "\\leftrightarrow ")
            .replace("=>", "\\implies ")
            .replace("->", "\\to ")
            .replace(">=", "\\ge ")
            .replace("<=", "\\le ")
            .replace("!=", "\\neq ")
            .replace("<<", "\\ll ")
            .replace(">>", "\\gg ")
            .replace(" || ", " \\parallel ")

        // Convert common ASCII Greek / unit words when standalone (not already backslash-escaped)
        val wordMap = listOf(
            "\\bohm\\b" to "\\Omega",
            "\\bohms\\b" to "\\Omega",
            "\\bdeg\\b" to "^\\circ",
            "\\bpi\\b" to "\\pi",
            "\\btheta\\b" to "\\theta",
            "\\bomega\\b" to "\\omega",
            "\\balpha\\b" to "\\alpha",
            "\\bbeta\\b" to "\\beta",
            "\\bgamma\\b" to "\\gamma",
            "\\bdelta\\b" to "\\delta",
            "\\btau\\b" to "\\tau",
            "\\bPhi\\b" to "\\Phi",
            "\\bphi\\b" to "\\phi",
            "\\brho\\b" to "\\rho",
            "\\binf\\b" to "\\infty"
        )
        wordMap.forEach { (pattern, replacement) ->
            s = Regex("(?<!\\\\)$pattern").replace(s, Regex.escapeReplacement(replacement))
        }
        // Convert `e^(...)` into `e^{...}`
        s = replaceExponentParensWithBraces(s)
        return s
    }

    private fun replaceFuncParensWithBraces(input: String, fnName: String, latexCmd: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            val match = input.startsWith("$fnName(", i) &&
                (i == 0 || (!input[i - 1].isLetter() && input[i - 1] != '\\'))
            if (match) {
                val start = i + fnName.length + 1
                var depth = 1
                var j = start
                while (j < input.length && depth > 0) {
                    if (input[j] == '(') depth++
                    else if (input[j] == ')') depth--
                    j++
                }
                if (depth == 0) {
                    val inner = replaceFuncParensWithBraces(input.substring(start, j - 1), fnName, latexCmd)
                    sb.append(latexCmd).append('{').append(inner).append('}')
                    i = j
                    continue
                }
            }
            sb.append(input[i])
            i++
        }
        return sb.toString()
    }

    private fun replaceExponentParensWithBraces(input: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < input.length) {
            if (input.startsWith("^(", i)) {
                val start = i + 2
                var depth = 1
                var j = start
                while (j < input.length && depth > 0) {
                    if (input[j] == '(') depth++
                    else if (input[j] == ')') depth--
                    j++
                }
                if (depth == 0) {
                    sb.append("^{").append(input.substring(start, j - 1)).append('}')
                    i = j
                    continue
                }
            }
            sb.append(input[i])
            i++
        }
        return sb.toString()
    }

    private fun flatten(node: MathNode): MathNode = when (node) {
        is MathNode.RowNode -> {
            val flat = mutableListOf<MathNode>()
            node.items.forEach { child ->
                val f = flatten(child)
                if (f is MathNode.RowNode) flat.addAll(f.items) else flat.add(f)
            }
            when (flat.size) {
                0 -> MathNode.TokenNode("")
                1 -> flat.first()
                else -> MathNode.RowNode(flat)
            }
        }
        is MathNode.FractionNode -> MathNode.FractionNode(flatten(node.numerator), flatten(node.denominator))
        is MathNode.SqrtNode -> MathNode.SqrtNode(flatten(node.radicand), node.index?.let { flatten(it) })
        is MathNode.ScriptNode -> MathNode.ScriptNode(flatten(node.base), node.sup?.let { flatten(it) }, node.sub?.let { flatten(it) })
        is MathNode.DelimNode -> MathNode.DelimNode(node.open, node.close, flatten(node.inner))
        is MathNode.BigOpNode -> MathNode.BigOpNode(node.symbol, node.lower?.let { flatten(it) }, node.upper?.let { flatten(it) })
        is MathNode.TokenNode -> node
    }

    private class RecursiveLatexParser(private val s: String) {
        private var pos = 0

        fun parseExpression(stopChar: Char?): MathNode {
            val items = mutableListOf<MathNode>()
            while (pos < s.length) {
                skipSpaces()
                if (pos >= s.length) break
                val ch = s[pos]
                if (stopChar != null && ch == stopChar) {
                    pos++
                    break
                }
                if (ch == '}') {
                    // Stray closing brace safety
                    pos++
                    break
                }
                // Check for `\right` terminating a `\left` delimiter
                if (stopChar == '\u0001' && s.startsWith("\\right", pos)) {
                    break
                }

                val atom = parsePrimaryWithScripts()
                if (atom != null) {
                    items.add(atom)
                }
            }
            return MathNode.RowNode(items)
        }

        private fun parsePrimaryWithScripts(): MathNode? {
            var base = parseAtom() ?: return null
            var sup: MathNode? = null
            var sub: MathNode? = null

            while (true) {
                skipSpaces()
                if (pos >= s.length) break
                when (s[pos]) {
                    '^' -> {
                        pos++
                        sup = parseScriptArg()
                    }
                    '_' -> {
                        pos++
                        sub = parseScriptArg()
                    }
                    else -> break
                }
            }

            if (sup != null || sub != null) {
                if (base is MathNode.BigOpNode) {
                    return base.copy(lower = sub ?: base.lower, upper = sup ?: base.upper)
                }
                base = MathNode.ScriptNode(base, sup, sub)
            }
            return base
        }

        private fun parseScriptArg(): MathNode {
            skipSpaces()
            if (pos >= s.length) return MathNode.TokenNode("")
            return when (s[pos]) {
                '{' -> {
                    pos++
                    parseExpression('}')
                }
                '\\' -> parseCommand()
                else -> {
                    // Consume signed number or single char (e.g. `^-1` or `^2` or `_0`)
                    val start = pos
                    if (s[pos] == '-' || s[pos] == '+') {
                        pos++
                        while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                        MathNode.TokenNode(s.substring(start, pos).replace("-", "\u2212"))
                    } else if (s[pos].isDigit()) {
                        while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                        MathNode.TokenNode(s.substring(start, pos))
                    } else {
                        val c = s[pos++]
                        MathNode.TokenNode(c.toString(), italic = c.isLetter())
                    }
                }
            }
        }

        private fun parseAtom(): MathNode? {
            skipSpaces()
            if (pos >= s.length) return null
            val ch = s[pos]
            return when {
                ch == '\\' -> parseCommand()
                ch == '{' -> {
                    pos++
                    parseExpression('}')
                }
                ch == '(' -> {
                    pos++
                    val inner = parseExpression(')')
                    MathNode.DelimNode("(", ")", inner)
                }
                ch == '[' -> {
                    pos++
                    val inner = parseExpression(']')
                    MathNode.DelimNode("[", "]", inner)
                }
                ch.isDigit() -> {
                    val start = pos
                    while (pos < s.length && (s[pos].isDigit() || s[pos] == '.' || (s[pos] == ',' && pos + 1 < s.length && s[pos + 1].isDigit()))) {
                        pos++
                    }
                    MathNode.TokenNode(s.substring(start, pos), italic = false)
                }
                ch.isLetter() -> {
                    val start = pos
                    while (pos < s.length && s[pos].isLetter()) pos++
                    val word = s.substring(start, pos)
                    when {
                        word in uprightFunctions -> MathNode.TokenNode(word, italic = false)
                        word.length == 1 -> MathNode.TokenNode(word, italic = true)
                        // Common 2-3 char uppercase/unit tokens stay upright
                        word in setOf("kW", "kVA", "kVAR", "VAR", "VA", "Hz", "kHz", "MHz", "GHz", "mA", "uA", "mV", "kV", "mW", "mH", "uF", "nF", "pF", "mS", "mWb", "Wb", "At", "PF", "PIV", "VR", "BW", "DC", "AC", "RMS", "rms", "rpm", "cm", "mm", "dB", "Si", "Ge", "GaAs", "eV", "HWR", "FWR", "FWB", "BJT", "JFET", "MOSFET") ->
                            MathNode.TokenNode(word, italic = false)
                        // e.g. `Vth` or `Rth` -> split first letter italic + rest subscript if classic ECE variable!
                        word.length in 2..4 && word[0].isUpperCase() && word.drop(1).all { it.isLowerCase() } ->
                            MathNode.ScriptNode(
                                base = MathNode.TokenNode(word[0].toString(), italic = true),
                                sub = MathNode.TokenNode(word.drop(1), italic = false)
                            )
                        else -> MathNode.TokenNode(word, italic = word.length <= 2)
                    }
                }
                ch == '-' -> {
                    pos++
                    MathNode.TokenNode("\u2212", spaced = true)
                }
                ch == '*' -> {
                    pos++
                    MathNode.TokenNode("\u00B7", spaced = true)
                }
                ch == ',' -> {
                    pos++
                    MathNode.TokenNode(", ", italic = false)
                }
                else -> {
                    pos++
                    val str = ch.toString()
                    MathNode.TokenNode(str, spaced = str in spacedBinaryOps)
                }
            }
        }

        private fun parseCommand(): MathNode {
            pos++ // skip '\'
            if (pos >= s.length) return MathNode.TokenNode("")
            if (!s[pos].isLetter()) {
                val sym = s[pos++]
                return when (sym) {
                    '%', '&', '_', '#', '{', '}' -> MathNode.TokenNode(sym.toString())
                    else -> MathNode.TokenNode(" ")
                }
            }
            val start = pos
            while (pos < s.length && s[pos].isLetter()) pos++
            val cmd = s.substring(start, pos)

            return when (cmd) {
                "frac", "dfrac", "tfrac" -> {
                    val num = parseBraceGroup()
                    val den = parseBraceGroup()
                    MathNode.FractionNode(num, den)
                }
                "sqrt" -> {
                    skipSpaces()
                    val idx = if (pos < s.length && s[pos] == '[') {
                        pos++
                        parseExpression(']')
                    } else null
                    val rad = parseBraceGroup()
                    MathNode.SqrtNode(rad, idx)
                }
                "text", "mathrm", "textrm", "operatorname", "mathbf", "bf" -> {
                    val rawTxt = parseRawBraceText()
                    MathNode.TokenNode(
                        text = rawTxt,
                        italic = false,
                        bold = (cmd == "mathbf" || cmd == "bf")
                    )
                }
                "mathcal" -> {
                    val rawTxt = parseRawBraceText()
                    MathNode.TokenNode(rawTxt, italic = true, bold = true)
                }
                "left" -> {
                    skipSpaces()
                    val openDelim = parseDelimiterToken()
                    val inner = parseExpression('\u0001')
                    var closeDelim = ""
                    if (s.startsWith("\\right", pos)) {
                        pos += 6
                        skipSpaces()
                        closeDelim = parseDelimiterToken()
                    }
                    MathNode.DelimNode(openDelim, closeDelim, inner)
                }
                "right" -> {
                    skipSpaces()
                    val d = parseDelimiterToken()
                    MathNode.TokenNode(d)
                }
                "sum", "int", "oint" -> {
                    MathNode.BigOpNode(greekAndSymbols[cmd] ?: cmd)
                }
                in uprightFunctions -> MathNode.TokenNode(cmd, italic = false)
                in greekAndSymbols -> {
                    val mapped = greekAndSymbols[cmd]!!
                    MathNode.TokenNode(
                        text = mapped,
                        italic = false,
                        spaced = mapped in spacedBinaryOps
                    )
                }
                else -> MathNode.TokenNode(cmd, italic = false)
            }
        }

        private fun parseDelimiterToken(): String {
            if (pos >= s.length) return ""
            return when {
                s[pos] == '.' -> { pos++; "" }
                s.startsWith("\\{", pos) -> { pos += 2; "{" }
                s.startsWith("\\}", pos) -> { pos += 2; "}" }
                s.startsWith("\\|", pos) -> { pos += 2; "\u2225" }
                else -> s[pos++].toString()
            }
        }

        private fun parseBraceGroup(): MathNode {
            skipSpaces()
            if (pos >= s.length) return MathNode.TokenNode("")
            return if (s[pos] == '{') {
                pos++
                parseExpression('}')
            } else {
                parseAtom() ?: MathNode.TokenNode("")
            }
        }

        private fun parseRawBraceText(): String {
            skipSpaces()
            if (pos >= s.length) return ""
            if (s[pos] != '{') return s[pos++].toString()
            pos++
            val sb = StringBuilder()
            var depth = 1
            while (pos < s.length && depth > 0) {
                val c = s[pos++]
                when (c) {
                    '{' -> { depth++; sb.append(c) }
                    '}' -> { depth--; if (depth > 0) sb.append(c) }
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun skipSpaces() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }
    }

    fun isTallNode(node: MathNode): Boolean = when (node) {
        is MathNode.FractionNode -> true
        is MathNode.BigOpNode -> true
        is MathNode.SqrtNode -> isTallNode(node.radicand)
        is MathNode.DelimNode -> isTallNode(node.inner)
        is MathNode.RowNode -> node.items.any { isTallNode(it) }
        is MathNode.ScriptNode -> isTallNode(node.base)
        is MathNode.TokenNode -> false
    }

    /**
     * Converts inline math ($...$) inside prose into clean formatted AnnotatedString
     * with real Greek characters, serif italic variables, and true superscripts/subscripts.
     */
    fun formatInlineProse(text: String, baseColor: Color): AnnotatedString {
        return buildAnnotatedString {
            val regex = Regex("""(?<!\$)\$(?!\$)(.+?)(?<!\$)\$(?!\$)""")
            var lastEnd = 0
            regex.findAll(text).forEach { m ->
                if (m.range.first > lastEnd) {
                    append(prettyProseSymbols(text.substring(lastEnd, m.range.first)))
                }
                val ast = parse(m.groupValues[1])
                appendAstToAnnotated(ast, this, baseColor)
                lastEnd = m.range.last + 1
            }
            if (lastEnd < text.length) {
                append(prettyProseSymbols(text.substring(lastEnd)))
            }
        }
    }

    private fun prettyProseSymbols(raw: String): String = raw
        .replace("+/-", "\u00B1")
        .replace(">=", "\u2265")
        .replace("<=", "\u2264")
        .replace("!=", "\u2260")
        .replace("=>", "\u21D2")
        .replace("->", "\u2192")
        .replace("||", "\u2225")

    private fun appendAstToAnnotated(node: MathNode, builder: AnnotatedString.Builder, color: Color) {
        when (node) {
            is MathNode.RowNode -> node.items.forEach { appendAstToAnnotated(it, builder, color) }
            is MathNode.TokenNode -> {
                if (node.spaced) builder.append(" ")
                val start = builder.length
                builder.append(node.text)
                builder.addStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Serif,
                        fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                        fontWeight = if (node.bold) FontWeight.Bold else FontWeight.Normal,
                        color = color
                    ),
                    start,
                    builder.length
                )
                if (node.spaced) builder.append(" ")
            }
            is MathNode.ScriptNode -> {
                appendAstToAnnotated(node.base, builder, color)
                if (node.sub != null) {
                    val s = builder.length
                    appendAstToAnnotated(node.sub, builder, color)
                    builder.addStyle(SpanStyle(fontSize = 11.sp, baselineShift = BaselineShift.Subscript), s, builder.length)
                }
                if (node.sup != null) {
                    val s = builder.length
                    appendAstToAnnotated(node.sup, builder, color)
                    builder.addStyle(SpanStyle(fontSize = 11.sp, baselineShift = BaselineShift.Superscript), s, builder.length)
                }
            }
            is MathNode.FractionNode -> {
                builder.append("(")
                appendAstToAnnotated(node.numerator, builder, color)
                builder.append(" / ")
                appendAstToAnnotated(node.denominator, builder, color)
                builder.append(")")
            }
            is MathNode.SqrtNode -> {
                builder.append("\u221A(")
                appendAstToAnnotated(node.radicand, builder, color)
                builder.append(")")
            }
            is MathNode.DelimNode -> {
                builder.append(node.open)
                appendAstToAnnotated(node.inner, builder, color)
                builder.append(node.close)
            }
            is MathNode.BigOpNode -> {
                builder.append(node.symbol)
            }
        }
    }
}

/**
 * Full centered Textbook Display Math block (with horizontal scroll fallback for extra-wide equations).
 * Multiple lines or `|`-separated formulas render as stacked centered textbook display rows.
 */
@Composable
fun TextbookEquationCard(
    equation: String,
    accent: Color = ReviewAccent,
    textColor: Color = Color(0xFFEAF2FF),
    fontSize: TextUnit = 16.sp,
    modifier: Modifier = Modifier
) {
    val lines = remember(equation) { TextbookMathParser.splitDisplayEquations(equation) }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = ReviewShape,
        color = ReviewPanelDeep,
        border = BorderStroke(1.dp, ReviewBorder)
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(accent))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                lines.forEach { eqLine ->
                    val ast = remember(eqLine) { TextbookMathParser.parse(eqLine) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        RenderMathNode(node = ast, fontSize = fontSize, color = textColor)
                    }
                }
            }
        }
    }
}

/**
 * Renders prose + `$$...$$` display math blocks as true centered textbook equations!
 * Also promotes any single `$...$` containing a fraction or radical into a clean display block
 * so textbook math is NEVER cramped inline.
 */
@Composable
fun TextbookRichText(
    text: String,
    color: Color = ReviewTextStrong,
    fontSize: TextUnit = 14.sp,
    mathFontSize: TextUnit = 16.sp,
    accent: Color = ReviewAccent,
    modifier: Modifier = Modifier
) {
    val segments = remember(text) { splitProseAndDisplayMath(text) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        segments.forEach { seg ->
            if (seg.isDisplayMath) {
                TextbookEquationCard(
                    equation = seg.content,
                    accent = accent,
                    fontSize = mathFontSize
                )
            } else {
                val styled = remember(seg.content, color) {
                    TextbookMathParser.formatInlineProse(seg.content, color)
                }
                Text(
                    text = styled,
                    color = color,
                    fontSize = fontSize,
                    lineHeight = (fontSize.value * 1.48f).sp
                )
            }
        }
    }
}

private data class RichSegment(val content: String, val isDisplayMath: Boolean)

private fun splitProseAndDisplayMath(raw: String): List<RichSegment> {
    val out = mutableListOf<RichSegment>()
    // Match $$...$$ OR standalone $...$ containing \frac or \sqrt (promote to textbook display block!)
    val displayRegex = Regex("""\$\$(.+?)\$\$|\$([^$]*\\(?:frac|sqrt|sum|int|oint)[^$]*)\$""", RegexOption.DOT_MATCHES_ALL)
    var last = 0
    displayRegex.findAll(raw).forEach { m ->
        val before = raw.substring(last, m.range.first).trim()
        if (before.isNotEmpty()) out += RichSegment(before, isDisplayMath = false)
        val mathBody = (m.groupValues[1].ifBlank { m.groupValues[2] }).trim()
        if (mathBody.isNotEmpty()) out += RichSegment(mathBody, isDisplayMath = true)
        last = m.range.last + 1
    }
    val tail = raw.substring(last).trim()
    if (tail.isNotEmpty()) out += RichSegment(tail, isDisplayMath = false)
    return if (out.isEmpty() && raw.isNotBlank()) listOf(RichSegment(raw, false)) else out
}

@Composable
private fun RenderMathNode(
    node: MathNode,
    fontSize: TextUnit,
    color: Color
) {
    when (node) {
        is MathNode.RowNode -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                node.items.forEach { child ->
                    RenderMathNode(child, fontSize, color)
                }
            }
        }

        is MathNode.TokenNode -> {
            if (node.text.isNotEmpty()) {
                val pad = if (node.spaced) 4.dp else 0.dp
                Text(
                    text = node.text,
                    color = color,
                    fontSize = fontSize,
                    fontFamily = FontFamily.Serif,
                    fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (node.bold) FontWeight.Bold else FontWeight.Normal,
                    modifier = if (node.spaced) Modifier.padding(horizontal = pad) else Modifier
                )
            }
        }

        is MathNode.FractionNode -> {
            val childSize = (fontSize.value * 0.84f).coerceAtLeast(11f).sp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .padding(horizontal = 4.dp)
            ) {
                Box(
                    Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RenderMathNode(node.numerator, childSize, color)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.4.dp)
                        .background(color.copy(alpha = 0.9f))
                )
                Box(
                    Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RenderMathNode(node.denominator, childSize, color)
                }
            }
        }

        is MathNode.SqrtNode -> {
            val radSize = (fontSize.value * 0.94f).coerceAtLeast(12f).sp
            Row(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (node.index != null) {
                    Box(Modifier.padding(bottom = (fontSize.value * 0.55f).dp)) {
                        RenderMathNode(node.index, (fontSize.value * 0.62f).coerceAtLeast(9.5f).sp, color)
                    }
                }
                Canvas(
                    modifier = Modifier
                        .width(13.dp)
                        .fillMaxHeight()
                ) {
                    val w = size.width
                    val h = size.height
                    val path = Path().apply {
                        moveTo(0f, h * 0.58f)
                        lineTo(w * 0.28f, h * 0.50f)
                        lineTo(w * 0.56f, h * 0.94f)
                        lineTo(w, h * 0.05f)
                    }
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.4.dp)
                            .background(color)
                    )
                    Box(Modifier.padding(top = 3.dp, start = 2.dp, end = 4.dp, bottom = 1.dp)) {
                        RenderMathNode(node.radicand, radSize, color)
                    }
                }
            }
        }

        is MathNode.ScriptNode -> {
            val scriptSize = (fontSize.value * 0.68f).coerceAtLeast(10f).sp
            Row(verticalAlignment = Alignment.CenterVertically) {
                RenderMathNode(node.base, fontSize, color)
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier.padding(start = 1.dp)
                ) {
                    if (node.sup != null && node.sub != null) {
                        RenderMathNode(node.sup, scriptSize, color)
                        Spacer(Modifier.height(1.dp))
                        RenderMathNode(node.sub, scriptSize, color)
                    } else if (node.sup != null) {
                        Box(Modifier.padding(bottom = (fontSize.value * 0.44f).dp)) {
                            RenderMathNode(node.sup, scriptSize, color)
                        }
                    } else if (node.sub != null) {
                        Box(Modifier.padding(top = (fontSize.value * 0.40f).dp)) {
                            RenderMathNode(node.sub, scriptSize, color)
                        }
                    }
                }
            }
        }

        is MathNode.DelimNode -> {
            val tall = TextbookMathParser.isTallNode(node.inner)
            if (tall && (node.open == "(" || node.open == "[")) {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min).padding(horizontal = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StretchyDelimiter(symbol = node.open, color = color)
                    Box(Modifier.padding(horizontal = 2.dp)) {
                        RenderMathNode(node.inner, fontSize, color)
                    }
                    if (node.close.isNotEmpty()) {
                        StretchyDelimiter(symbol = node.close, color = color)
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (node.open.isNotEmpty()) {
                        Text(node.open, color = color, fontSize = fontSize, fontFamily = FontFamily.Serif)
                    }
                    RenderMathNode(node.inner, fontSize, color)
                    if (node.close.isNotEmpty()) {
                        Text(node.close, color = color, fontSize = fontSize, fontFamily = FontFamily.Serif)
                    }
                }
            }
        }

        is MathNode.BigOpNode -> {
            val limSize = (fontSize.value * 0.65f).coerceAtLeast(10f).sp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 3.dp)
            ) {
                if (node.upper != null) RenderMathNode(node.upper, limSize, color)
                Text(
                    text = node.symbol,
                    color = color,
                    fontSize = (fontSize.value * 1.35f).sp,
                    fontFamily = FontFamily.Serif
                )
                if (node.lower != null) RenderMathNode(node.lower, limSize, color)
            }
        }
    }
}

@Composable
private fun StretchyDelimiter(symbol: String, color: Color) {
    Canvas(modifier = Modifier.width(8.dp).fillMaxHeight()) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
        when (symbol) {
            "(" -> {
                val p = Path().apply {
                    moveTo(w * 0.85f, h * 0.04f)
                    cubicTo(w * 0.15f, h * 0.30f, w * 0.15f, h * 0.70f, w * 0.85f, h * 0.96f)
                }
                drawPath(p, color = color, style = stroke)
            }
            ")" -> {
                val p = Path().apply {
                    moveTo(w * 0.15f, h * 0.04f)
                    cubicTo(w * 0.85f, h * 0.30f, w * 0.85f, h * 0.70f, w * 0.15f, h * 0.96f)
                }
                drawPath(p, color = color, style = stroke)
            }
            "[" -> {
                drawLine(color, Offset(w * 0.85f, h * 0.04f), Offset(w * 0.25f, h * 0.04f), 1.4.dp.toPx())
                drawLine(color, Offset(w * 0.25f, h * 0.04f), Offset(w * 0.25f, h * 0.96f), 1.4.dp.toPx())
                drawLine(color, Offset(w * 0.25f, h * 0.96f), Offset(w * 0.85f, h * 0.96f), 1.4.dp.toPx())
            }
            "]" -> {
                drawLine(color, Offset(w * 0.15f, h * 0.04f), Offset(w * 0.75f, h * 0.04f), 1.4.dp.toPx())
                drawLine(color, Offset(w * 0.75f, h * 0.04f), Offset(w * 0.75f, h * 0.96f), 1.4.dp.toPx())
                drawLine(color, Offset(w * 0.75f, h * 0.96f), Offset(w * 0.15f, h * 0.96f), 1.4.dp.toPx())
            }
        }
    }
}
