package so.mindful.notes.doc

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/** How Math Results answers a line ending in "=": not at all, offered (Enter keeps it), or written in. */
enum class MathMode { OFF, SUGGEST, INSERT }

/**
 * Math Results, like the reference app's beta feature but without units, money rates or dates: arithmetic
 * (`+ - × ÷ ^`, brackets), percentages (`20% of 50`, `80 + 10%`), functions (sqrt, round, sin° …), constants,
 * variables (`rent = 400`) and list totals (`total =` adds up the numbers on the lines above, back to an empty line;
 * a second total includes the first). Results written by the note carry a [SpanKind.MATH] span and follow changes.
 */
object NoteMath {
    private val totalWords = setOf("total", "sum", "jami", "итого", "всего")
    private val defineRe = Regex("""^\s*([\p{L}_][\p{L}\p{N}_]*)\s*=\s*(.*?)\s*$""")
    private val currencies = "$€£¥₽₸₩₺₹"

    /** What one text line means for the lines after it. */
    private data class LineEval(val answer: String?, val value: Double?)

    /** Answers for every block whose text (before any result) ends with "=". */
    fun answers(doc: NoteDoc): Map<Long, String> {
        val out = HashMap<Long, String>()
        walk(doc) { block, eval -> eval.answer?.let { out[block.id] = it } }
        return out
    }

    /** The answer to offer at the end of [blockId], when the line ends in "=" and has no result yet. */
    fun suggestion(doc: NoteDoc, blockId: Long): String? {
        val b = doc.block(blockId) ?: return null
        if (b.spans.any { it.kind == SpanKind.MATH } || !b.text.trimEnd().endsWith("=")) return null
        return answers(doc)[blockId]
    }

    /** The block with [answer] written after its "=" and marked as a result. */
    fun withAnswer(block: Block, answer: String): Block {
        val base = block.text.trimEnd()
        val text = "$base$answer"
        return block.copy(text = text, spans = Spans.normalize(block.spans + Span(base.length, text.length, SpanKind.MATH), text.length))
    }

    /**
     * Brings every written result up to date. In [MathMode.INSERT], also answers [justTyped] when its line now ends
     * in "=". Returns the same instance when nothing changed.
     */
    fun refresh(doc: NoteDoc, mode: MathMode, justTyped: Long? = null): NoteDoc {
        if (mode == MathMode.OFF) return doc
        var changed = false
        val blocks = doc.blocks.toMutableList()
        // Recompute top to bottom, so a changed variable flows into the lines below it.
        for (i in blocks.indices) {
            val b = blocks[i]
            if (!b.type.isText) continue
            val math = b.spans.lastOrNull { it.kind == SpanKind.MATH && it.end == b.text.length }
            val wantsNew = mode == MathMode.INSERT && b.id == justTyped && math == null && b.text.trimEnd().endsWith("=")
            if (math == null && !wantsNew) continue
            val answer = answers(NoteDoc(blocks))[b.id] ?: continue
            if (math != null) {
                if (b.text.substring(math.start, math.end) == answer) continue
                val text = b.text.substring(0, math.start) + answer
                blocks[i] = b.copy(text = text, spans = Spans.normalize(b.spans.filter { it !== math } + Span(math.start, text.length, SpanKind.MATH), text.length))
            } else {
                blocks[i] = withAnswer(b, answer)
            }
            changed = true
        }
        return if (changed) doc.copy(blocks = blocks) else doc
    }

    private fun walk(doc: NoteDoc, onLine: (Block, LineEval) -> Unit) {
        val vars = HashMap<String, Double>()
        var list = ArrayList<Double>()
        for (b in doc.blocks) {
            if (!b.type.isText) continue
            val math = b.spans.lastOrNull { it.kind == SpanKind.MATH && it.end == b.text.length }
            val question = if (math != null) b.text.substring(0, math.start) else b.text
            if (question.isBlank()) { list = ArrayList(); continue }
            val eval = evalLine(question, vars, list)
            if (eval.answer != null && isTotal(question)) list = arrayListOf(eval.value ?: 0.0)
            else eval.value?.let { list += it }
            onLine(b, eval)
        }
    }

    private fun isTotal(question: String) = question.trim().removeSuffix("=").trim().lowercase() in totalWords

    private fun evalLine(question: String, vars: MutableMap<String, Double>, list: List<Double>): LineEval {
        val q = question.trim()
        val asks = q.endsWith("=")
        val body = if (asks) q.dropLast(1).trimEnd() else q
        if (asks && body.lowercase() in totalWords) {
            val sum = list.sum()
            return LineEval(format(sum, null), sum)
        }
        // "name = expression" defines a variable (and is answered too when it ends in "=").
        defineRe.matchEntire(body)?.let { m ->
            val name = m.groupValues[1]
            if (name.lowercase() !in Parser.reserved) {
                val r = Parser(m.groupValues[2], vars).parseAll() ?: return LineEval(null, lastNumber(body))
                vars[name.lowercase()] = r.n
                return LineEval(if (asks) format(r.n, r.currency) else null, r.n)
            }
        }
        if (asks) {
            val r = Parser(body, vars).parseAll() ?: return LineEval(null, null)
            return LineEval(format(r.n, r.currency), r.n)
        }
        return LineEval(null, lastNumber(body))
    }

    private val numberRe = Regex("""-?\d+(?:[.,]\d+)*""")

    /** The last number on a line such as "Milk 1.20", for list totals. */
    private fun lastNumber(line: String): Double? = numberRe.findAll(line).lastOrNull()?.value?.let(::parseNumber)

    /** "1,000" and "1,000.5" use comma thousands; "2,5" is a decimal comma. */
    fun parseNumber(raw: String): Double? {
        val s = raw.trim()
        val thousands = Regex("""-?\d{1,3}(,\d{3})+(\.\d+)?""")
        return when {
            thousands.matches(s) -> s.replace(",", "").toDoubleOrNull()
            s.count { it == ',' } == 1 && '.' !in s -> s.replace(',', '.').toDoubleOrNull()
            else -> s.toDoubleOrNull()
        }
    }

    fun format(n: Double, currency: Char?): String {
        if (n.isNaN() || n.isInfinite()) return "—"
        val rounded = BigDecimal(n).round(MathContext(12)).stripTrailingZeros()
        val plain = if (abs(n) >= 1e15 || (n != 0.0 && abs(n) < 1e-9)) "%.6g".format(java.util.Locale.ROOT, n) else rounded.toPlainString()
        val text = if (plain == "-0") "0" else plain
        return if (currency == null) text else if (text.startsWith("-")) "-$currency${text.drop(1)}" else "$currency$text"
    }

    data class Result(val n: Double, val currency: Char?)

    /** Recursive descent over one expression; null when it isn't a sum. */
    private class Parser(private val src: String, private val vars: Map<String, Double>) {
        private var i = 0
        private val seenCurrency = HashSet<Char>()

        companion object {
            val functions = setOf("sqrt", "round", "floor", "ceil", "abs", "sin", "cos", "tan", "log", "ln")
            val constants = mapOf("pi" to Math.PI, "π" to Math.PI, "e" to Math.E)
            val reserved = functions + constants.keys + setOf("of", "total", "sum")
        }

        private class V(val n: Double, val percent: Boolean = false)

        fun parseAll(): Result? = runCatching {
            if (src.isBlank()) return null
            val v = expr()
            skip()
            if (i != src.length) return null
            val n = if (v.percent) v.n / 100 else v.n
            if (n.isNaN()) return null
            Result(n, seenCurrency.singleOrNull())
        }.getOrNull()

        private fun skip() { while (i < src.length && src[i].isWhitespace()) i++ }
        private fun peek(): Char? { skip(); return src.getOrNull(i) }
        private fun eat(c: Char): Boolean { if (peek() == c) { i++; return true }; return false }

        private fun expr(): V {
            var left = term()
            while (true) {
                val op = peek()
                if (op != '+' && op != '-' && op != '−') return left
                i++
                val right = term()
                val l = value(left)
                left = when {
                    right.percent -> V(if (op == '+') l * (1 + right.n / 100) else l * (1 - right.n / 100))
                    op == '+' -> V(l + right.n)
                    else -> V(l - right.n)
                }
            }
        }

        private fun value(v: V) = if (v.percent) v.n / 100 else v.n

        private fun term(): V {
            var left = power()
            while (true) {
                skip()
                when {
                    peek() == '*' || peek() == '×' || peek() == '·' -> { i++; left = V(value(left) * value(power())) }
                    peek() == '/' || peek() == '÷' -> { i++; left = V(value(left) / value(power())) }
                    left.percent && word() == "of" -> { i += 2; left = V(left.n / 100 * value(power())) }
                    else -> return left
                }
            }
        }

        private fun word(): String {
            skip()
            var j = i
            while (j < src.length && src[j].isLetter()) j++
            return src.substring(i, j).lowercase()
        }

        private fun power(): V {
            val base = unary()
            if (eat('^')) return V(value(base).pow(value(power())))
            return base
        }

        private fun unary(): V {
            if (eat('-') || eat('−')) return V(-value(unary()))
            if (eat('+')) return unary()
            if (eat('√')) return V(sqrt(value(unary())))
            return postfix(primary())
        }

        private fun postfix(v: V): V = if (eat('%')) V(v.n, percent = true) else v

        private fun primary(): V {
            val c = peek() ?: throw IllegalArgumentException()
            if (c in currencies) { i++; seenCurrency += c; return primary() }
            if (c == '(') {
                i++
                val v = expr()
                if (!eat(')')) throw IllegalArgumentException()
                return v
            }
            if (c.isDigit() || c == '.') {
                val start = i
                while (i < src.length && (src[i].isDigit() || ((src[i] == '.' || src[i] == ',') && src.getOrNull(i + 1)?.isDigit() == true))) i++
                val n = parseNumber(src.substring(start, i)) ?: throw IllegalArgumentException()
                if (peek()?.let { it in currencies } == true) { seenCurrency += src[i]; i++ }
                return V(n)
            }
            if (c.isLetter() || c == 'π' || c == '_') {
                val start = i
                while (i < src.length && (src[i].isLetterOrDigit() || src[i] == '_' || src[i] == 'π')) i++
                val name = src.substring(start, i).lowercase()
                if (name in functions) {
                    val arg = value(if (peek() == '(') primary() else unary())
                    return V(apply(name, arg))
                }
                constants[name]?.let { return V(it) }
                vars[name]?.let { return V(it) }
            }
            throw IllegalArgumentException()
        }

        private fun apply(f: String, x: Double): Double = when (f) {
            "sqrt" -> sqrt(x)
            "round" -> Math.round(x).toDouble()
            "floor" -> kotlin.math.floor(x)
            "ceil" -> kotlin.math.ceil(x)
            "abs" -> abs(x)
            // Degrees, as people write them in notes ("sin 30 = 0.5").
            "sin" -> kotlin.math.sin(Math.toRadians(x))
            "cos" -> kotlin.math.cos(Math.toRadians(x))
            "tan" -> kotlin.math.tan(Math.toRadians(x))
            "log" -> log10(x)
            "ln" -> ln(x)
            else -> throw IllegalArgumentException()
        }
    }
}
