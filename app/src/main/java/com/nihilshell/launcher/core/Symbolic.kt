package com.nihilshell.launcher.core

import kotlin.math.E
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

object Symbolic {
    sealed class Node {
        data class Num(val v: Double) : Node()
        data class Const(val name: String, val v: Double) : Node()
        data class Var(val name: String) : Node()
        data class Add(val a: Node, val b: Node) : Node()
        data class Sub(val a: Node, val b: Node) : Node()
        data class Mul(val a: Node, val b: Node) : Node()
        data class Div(val a: Node, val b: Node) : Node()
        data class Pow(val a: Node, val b: Node) : Node()
        data class Neg(val a: Node) : Node()
        data class Fn(val name: String, val a: Node) : Node()
    }

    private val ZERO = Node.Num(0.0)
    private val ONE = Node.Num(1.0)
    private val TWO = Node.Num(2.0)

    private val CONSTANTS = mapOf("pi" to PI, "π" to PI, "e" to E, "tau" to 2 * PI, "τ" to 2 * PI, "phi" to (1 + sqrt(5.0)) / 2, "φ" to (1 + sqrt(5.0)) / 2)

    private val FUNCTIONS: Map<String, (Double) -> Double> = mapOf(
        "sqrt" to ::sqrt, "cbrt" to ::cbrt, "abs" to { x: Double -> abs(x) }, "sign" to { x: Double -> sign(x) },
        "ln" to { x: Double -> ln(x) }, "log" to { x: Double -> log10(x) }, "log10" to { x: Double -> log10(x) },
        "log2" to { x: Double -> log2(x) }, "exp" to { x: Double -> exp(x) },
        "sin" to { x: Double -> sin(x) }, "cos" to { x: Double -> cos(x) }, "tan" to { x: Double -> tan(x) },
        "asin" to { x: Double -> asin(x) }, "acos" to { x: Double -> acos(x) }, "atan" to { x: Double -> atan(x) },
        "sinh" to { x: Double -> sinh(x) }, "cosh" to { x: Double -> cosh(x) }, "tanh" to { x: Double -> tanh(x) },
    )

    class Error(message: String) : Exception(message)

    /** Written right, but not something it can work out for certain: the drawer says Error instead of a number that could be wrong. */
    class Unsure(message: String) : Exception(message)

    fun parse(text: String): Node = TreeParser(normalize(text)).parse()

    private fun normalize(text: String) = text.lowercase()
        .replace('×', '*').replace('÷', '/').replace('−', '-')
        .let(Calculator::commas)
        .replace("∞", "inf")

    private class TreeParser(private val s: String) {
        private var i = 0
        private var depth = 0

        fun parse(): Node {
            val n = expression()
            skip()
            if (i < s.length) throw Error("unexpected '${s[i]}'")
            return n
        }

        private fun skip() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        private fun eat(c: Char): Boolean {
            skip()
            if (i < s.length && s[i] == c) {
                i++
                return true
            }
            return false
        }

        private fun expression(): Node {
            var n = term()
            while (true) {
                n = when {
                    eat('+') -> Node.Add(n, term())
                    eat('-') -> Node.Sub(n, term())
                    else -> return n
                }
            }
        }

        private fun term(): Node {
            var n = factor()
            while (true) {
                skip()
                n = when {
                    eat('*') -> Node.Mul(n, factor())
                    eat('/') -> Node.Div(n, factor())
                    i < s.length && (s[i] == '(' || s[i].isLetter()) -> Node.Mul(n, factor())
                    else -> return n
                }
            }
        }

        private fun factor(): Node {
            if (++depth > 200) throw Error("too deep")
            try {
                if (eat('-')) return Node.Neg(factor())
                if (eat('+')) return factor()
                val base = primary()
                return if (eat('^')) Node.Pow(base, factor()) else base
            } finally {
                depth--
            }
        }

        private fun primary(): Node {
            skip()
            if (eat('(')) {
                val n = expression()
                if (!eat(')')) throw Error("missing )")
                return n
            }
            if (i < s.length && (s[i].isDigit() || s[i] == '.')) {
                val start = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                if (i + 1 < s.length && s[i] == 'e' && (s[i + 1].isDigit() || (s[i + 1] == '-' || s[i + 1] == '+') && i + 2 < s.length && s[i + 2].isDigit())) {
                    i += 2
                    while (i < s.length && s[i].isDigit()) i++
                }
                return Node.Num(s.substring(start, i).toDoubleOrNull() ?: throw Error("bad number"))
            }
            if (i < s.length && s[i].isLetter()) {
                val start = i
                while (i < s.length && s[i].isLetterOrDigit()) i++
                val id = s.substring(start, i)
                CONSTANTS[id]?.let { return Node.Const(id.replace("π", "pi"), it) }
                if (id == "inf") return Node.Num(Double.POSITIVE_INFINITY)
                if (id in FUNCTIONS) {
                    if (!eat('(')) throw Error("missing ( after $id")
                    val arg = expression()
                    if (!eat(')')) throw Error("missing )")
                    return Node.Fn(if (id == "log10") "log" else id, arg)
                }
                if (id.length == 1) return Node.Var(id)
                throw Error("unknown '$id'")
            }
            throw Error(if (i < s.length) "unexpected '${s[i]}'" else "unexpected end")
        }
    }

    fun eval(n: Node, env: Map<String, Double>): Double = when (n) {
        is Node.Num -> n.v
        is Node.Const -> n.v
        is Node.Var -> env[n.name] ?: throw Error("no value for ${n.name}")
        is Node.Add -> eval(n.a, env) + eval(n.b, env)
        is Node.Sub -> eval(n.a, env) - eval(n.b, env)
        is Node.Mul -> eval(n.a, env) * eval(n.b, env)
        is Node.Div -> eval(n.a, env) / eval(n.b, env)
        is Node.Pow -> power(eval(n.a, env), eval(n.b, env))
        is Node.Neg -> -eval(n.a, env)
        is Node.Fn -> (FUNCTIONS[n.name] ?: throw Error("unknown ${n.name}"))(eval(n.a, env))
    }

    fun power(x: Double, y: Double): Double {
        if (x < 0 && y != floor(y) && y.isFinite()) {
            // An odd denominator up to a million: 1e-20 is no root.
            val inverse = 1 / y
            val q = Math.rint(inverse)
            if (abs(inverse - q) < 1e-9 && abs(q) in 3.0..1e6 && q.toLong() % 2 != 0L) return -(-x).pow(y)
            for (d in 3..9 step 2) {
                val p = Math.rint(y * d)
                if (p != 0.0 && abs(y * d - p) < 1e-9) return if (p.toLong() % 2 != 0L) -(-x).pow(y) else (-x).pow(y)
            }
        }
        return x.pow(y)
    }

    private fun variables(n: Node, out: MutableSet<String> = sortedSetOf()): Set<String> {
        when (n) {
            is Node.Var -> out += n.name
            is Node.Add -> { variables(n.a, out); variables(n.b, out) }
            is Node.Sub -> { variables(n.a, out); variables(n.b, out) }
            is Node.Mul -> { variables(n.a, out); variables(n.b, out) }
            is Node.Div -> { variables(n.a, out); variables(n.b, out) }
            is Node.Pow -> { variables(n.a, out); variables(n.b, out) }
            is Node.Neg -> variables(n.a, out)
            is Node.Fn -> variables(n.a, out)
            else -> Unit
        }
        return out
    }

    private fun has(n: Node, v: String) = v in variables(n)

    fun derivative(n: Node, v: String): Node = simplify(d(n, v))

    private fun d(n: Node, v: String): Node = when (n) {
        is Node.Num, is Node.Const -> ZERO
        is Node.Var -> if (n.name == v) ONE else ZERO
        is Node.Add -> Node.Add(d(n.a, v), d(n.b, v))
        is Node.Sub -> Node.Sub(d(n.a, v), d(n.b, v))
        is Node.Mul -> Node.Add(Node.Mul(d(n.a, v), n.b), Node.Mul(n.a, d(n.b, v)))
        is Node.Div -> Node.Div(Node.Sub(Node.Mul(d(n.a, v), n.b), Node.Mul(n.a, d(n.b, v))), Node.Pow(n.b, TWO))
        is Node.Neg -> Node.Neg(d(n.a, v))
        is Node.Pow -> when {
            !has(n.b, v) -> Node.Mul(Node.Mul(n.b, Node.Pow(n.a, Node.Sub(n.b, ONE))), d(n.a, v))
            !has(n.a, v) -> Node.Mul(Node.Mul(n, Node.Fn("ln", n.a)), d(n.b, v))
            else -> Node.Mul(n, Node.Add(Node.Mul(d(n.b, v), Node.Fn("ln", n.a)), Node.Div(Node.Mul(n.b, d(n.a, v)), n.a)))
        }
        is Node.Fn -> {
            val u = n.a
            val inner = d(u, v)
            val outer: Node = when (n.name) {
                "sin" -> Node.Fn("cos", u)
                "cos" -> Node.Neg(Node.Fn("sin", u))
                "tan" -> Node.Div(ONE, Node.Pow(Node.Fn("cos", u), TWO))
                "exp" -> Node.Fn("exp", u)
                "ln" -> Node.Div(ONE, u)
                "log" -> Node.Div(ONE, Node.Mul(u, Node.Fn("ln", Node.Num(10.0))))
                "log2" -> Node.Div(ONE, Node.Mul(u, Node.Fn("ln", TWO)))
                "sqrt" -> Node.Div(ONE, Node.Mul(TWO, Node.Fn("sqrt", u)))
                "cbrt" -> Node.Div(ONE, Node.Mul(Node.Num(3.0), Node.Pow(Node.Fn("cbrt", u), TWO)))
                "asin" -> Node.Div(ONE, Node.Fn("sqrt", Node.Sub(ONE, Node.Pow(u, TWO))))
                "acos" -> Node.Neg(Node.Div(ONE, Node.Fn("sqrt", Node.Sub(ONE, Node.Pow(u, TWO)))))
                "atan" -> Node.Div(ONE, Node.Add(ONE, Node.Pow(u, TWO)))
                "sinh" -> Node.Fn("cosh", u)
                "cosh" -> Node.Fn("sinh", u)
                "tanh" -> Node.Div(ONE, Node.Pow(Node.Fn("cosh", u), TWO))
                "abs" -> Node.Fn("sign", u)
                else -> throw Error("no derivative for ${n.name}")
            }
            Node.Mul(outer, inner)
        }
    }

    fun antiderivative(n: Node, v: String): Node? = runCatching { integral(simplify(n), v)?.let { simplify(it) } }.getOrNull()

    private fun linear(n: Node, v: String): Double? {
        val slope = simplify(d(n, v))
        if (has(slope, v)) return null
        val a = eval(slope, emptyMap())
        return a.takeIf { it != 0.0 && it.isFinite() }
    }

    private fun integral(n: Node, v: String): Node? {
        if (!has(n, v)) return Node.Mul(n, Node.Var(v))
        return when (n) {
            is Node.Var -> Node.Div(Node.Pow(n, TWO), TWO)
            is Node.Add -> Node.Add(integral(n.a, v) ?: return null, integral(n.b, v) ?: return null)
            is Node.Sub -> Node.Sub(integral(n.a, v) ?: return null, integral(n.b, v) ?: return null)
            is Node.Neg -> Node.Neg(integral(n.a, v) ?: return null)
            is Node.Mul -> when {
                !has(n.a, v) -> Node.Mul(n.a, integral(n.b, v) ?: return null)
                !has(n.b, v) -> Node.Mul(n.b, integral(n.a, v) ?: return null)
                else -> null
            }
            is Node.Div -> when {
                !has(n.b, v) -> Node.Div(integral(n.a, v) ?: return null, n.b)
                !has(n.a, v) -> {
                    val a = linear(n.b, v)
                    when {
                        a != null -> Node.Div(Node.Mul(n.a, Node.Fn("ln", Node.Fn("abs", n.b))), Node.Num(a))
                        n.b == Node.Add(ONE, Node.Pow(Node.Var(v), TWO)) || n.b == Node.Add(Node.Pow(Node.Var(v), TWO), ONE) ->
                            Node.Mul(n.a, Node.Fn("atan", Node.Var(v)))
                        else -> null
                    }
                }
                else -> null
            }
            is Node.Pow -> {
                val baseA = linear(n.a, v)
                when {
                    baseA != null && !has(n.b, v) -> {
                        val k = eval(n.b, emptyMap())
                        if (k == -1.0) {
                            Node.Div(Node.Fn("ln", Node.Fn("abs", n.a)), Node.Num(baseA))
                        } else {
                            Node.Div(Node.Pow(n.a, Node.Num(k + 1)), Node.Num((k + 1) * baseA))
                        }
                    }
                    !has(n.a, v) -> {
                        val a = linear(n.b, v) ?: return null
                        val base = eval(n.a, emptyMap())
                        if (n.a is Node.Const && n.a.name == "e") Node.Div(n, Node.Num(a)) else Node.Div(n, Node.Mul(Node.Num(a), Node.Fn("ln", n.a)).takeIf { base > 0 } ?: return null)
                    }
                    else -> null
                }
            }
            is Node.Fn -> {
                val a = linear(n.a, v) ?: return when {
                    n.name == "ln" && n.a == Node.Var(v) -> Node.Sub(Node.Mul(n.a, n), n.a)
                    else -> null
                }
                val u = n.a
                val f: Node = when (n.name) {
                    "sin" -> Node.Neg(Node.Fn("cos", u))
                    "cos" -> Node.Fn("sin", u)
                    "tan" -> Node.Neg(Node.Fn("ln", Node.Fn("abs", Node.Fn("cos", u))))
                    "exp" -> Node.Fn("exp", u)
                    "sinh" -> Node.Fn("cosh", u)
                    "cosh" -> Node.Fn("sinh", u)
                    "sqrt" -> Node.Div(Node.Mul(TWO, Node.Pow(u, Node.Num(1.5))), Node.Num(3.0))
                    "ln" -> Node.Sub(Node.Mul(u, Node.Fn("ln", u)), u)
                    else -> return null
                }
                if (a == 1.0) f else Node.Div(f, Node.Num(a))
            }
            else -> null
        }
    }

    fun simplify(n: Node): Node {
        var current = n
        repeat(8) {
            alive()
            val next = step(current)
            if (next == current) return current
            current = next
        }
        return current
    }

    private fun num(n: Node): Double? = (n as? Node.Num)?.v

    private fun whole(x: Double) = x == floor(x) && abs(x) < 1e15

    private fun step(n: Node): Node = when (n) {
        is Node.Add -> {
            val a = step(n.a)
            val b = step(n.b)
            val x = num(a)
            val y = num(b)
            when {
                x != null && y != null -> Node.Num(x + y)
                x == 0.0 -> b
                y == 0.0 -> a
                b is Node.Neg -> Node.Sub(a, b.a)
                y != null && y < 0 -> Node.Sub(a, Node.Num(-y))
                a == b -> Node.Mul(TWO, a)
                else -> Node.Add(a, b)
            }
        }
        is Node.Sub -> {
            val a = step(n.a)
            val b = step(n.b)
            val x = num(a)
            val y = num(b)
            when {
                x != null && y != null -> Node.Num(x - y)
                y == 0.0 -> a
                x == 0.0 -> Node.Neg(b)
                a == b -> ZERO
                b is Node.Neg -> Node.Add(a, b.a)
                else -> Node.Sub(a, b)
            }
        }
        is Node.Mul -> {
            val a = step(n.a)
            val b = step(n.b)
            val x = num(a)
            val y = num(b)
            when {
                x != null && y != null -> Node.Num(x * y)
                x == 0.0 || y == 0.0 -> ZERO
                x == 1.0 -> b
                y == 1.0 -> a
                x == -1.0 -> Node.Neg(b)
                y == -1.0 -> Node.Neg(a)
                y != null -> Node.Mul(b, a)
                a is Node.Neg -> Node.Neg(Node.Mul(a.a, b))
                b is Node.Neg -> Node.Neg(Node.Mul(a, b.a))
                x != null && b is Node.Mul && num(b.a) != null -> Node.Mul(Node.Num(x * num(b.a)!!), b.b)
                x != null && b is Node.Div && num(b.b) != null && whole(x / num(b.b)!!) -> Node.Mul(Node.Num(x / num(b.b)!!), b.a)
                a == b -> Node.Pow(a, TWO)
                b is Node.Pow && b.a == a && num(b.b) != null -> Node.Pow(a, Node.Num(num(b.b)!! + 1))
                a is Node.Pow && a.a == b && num(a.b) != null -> Node.Pow(b, Node.Num(num(a.b)!! + 1))
                a is Node.Fn && a.name == "exp" && b is Node.Fn && b.name == "exp" -> Node.Fn("exp", Node.Add(a.a, b.a))
                else -> Node.Mul(a, b)
            }
        }
        is Node.Div -> {
            val a = step(n.a)
            val b = step(n.b)
            val x = num(a)
            val y = num(b)
            when {
                x != null && y != null && y != 0.0 && whole(x / y) -> Node.Num(x / y)
                y == 1.0 -> a
                x == 0.0 -> ZERO
                a == b -> ONE
                a is Node.Neg -> Node.Neg(Node.Div(a.a, b))
                y != null && a is Node.Mul && num(a.a) != null && whole(num(a.a)!! / y) -> Node.Mul(Node.Num(num(a.a)!! / y), a.b)
                else -> Node.Div(a, b)
            }
        }
        is Node.Pow -> {
            val a = step(n.a)
            val b = step(n.b)
            val x = num(a)
            val y = num(b)
            when {
                y == 0.0 -> ONE
                y == 1.0 -> a
                x != null && y != null && whole(x) && whole(y) && y > 0 -> Node.Num(x.pow(y))
                a is Node.Const && a.name == "e" -> Node.Fn("exp", b)
                a is Node.Fn && a.name == "exp" -> Node.Fn("exp", Node.Mul(b, a.a))
                else -> Node.Pow(a, b)
            }
        }
        is Node.Neg -> {
            val a = step(n.a)
            when {
                a is Node.Neg -> a.a
                num(a) != null -> Node.Num(-num(a)!!)
                else -> Node.Neg(a)
            }
        }
        is Node.Fn -> {
            val a = step(n.a)
            when {
                n.name == "ln" && a is Node.Const && a.name == "e" -> ONE
                n.name == "ln" && a is Node.Fn && a.name == "exp" -> a.a
                n.name == "exp" && a is Node.Fn && a.name == "ln" -> a.a
                n.name == "exp" && num(a) == 0.0 -> ONE
                else -> Node.Fn(n.name, a)
            }
        }
        else -> n
    }

    fun print(n: Node): String = when (n) {
        is Node.Num -> Calculator.format(n.v)
        is Node.Const -> n.name
        is Node.Var -> n.name
        is Node.Add -> "${print(n.a)} + ${print(n.b)}"
        is Node.Sub -> "${print(n.a)} - ${wrap(n.b, n.b is Node.Add || n.b is Node.Sub)}"
        is Node.Neg -> "-" + wrap(n.a, n.a is Node.Add || n.a is Node.Sub)
        is Node.Mul -> {
            val a = n.a
            val b = n.b
            val number = a is Node.Num && a.v >= 0
            val tight = b is Node.Var || b is Node.Fn || b is Node.Const || (b is Node.Pow && (b.a is Node.Var || b.a is Node.Const))
            if (number && tight) {
                print(a) + print(b)
            } else {
                wrap(a, a is Node.Add || a is Node.Sub) + "*" + wrap(b, b is Node.Add || b is Node.Sub || b is Node.Neg)
            }
        }
        is Node.Div -> wrap(n.a, n.a is Node.Add || n.a is Node.Sub) + "/" +
            wrap(n.b, n.b !is Node.Num && n.b !is Node.Var && n.b !is Node.Const && n.b !is Node.Fn)
        is Node.Pow -> wrap(n.a, !(n.a is Node.Num && n.a.v >= 0) && n.a !is Node.Var && n.a !is Node.Const && !(n.a is Node.Fn && n.a.name != "exp")) + "^" +
            wrap(n.b, n.b !is Node.Num && n.b !is Node.Var && n.b !is Node.Const)
        is Node.Fn -> if (n.name == "exp") "e^" + wrap(n.a, n.a !is Node.Num && n.a !is Node.Var) else "${n.name}(${print(n.a)})"
    }

    private fun wrap(n: Node, parentheses: Boolean): String = if (parentheses) "(${print(n)})" else print(n)

    // The integral and how far off it may be.
    fun definite(f: (Double) -> Double, a: Double, b: Double): Pair<Double, Double> {
        if (a == b) return 0.0 to 0.0
        if (a > b) return definite(f, b, a).let { (v, e) -> -v to e }
        if (a.isInfinite() && b.isInfinite()) {
            val (left, errLeft) = definite(f, a, 0.0)
            val (right, errRight) = definite(f, 0.0, b)
            return left + right to errLeft + errRight
        }
        if (a.isInfinite() || b.isInfinite()) {
            val from = if (a.isInfinite()) b else a
            val way = if (a.isInfinite()) -1.0 else 1.0
            // What is left past 1e10 must be nothing for Simpson's cut at 1e12 to hold.
            val tail = listOf(1e10, 1e11, 1e12).maxOf { x -> abs(f(from + way * x) * x) }.let { if (it.isNaN()) Double.POSITIVE_INFINITY else it }
            return settle({ t -> f(from + way * t / (1 - t)) / ((1 - t) * (1 - t)) }, 0.0, 1.0, 1.0 - 1e-12, tail, 0)
        }
        return settle(f, a, b, b, 0.0, 0)
    }

    private fun settle(f: (Double) -> Double, a: Double, b: Double, end: Double, tail: Double, splits: Int): Pair<Double, Double> {
        val m = (a + b) / 2
        if (splits < 3 && f(m).isInfinite()) {
            val (left, errLeft) = settle(f, a, m, m, 0.0, splits + 1)
            val (right, errRight) = settle(f, m, b, end, tail, splits + 1)
            return left + right to errLeft + errRight
        }
        val fine = tanhSinh(f, a, b)
        if (fine.second <= 1e-12 * max(1.0, abs(fine.first))) return fine
        val rough = simpson(f, a, end).let { (v, e) -> v to e + tail }
        return if (rough.second < fine.second) rough else fine
    }

    // Tanh-sinh: the nodes crowd toward both ends, so a singularity there costs nothing.
    private fun tanhSinh(f: (Double) -> Double, a: Double, b: Double): Pair<Double, Double> {
        val r = (b - a) / 2
        var sum = f(a + r) * PI / 2 * r
        var h = 1.0
        var last = Double.NaN
        var err = Double.POSITIVE_INFINITY
        if (!sum.isFinite()) return Double.NaN to err
        for (level in 0..10) {
            var edgeLeft = 0.0
            var edgeRight = 0.0
            var k = 1
            while (true) {
                val t = k * h
                val u = PI / 2 * sinh(t)
                val d = 2 * r / (1 + exp(2 * u))
                if (d < 1e-150 || (a + d == a && b - d == b)) break
                val w = r * PI / 2 * cosh(t) / (cosh(u) * cosh(u))
                if (a + d != a) {
                    val y = w * f(a + d)
                    if (!y.isFinite()) return Double.NaN to Double.POSITIVE_INFINITY
                    sum += y
                    edgeLeft = abs(y)
                }
                if (b - d != b) {
                    val y = w * f(b - d)
                    if (!y.isFinite()) return Double.NaN to Double.POSITIVE_INFINITY
                    sum += y
                    edgeRight = abs(y)
                }
                k += if (level == 0) 1 else 2
            }
            val estimate = sum * h
            err = max(abs(estimate - last), max(edgeLeft, edgeRight))
            if (level >= 6 && err <= 1e-12 * max(1.0, abs(estimate))) return estimate to err
            last = estimate
            h /= 2
        }
        return last to err
    }

    // Adaptive Simpson, for kinks and jumps inside; what didn't settle by the end counts as error.
    private fun simpson(f: (Double) -> Double, a: Double, b: Double): Pair<Double, Double> {
        fun safe(x: Double): Double = f(x).let { if (it.isFinite()) it else f(x + 1e-12 * max(1.0, abs(x))) }
        val fa = safe(a)
        val fb = safe(b)
        val m = (a + b) / 2
        val fm = safe(m)
        var calls = 0
        var unsettled = 0.0
        fun step(a: Double, b: Double, fa: Double, fm: Double, fb: Double, whole: Double, eps: Double, depth: Int): Double {
            val m = (a + b) / 2
            val lm = (a + m) / 2
            val rm = (m + b) / 2
            val flm = safe(lm)
            val frm = safe(rm)
            calls += 2
            val left = (m - a) / 6 * (fa + 4 * flm + fm)
            val right = (b - m) / 6 * (fm + 4 * frm + fb)
            val delta = left + right - whole
            if (abs(delta) <= 15 * eps) return left + right + delta / 15
            if (depth <= 0 || calls > 200000 || !delta.isFinite()) {
                unsettled += abs(delta)
                return left + right + delta / 15
            }
            return step(a, m, fa, flm, fm, left, eps / 2, depth - 1) + step(m, b, fm, frm, fb, right, eps / 2, depth - 1)
        }
        val whole = (b - a) / 6 * (fa + 4 * fm + fb)
        val value = step(a, b, fa, fm, fb, whole, 1e-10, 48)
        return value to if (unsettled.isNaN()) Double.POSITIVE_INFINITY else unsettled + 1e-10
    }

    private const val EPS = 2.220446049250313e-16

    // The value at x, and how far rounding (and x itself, known to dx) can move it.
    private fun noisy(n: Node, v: String, x: Double, dx: Double): Pair<Double, Double> {
        fun rounded(y: Double, e: Double) = y to e + EPS * abs(y)
        fun both(a: Node, b: Node) = noisy(a, v, x, dx) to noisy(b, v, x, dx)
        return when (n) {
            is Node.Num -> n.v to if (n.v == Math.rint(n.v)) 0.0 else EPS * abs(n.v)
            is Node.Const -> n.v to EPS * abs(n.v)
            is Node.Var -> if (n.name == v) x to dx else throw Error("no value for ${n.name}")
            is Node.Neg -> noisy(n.a, v, x, dx).let { (y, e) -> -y to e }
            is Node.Add -> both(n.a, n.b).let { (p, q) -> rounded(p.first + q.first, p.second + q.second) }
            is Node.Sub -> both(n.a, n.b).let { (p, q) -> rounded(p.first - q.first, p.second + q.second) }
            is Node.Mul -> both(n.a, n.b).let { (p, q) ->
                val (a, ea) = p
                val (b, eb) = q
                rounded(a * b, abs(b) * ea + abs(a) * eb + ea * eb)
            }
            is Node.Div -> both(n.a, n.b).let { (p, q) ->
                val (a, ea) = p
                val (b, eb) = q
                rounded(a / b, (ea + abs(a / b) * eb) / abs(b))
            }
            is Node.Pow -> both(n.a, n.b).let { (p, q) ->
                val (a, ea) = p
                val (b, eb) = q
                val y = power(a, b)
                val slope = when {
                    a != 0.0 -> abs(b * y / a)
                    b > 1 -> 0.0
                    b == 1.0 -> 1.0
                    else -> Double.POSITIVE_INFINITY
                }
                rounded(y, slope * ea + if (eb == 0.0 || y == 0.0) 0.0 else abs(y * ln(abs(a))) * eb)
            }
            is Node.Fn -> noisy(n.a, v, x, dx).let { (u, eu) ->
                val y = (FUNCTIONS[n.name] ?: throw Error("unknown ${n.name}"))(u)
                val slope = when (n.name) {
                    "sqrt" -> 1 / (2 * y)
                    "cbrt" -> 1 / (3 * y * y)
                    "abs" -> 1.0
                    "sign" -> 0.0
                    "ln" -> 1 / abs(u)
                    "log" -> 1 / (abs(u) * ln(10.0))
                    "log2" -> 1 / (abs(u) * ln(2.0))
                    "exp" -> y
                    "sin" -> abs(cos(u))
                    "cos" -> abs(sin(u))
                    "tan" -> 1 + y * y
                    "asin", "acos" -> 1 / sqrt(1 - u * u)
                    "atan" -> 1 / (1 + u * u)
                    "sinh" -> cosh(u)
                    "cosh" -> abs(sinh(u))
                    "tanh" -> 1 - y * y
                    else -> Double.POSITIVE_INFINITY
                }
                rounded(y, slope * eu + EPS * abs(y))
            }
        }
    }

    // The eight real roots nearest to 0, in order: sign changes, and minima rounding can't tell from 0.
    fun roots(f: Node, v: String): Pair<List<Double>, Boolean> {
        val budget = 300_000
        var calls = 0
        fun at(x: Double): Double {
            calls++
            alive()
            return eval(f, mapOf(v to x))
        }
        fun level(x: Double, dx: Double) = noisy(f, v, x, dx).second
        fun snap(x: Double, lo: Double, hi: Double): Double {
            if (x == 0.0) return x
            val fx = abs(at(x))
            val exact = java.math.BigDecimal(x)
            for (digits in 0..15) {
                val c = if (digits == 0) 0.0 else exact.round(java.math.MathContext(digits)).toDouble()
                if (c == x) return x
                if (c < lo || c > hi) continue
                val fc = abs(at(c))
                if (fc <= fx || fc <= 4 * level(c, EPS * abs(c))) return c
            }
            return x
        }
        val found = ArrayList<Double>()
        fun apart(a: Double, b: Double): Boolean {
            val m = (a + b) / 2
            return abs(at(m)) > 4 * level(m, EPS * abs(m))
        }
        // A root that close to one found is the same one, unless f between them is clearly off 0: two roots.
        fun add(x: Double): Boolean {
            if (found.any { it == x }) return false
            if (found.any { abs(it - x) < 1e-7 * max(abs(it), abs(x)) && !apart(it, x) }) return false
            found += x
            return true
        }
        fun bisect(x0: Double, x1: Double, y0: Double, y1: Double): Double? {
            var lo = x0
            var hi = x1
            var flo = y0
            for (i in 0 until 1100) {
                val mid = (lo + hi) / 2
                if (mid == lo || mid == hi) break
                val fm = at(mid)
                if (fm == 0.0 || sign(fm) != sign(flo)) hi = mid else {
                    lo = mid
                    flo = fm
                }
            }
            val r = (lo + hi) / 2
            return if (abs(at(r)) < 1e-6 * max(1.0, abs(y0) + abs(y1))) snap(r, minOf(x0, x1), maxOf(x0, x1)) else null
        }
        // Golden section on s*f between two points where it is higher: one root, two if it dips through 0, or none.
        fun deepest(x0: Double, x2: Double, y0: Double, s: Double): List<Double> {
            var lo = minOf(x0, x2)
            var hi = maxOf(x0, x2)
            val g = 0.6180339887498949
            var c = hi - g * (hi - lo)
            var d = lo + g * (hi - lo)
            var fc = s * at(c)
            var fd = s * at(d)
            for (i in 0 until 120) {
                if (fc < fd) {
                    hi = d
                    d = c
                    fd = fc
                    c = hi - g * (hi - lo)
                    fc = s * at(c)
                } else {
                    lo = c
                    c = d
                    fc = fd
                    d = lo + g * (hi - lo)
                    fd = s * at(d)
                }
                if (!(c < d)) break
            }
            val x = if (fc < fd) c else d
            val y = at(x)
            if (s * y < 0) return listOfNotNull(bisect(x0, x, y0, y), bisect(x, x2, y, y0))
            if (abs(y) > 4 * level(x, max(hi - lo, EPS * abs(x)))) return emptyList()
            return listOf(snap(x, minOf(x0, x2), maxOf(x0, x2)))
        }
        // Outwards from x(0) to x(steps); stops at eight roots, the nearest in this stretch.
        fun scan(steps: Int, x: (Int) -> Double) {
            var here = 0
            fun keep(r: Double?) {
                if (r != null && add(r)) here++
            }
            var x0 = x(-1)
            var y0 = at(x0)
            var x1 = x(0)
            var y1 = at(x1)
            for (k in 0..steps) {
                if (here >= 8 || calls > budget) return
                val x2 = x(k + 1)
                val y2 = at(x2)
                if (y0.isFinite() && y1.isFinite() && y0 != 0.0 && y1 != 0.0 && sign(y0) != sign(y1)) keep(bisect(x0, x1, y0, y1))
                if (y1 == 0.0) {
                    // A 0 among zeros is underflow (e^x far left), not a root: each side must show something.
                    fun side(far: Double) = at((x1 + far) / 2) != 0.0 || at(x1 + (far - x1) / 4) != 0.0
                    // Another root in the step on that side, past this one.
                    fun next(far: Double, yf: Double) {
                        val by = x1 + (far - x1) / 1048576
                        val yb = at(by)
                        if (yb != 0.0 && yb.isFinite() && yf != 0.0 && yf.isFinite() && sign(yb) != sign(yf)) keep(bisect(by, far, yb, yf))
                    }
                    if (side(x0) && side(x2)) {
                        keep(x1)
                        next(x0, y0)
                        next(x2, y2)
                    }
                } else if (y0.isFinite() && y2.isFinite() && sign(y0) == sign(y1) && sign(y1) == sign(y2)) {
                    val s = sign(y1)
                    val (a0, a1, a2) = Triple(s * y0, s * y1, s * y2)
                    if (a1 <= a0 && a1 < a2 && 2 * a1 <= max(a0, a2)) deepest(x0, x2, y0, s).forEach { keep(it) }
                }
                x0 = x1
                y0 = y1
                x1 = x2
                y1 = y2
            }
        }
        val near: List<(Int) -> Double> = listOf({ k -> 10.0 * k / 10000 }, { k -> -10.0 * k / 10000 })
        val mid: List<(Int) -> Double> = listOf({ k -> 10 + 990.0 * k / 20000 }, { k -> -10 - 990.0 * k / 20000 })
        near.forEach { scan(10000, it) }
        if (found.size < 8) mid.forEach { scan(20000, it) }
        for (decade in 3 until 12) {
            if (found.size >= 8 || calls > budget) break
            scan(2000) { k -> 10.0.pow(decade + k / 2000.0) }
            scan(2000) { k -> -(10.0.pow(decade + k / 2000.0)) }
        }
        return found.sortedBy { abs(it) }.take(8).sorted() to (found.size < 8 && calls <= budget)
    }

    private val CALL = Regex("^\\s*([a-záéíóú]+)\\s*\\((.*)\\)\\s*$")

    private val NAMES = mapOf(
        "diff" to "diff", "derivative" to "diff", "derivada" to "diff", "deriva" to "diff", "der" to "diff",
        "integrate" to "integrate", "integral" to "integrate", "integra" to "integrate", "int" to "integrate",
        "solve" to "solve", "resuelve" to "solve", "resolver" to "solve",
        "sum" to "sum", "suma" to "sum", "sumatorio" to "sum",
        "product" to "product", "producto" to "product", "prod" to "product",
        "limit" to "limit", "limite" to "limit", "límite" to "limit", "lim" to "limit",
    )

    fun calculate(text: String): Calculator.Answer? {
        val m = CALL.matchEntire(normalize(text)) ?: return null
        val what = NAMES[m.groupValues[1]] ?: return null
        val args = split(m.groupValues[2])
        if (args.isEmpty() || args[0].isBlank()) throw Error("nothing to work on")
        return when (what) {
            "diff" -> diff(args)
            "integrate" -> integrate(args)
            "solve" -> solve(args)
            "sum", "product" -> series(args, what == "sum")
            else -> limit(args)
        }
    }

    private fun split(inside: String): List<String> {
        val out = ArrayList<String>()
        var depth = 0
        val current = StringBuilder()
        for (c in inside) {
            when {
                c == '(' -> depth++
                c == ')' -> depth--
            }
            if (c == ';' && depth == 0) {
                out += current.toString().trim()
                current.clear()
            } else {
                current.append(c)
            }
        }
        out += current.toString().trim()
        return out
    }

    private fun isName(arg: String) = arg.length == 1 && arg[0].isLetter() && arg != "e"

    private fun variableOf(f: Node, named: String?): String {
        if (named != null) return named
        val found = variables(f)
        return when (found.size) {
            0 -> "x"
            1 -> found.first()
            else -> throw Error("say which variable: ${found.joinToString()}")
        }
    }

    private fun number(arg: String): Double = eval(parse(arg), emptyMap())

    private fun function(f: Node, v: String): (Double) -> Double = { x ->
        alive()
        eval(f, mapOf(v to x))
    }

    // A calculation the drawer no longer wants stops at its next step.
    private fun alive() {
        if (Thread.currentThread().isInterrupted) throw Error("stopped")
    }

    private fun diff(args: List<String>): Calculator.Answer {
        val f = parse(args[0])
        val named = args.getOrNull(1)?.takeIf { isName(it) }
        val v = variableOf(f, named)
        val at = args.drop(if (named != null) 2 else 1).firstOrNull()?.let { number(it) }
        val symbolic = runCatching { derivative(f, v) }.getOrNull() ?: throw Unsure("no derivative")
        if (at == null) {
            // Checked against the slope of f where f has a value: (-1)^x has none, and no derivative either.
            val checked = SAMPLES.count { x -> slopeAgrees(f, symbolic, v, x) ?: return@count false }
            if (checked < 2 || SAMPLES.any { x -> slopeAgrees(f, symbolic, v, x) == false }) throw Unsure("no derivative")
            val value = runCatching { eval(symbolic, emptyMap()) }.getOrDefault(Double.NaN)
            return Calculator.Answer(value, print(symbolic))
        }
        if (slopeAgrees(f, symbolic, v, at) != true) throw Unsure("no derivative there")
        val value = eval(symbolic, mapOf(v to at))
        return Calculator.Answer(value, Calculator.format(value))
    }

    // Where to check a derivative or an antiderivative written without a point.
    private val SAMPLES = doubleArrayOf(0.5, 1.3, 2.7, 5.3, -0.7, -1.9, 0.11)

    // Whether f's slope on each side of x is the symbolic derivative's value there: true or false, or null
    // where f or the derivative have no value. A kink (abs(x) at 0) has two slopes, and no derivative.
    private fun slopeAgrees(f: Node, d: Node, v: String, x: Double): Boolean? {
        val g = function(f, v)
        val h = 1e-6 * max(1.0, abs(x))
        val y = g(x)
        val left = g(x - h)
        val right = g(x + h)
        val slope = runCatching { eval(d, mapOf(v to x)) }.getOrNull()
        if (!y.isFinite() || !left.isFinite() || !right.isFinite() || slope == null || !slope.isFinite()) return null
        val size = max(1.0, abs(slope))
        val backward = (y - left) / h
        val forward = (right - y) / h
        val rounding = 1e-13 * abs(y) / h
        return abs(forward - backward) <= 1e-3 * size + rounding &&
            abs((right - left) / (2 * h) - slope) <= 1e-4 * size + rounding
    }

    private fun integrate(args: List<String>): Calculator.Answer {
        val f = parse(args[0])
        val named = args.getOrNull(1)?.takeIf { isName(it) }
        val v = variableOf(f, named)
        val bounds = args.drop(if (named != null) 2 else 1)
        if (bounds.isEmpty()) {
            val F = antiderivative(f, v) ?: throw Unsure("no antiderivative by the rules: give it bounds")
            // F's derivative must give f back where f has a value.
            val dF = runCatching { derivative(F, v) }.getOrNull() ?: throw Unsure("no antiderivative")
            var checked = 0
            for (x in SAMPLES) {
                val want = runCatching { eval(f, mapOf(v to x)) }.getOrNull()?.takeIf { it.isFinite() } ?: continue
                val got = runCatching { eval(dF, mapOf(v to x)) }.getOrNull()
                if (got == null || !(abs(got - want) <= 1e-9 * max(1.0, abs(want)))) throw Unsure("no antiderivative")
                checked++
            }
            if (checked < 2) throw Unsure("no antiderivative")
            return Calculator.Answer(Double.NaN, print(F) + " + C")
        }
        if (bounds.size != 2) throw Error("two bounds")
        val a = number(bounds[0])
        val b = number(bounds[1])
        val (value, err) = definite(function(f, v), a, b)
        if (!value.isFinite() || !(err <= 1e-6 * max(1.0, abs(value)))) throw Unsure("it doesn't converge")
        val exact = if (abs(value - Math.rint(value)) < max(1e-9, 10 * err)) Math.rint(value) else trusted(value, 10 * err)
        return Calculator.Answer(exact, Calculator.format(exact))
    }

    private fun solve(args: List<String>): Calculator.Answer {
        val equation = args[0]
        val sides = equation.split('=')
        if (sides.size > 2) throw Error("one =")
        val f = if (sides.size == 2) Node.Sub(parse(sides[0]), parse(sides[1])) else parse(sides[0])
        val v = variableOf(f, args.getOrNull(1)?.takeIf { isName(it) })
        val (roots, all) = roots(f, v)
        // None found isn't none there: the scan only looks so far.
        if (roots.isEmpty()) throw Unsure("no roots found")
        // Eight found: there may be more past them, and … says so.
        val shown = roots.map { Calculator.format(it) }.distinct()
        return Calculator.Answer(roots.first(), shown.joinToString(", ") { "$v = $it" } + if (all) "" else ", …")
    }

    private fun series(args: List<String>, sum: Boolean): Calculator.Answer {
        if (args.size != 4 || !isName(args[1])) throw Error("f; i; from; to")
        val f = parse(args[0])
        val i = args[1]
        val from = number(args[2])
        val to = number(args[3])
        if (!whole(from) || !whole(to) || to - from > 1e6) throw Error("whole bounds, a million terms at most")
        var acc = if (sum) 0.0 else 1.0
        var k = from
        while (k <= to) {
            alive()
            val term = eval(f, mapOf(i to k))
            acc = if (sum) acc + term else acc * term
            k += 1.0
        }
        return Calculator.Answer(acc, Calculator.format(acc))
    }

    private fun limit(args: List<String>): Calculator.Answer {
        val f = parse(args[0])
        val named = args.getOrNull(1)?.takeIf { isName(it) }
        val v = variableOf(f, named)
        val at = args.drop(if (named != null) 2 else 1).firstOrNull() ?: throw Error("where to")
        val g = function(f, v)
        val a = number(at)
        val value = continuous(g, a) ?: vanishes(f, v, g, a) ?: run {
            val (x, err) = settled(g, a) ?: throw Unsure("it doesn't settle")
            if (!holds(f, v, a, x)) throw Unsure("it doesn't settle")
            // Extrapolated from rounded values: nine digits at most, so the last one shown is right.
            if (abs(x - Math.rint(x)) < max(16 * err, 1e-9 * max(1.0, abs(x)))) Math.rint(x) else trusted(x, max(err, 5e-9 * abs(x)))
        }
        return Calculator.Answer(value, Calculator.format(value))
    }

    // f(a) itself, when f has a value at a and comes to it from both sides (sqrt(abs(x)) at 0); null otherwise.
    private fun continuous(g: (Double) -> Double, a: Double): Double? {
        if (a.isInfinite()) return null
        val y = g(a)
        if (!y.isFinite()) return null
        val s = max(1.0, abs(a))
        val off = doubleArrayOf(1e-6, 1e-8, 1e-10, 1e-12).map { t ->
            val left = g(a - 0.7310585786300049 * t * s)
            val right = g(a + 0.7310585786300049 * t * s)
            if (!left.isFinite() || !right.isFinite()) return null
            max(abs(left - y), abs(right - y))
        }
        return if (off.last() <= 1e-6 * max(1.0, abs(y)) && off.last() <= off.first()) y else null
    }

    // 0 at infinity when f is 0 far out and comes down to it (x^2*e^(-x), which underflows to 0 too soon to extrapolate).
    private fun vanishes(f: Node, v: String, g: (Double) -> Double, a: Double): Double? {
        if (!a.isInfinite()) return null
        val far = (6..9).map { m -> g((if (a > 0) 1.0 else -1.0) * 0.7310585786300049 * 10.0.pow(m)) }
        if (far.any { !it.isFinite() || abs(it) > 1e-15 }) return null
        return if (holds(f, v, a, 0.0)) 0.0 else null
    }

    // The limit found on powers of two, checked at points between them: sin(pi/x) is 0 on every power of two and
    // nowhere near it in between. Points where rounding says nothing (too close to the point) don't count.
    private fun holds(f: Node, v: String, a: Double, limit: Double): Boolean {
        val tolerance = 1e-3 * max(1.0, abs(limit))
        val gaps = ArrayList<Double>()
        for (m in 2..8) {
            var worst = -1.0
            for (j in doubleArrayOf(0.7310585786300049, 0.6180339887498949, 0.8775825618903728)) {
                val t = j * 10.0.pow(-m)
                val xs = if (a.isInfinite()) listOf(if (a > 0) 1 / t else -1 / t) else listOf(a - t * max(1.0, abs(a)), a + t * max(1.0, abs(a)))
                for (x in xs) {
                    alive()
                    val (y, e) = runCatching { noisy(f, v, x, EPS * abs(x)) }.getOrNull() ?: continue
                    if (!y.isFinite() || e > tolerance / 1000) continue
                    worst = max(worst, abs(y - limit))
                }
            }
            if (worst >= 0) gaps += worst
        }
        return gaps.size >= 2 && gaps.last() <= tolerance && (gaps.last() <= gaps.first() || gaps.last() <= tolerance / 100)
    }

    // Extrapolated to the point from both sides, with how far it can be off; null if it doesn't settle.
    private fun settled(g: (Double) -> Double, a: Double): Pair<Double, Double>? {
        if (a.isInfinite()) {
            val (value, err) = towardsZero { t -> g(if (a > 0) 1 / t else -1 / t) } ?: return null
            return if (err <= 1e-8 * max(1.0, abs(value))) value to err else null
        }
        val s = max(1.0, abs(a))
        val (left, errLeft) = towardsZero { t -> g(a - t * s) } ?: return null
        val (right, errRight) = towardsZero { t -> g(a + t * s) } ?: return null
        val err = max(errLeft, errRight)
        if (err > 1e-8 * max(1.0, max(abs(left), abs(right)))) return null
        if (abs(left - right) > 64 * err + 1e-9 * max(1.0, abs(left))) throw Unsure("no limit")
        return (left + right) / 2 to max(err, abs(left - right) / 2)
    }

    // Neville's table on t = 2^-k (exact steps), seven points at a time; the estimate that agrees best with the two before.
    private fun towardsZero(g: (Double) -> Double): Pair<Double, Double>? {
        var row = DoubleArray(0)
        var last = Double.NaN
        var change = Double.NaN
        var best: Pair<Double, Double>? = null
        for (k in 3..40) {
            val y = g(Math.scalb(1.0, -k))
            if (!y.isFinite()) {
                row = DoubleArray(0)
                last = Double.NaN
                change = Double.NaN
                continue
            }
            // The same value twice: floating point says nothing more about the limit.
            if (row.isNotEmpty() && y == row[0]) break
            val next = DoubleArray(minOf(row.size + 1, 7))
            next[0] = y
            for (j in 1 until next.size) next[j] = next[j - 1] + (next[j - 1] - row[j - 1]) / (Math.scalb(1.0, j) - 1)
            row = next
            val estimate = row[row.size - 1]
            val err = max(abs(estimate - last), change)
            if (row.size == 7 && !err.isNaN() && (best == null || err < best.second)) best = estimate to err
            change = abs(estimate - last)
            last = estimate
        }
        return best
    }

    private fun trusted(value: Double, err: Double): Double {
        if (err <= 0.0 || value == 0.0) return value
        val digits = floor(log10(abs(value) / err)).toInt() + 1
        return if (digits >= 12) value else java.math.BigDecimal(value).round(java.math.MathContext(max(1, digits))).toDouble()
    }
}
