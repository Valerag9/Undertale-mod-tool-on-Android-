package com.example.modlib

/**
 * Decodes GameMaker VM bytecode (v14-v17+) into UndertaleModTool-style assembly
 * and reconstructs readable high-level GML via stack simulation.
 */
data class DisassembledInstruction(
    val offset: Int,
    val opcode: Int,
    val mnemonic: String,
    val operands: String,
    val branchTarget: Int? = null,
    val kind: InstructionKind = InstructionKind.OTHER,
    val resolvedName: String? = null,
    val immediateText: String? = null,
    val argCount: Int = 0
)

enum class InstructionKind {
    PUSH_CONST, PUSH_VAR, POP_VAR, POPZ, ARITHMETIC, UNARY, COMPARE,
    BRANCH, BRANCH_TRUE, BRANCH_FALSE, CALL, RET, EXIT, DUP, CONV, ENV, OTHER
}

object GmlDisassembler {

    private fun dataTypeShort(t: Int): String = when (t and 0x0F) {
        0 -> "d" // Double
        1 -> "f" // Float
        2 -> "i" // Int32
        3 -> "l" // Int64
        4 -> "b" // Boolean
        5 -> "v" // Variable
        6 -> "s" // String
        15 -> "e" // Int16 immediate
        else -> "?"
    }

    private fun comparisonSymbol(cmp: Int): String = when (cmp) {
        1 -> "<"
        2 -> "<="
        3 -> "=="
        4 -> "!="
        5 -> ">="
        6 -> ">"
        else -> "=="
    }

    private fun comparisonCode(cmp: Int): String = when (cmp) {
        1 -> "LT"
        2 -> "LTE"
        3 -> "EQ"
        4 -> "NEQ"
        5 -> "GTE"
        6 -> "GT"
        else -> "CMP$cmp"
    }

    private fun instanceScope(rawShort: Int): String = when (rawShort.toShort().toInt()) {
        -1 -> "self"
        -2 -> "other"
        -3 -> "all"
        -4 -> "noone"
        -5 -> "global"
        -6 -> "builtin"
        -7 -> "local"
        -9 -> "stacktop"
        -15 -> "arg"
        -16 -> "static"
        else -> if (rawShort in 0..32767) "obj_$rawShort" else "self"
    }

    private fun resolveVarName(varRef: Int, scopeRaw: Int, data: UndertaleData): String {
        val varIdx = varRef and 0x00FFFFFF
        val baseName = data.variables.getOrNull(varIdx)?.name ?: "var_$varIdx"
        val scope = instanceScope(scopeRaw)
        return when (scope) {
            "self", "local", "builtin" -> baseName
            else -> "$scope.$baseName"
        }
    }

    private fun resolveFuncName(funcRef: Int, data: UndertaleData): String {
        val idx = funcRef and 0x00FFFFFF
        return data.functions.getOrNull(idx)?.name ?: "func_$idx"
    }

    private fun resolveStringLiteral(strRef: Int, data: UndertaleData): String {
        val raw = data.strings.getOrNull(strRef)?.value
            ?: return "\"str#$strRef\""
        val escaped = raw
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "")
        return "\"$escaped\""
    }

    fun disassemble(code: GmCode, data: UndertaleData): List<DisassembledInstruction> {
        val reader = BinaryReader(code.bytecode)
        val result = mutableListOf<DisassembledInstruction>()
        val maxInstructions = 8000

        while (reader.hasRemaining(4) && result.size < maxInstructions) {
            val offset = reader.position
            val word = reader.readInt()
            val opcode = (word ushr 24) and 0xFF
            val type2 = (word ushr 20) and 0x0F
            val type1 = (word ushr 16) and 0x0F
            val extra = word and 0xFFFF
            val extraSigned = extra.toShort().toInt()
            val t1 = dataTypeShort(type1)
            val t2 = dataTypeShort(type2)

            val instr = when (opcode) {
                0x07 -> DisassembledInstruction(offset, opcode, "conv.$t1.$t2", "", kind = InstructionKind.CONV)
                0x08 -> DisassembledInstruction(offset, opcode, "mul.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "*")
                0x09 -> DisassembledInstruction(offset, opcode, "div.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "/")
                0x0A -> DisassembledInstruction(offset, opcode, "rem.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "div")
                0x0B -> DisassembledInstruction(offset, opcode, "mod.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "%")
                0x0C -> DisassembledInstruction(offset, opcode, "add.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "+")
                0x0D -> DisassembledInstruction(offset, opcode, "sub.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "-")
                0x0E -> DisassembledInstruction(offset, opcode, "and.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "&")
                0x0F -> DisassembledInstruction(offset, opcode, "or.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "|")
                0x10 -> DisassembledInstruction(offset, opcode, "xor.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "^")
                0x11 -> DisassembledInstruction(offset, opcode, "neg.$t1", "", kind = InstructionKind.UNARY, resolvedName = "-")
                0x12 -> DisassembledInstruction(offset, opcode, "not.$t1", "", kind = InstructionKind.UNARY, resolvedName = "!")
                0x13 -> DisassembledInstruction(offset, opcode, "shl.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = "<<")
                0x14 -> DisassembledInstruction(offset, opcode, "shr.$t2.$t1", "", kind = InstructionKind.ARITHMETIC, resolvedName = ">>")
                0x15 -> {
                    val cmpKind = (extra ushr 8) and 0xFF
                    DisassembledInstruction(
                        offset, opcode, "cmp.$t1.$t2", comparisonCode(cmpKind),
                        kind = InstructionKind.COMPARE, resolvedName = comparisonSymbol(cmpKind)
                    )
                }
                0x45 -> {
                    val varRef = if (reader.hasRemaining(4)) reader.readInt() else 0
                    val varName = resolveVarName(varRef, extra, data)
                    DisassembledInstruction(
                        offset, opcode, "pop.$t1.$t2", varName,
                        kind = InstructionKind.POP_VAR, resolvedName = varName
                    )
                }
                0x84 -> {
                    DisassembledInstruction(
                        offset, opcode, "pushi.$t1", extraSigned.toString(),
                        kind = InstructionKind.PUSH_CONST, immediateText = extraSigned.toString()
                    )
                }
                0x86 -> DisassembledInstruction(offset, opcode, "dup.$t1", extra.toString(), kind = InstructionKind.DUP)
                0x9C -> DisassembledInstruction(offset, opcode, "ret.$t1", "", kind = InstructionKind.RET)
                0x9D -> DisassembledInstruction(offset, opcode, "exit.$t1", "", kind = InstructionKind.EXIT)
                0x9E -> DisassembledInstruction(offset, opcode, "popz.$t1", "", kind = InstructionKind.POPZ)
                0xB6, 0xB7, 0xB8, 0xBA, 0xBB -> {
                    val jumpWords = signExtend23(word and 0x007FFFFF)
                    val target = (offset + jumpWords * 4).coerceAtLeast(0)
                    val mnem = when (opcode) {
                        0xB6 -> "b"
                        0xB7 -> "bt"
                        0xB8 -> "bf"
                        0xBA -> "pushenv"
                        else -> "popenv"
                    }
                    val kind = when (opcode) {
                        0xB6 -> InstructionKind.BRANCH
                        0xB7 -> InstructionKind.BRANCH_TRUE
                        0xB8 -> InstructionKind.BRANCH_FALSE
                        else -> InstructionKind.ENV
                    }
                    DisassembledInstruction(
                        offset, opcode, mnem, String.format("[%05d]", target),
                        branchTarget = target, kind = kind
                    )
                }
                0xC0, 0xC1, 0xC2, 0xC3 -> {
                    val mnemPrefix = when (opcode) {
                        0xC1 -> "pushloc"
                        0xC2 -> "pushglb"
                        0xC3 -> "pushbltn"
                        else -> "push"
                    }
                    when (type1) {
                        0 -> { // double (8 bytes)
                            val v = if (reader.hasRemaining(8)) reader.readDouble() else 0.0
                            DisassembledInstruction(offset, opcode, "$mnemPrefix.d", v.toString(), kind = InstructionKind.PUSH_CONST, immediateText = v.toString())
                        }
                        1 -> { // float (4 bytes)
                            val v = if (reader.hasRemaining(4)) reader.readFloat() else 0f
                            DisassembledInstruction(offset, opcode, "$mnemPrefix.f", v.toString(), kind = InstructionKind.PUSH_CONST, immediateText = v.toString())
                        }
                        2 -> { // int32 (4 bytes)
                            val v = if (reader.hasRemaining(4)) reader.readInt() else 0
                            DisassembledInstruction(offset, opcode, "$mnemPrefix.i", v.toString(), kind = InstructionKind.PUSH_CONST, immediateText = v.toString())
                        }
                        3 -> { // int64 (8 bytes)
                            val v = if (reader.hasRemaining(8)) reader.readLong() else 0L
                            DisassembledInstruction(offset, opcode, "$mnemPrefix.l", v.toString(), kind = InstructionKind.PUSH_CONST, immediateText = v.toString())
                        }
                        4 -> { // bool (4 bytes)
                            val v = if (reader.hasRemaining(4)) reader.readInt() != 0 else false
                            DisassembledInstruction(offset, opcode, "$mnemPrefix.b", v.toString(), kind = InstructionKind.PUSH_CONST, immediateText = v.toString())
                        }
                        6 -> { // string index (4 bytes)
                            val sIdx = if (reader.hasRemaining(4)) reader.readInt() else 0
                            val lit = resolveStringLiteral(sIdx, data)
                            DisassembledInstruction(offset, opcode, "$mnemPrefix.s", lit, kind = InstructionKind.PUSH_CONST, immediateText = lit)
                        }
                        15 -> { // int16 immediate
                            DisassembledInstruction(offset, opcode, "$mnemPrefix.e", extraSigned.toString(), kind = InstructionKind.PUSH_CONST, immediateText = extraSigned.toString())
                        }
                        else -> { // variable reference (4 bytes)
                            val vRef = if (reader.hasRemaining(4)) reader.readInt() else 0
                            val scope = when (opcode) {
                                0xC1 -> -7
                                0xC2 -> -5
                                0xC3 -> -6
                                else -> extra
                            }
                            val vName = resolveVarName(vRef, scope, data)
                            DisassembledInstruction(offset, opcode, "$mnemPrefix.v", vName, kind = InstructionKind.PUSH_VAR, resolvedName = vName)
                        }
                    }
                }
                0xD9, 0xDA -> {
                    val fRef = if (reader.hasRemaining(4)) reader.readInt() else 0
                    val fName = resolveFuncName(fRef, data)
                    DisassembledInstruction(
                        offset, opcode, "call.$t1", "$fName(argc=$extra)",
                        kind = InstructionKind.CALL, resolvedName = fName, argCount = extra
                    )
                }
                0xFF -> DisassembledInstruction(offset, opcode, "break.$t1", extraSigned.toString())
                else -> DisassembledInstruction(
                    offset, opcode, String.format("op_%02X.%s", opcode, t1),
                    String.format("0x%04X", extra)
                )
            }
            result.add(instr)
        }
        return result
    }

    fun formatAssembly(instructions: List<DisassembledInstruction>): String {
        if (instructions.isEmpty()) return "; <пустой блок байт-кода>"
        val jumpTargets = instructions.mapNotNull { it.branchTarget }.toSet()
        val sb = StringBuilder()
        for (ins in instructions) {
            if (ins.offset in jumpTargets) {
                sb.append(String.format("\n:[%05d]\n", ins.offset))
            }
            sb.append(String.format("%05d: %-13s %s\n", ins.offset, ins.mnemonic, ins.operands).trimEnd())
            sb.append('\n')
        }
        return sb.toString().trim()
    }

    fun decompileToGml(code: GmCode, data: UndertaleData): String {
        val instructions = disassemble(code, data)
        if (instructions.isEmpty()) return "// Пустой блок кода: ${code.name}"

        val stack = ArrayDeque<String>()
        val lines = mutableListOf<String>()
        lines.add("// ${code.name} (${code.length} байт, locals=${code.localsCount}, args=${code.argsCount})")
        val jumpTargets = instructions.mapNotNull { it.branchTarget }.toSet()

        // Track simple structured if-blocks when bf jumps forward
        val openIfEnds = mutableListOf<Int>()

        fun indent(): String = "    ".repeat(openIfEnds.size)

        for (ins in instructions) {
            while (openIfEnds.isNotEmpty() && ins.offset >= openIfEnds.last()) {
                openIfEnds.removeAt(openIfEnds.lastIndex)
                lines.add("${indent()}}")
            }
            if (ins.offset in jumpTargets && openIfEnds.none { it == ins.offset }) {
                lines.add("// label_${ins.offset}:")
            }

            when (ins.kind) {
                InstructionKind.PUSH_CONST -> stack.addLast(ins.immediateText ?: "0")
                InstructionKind.PUSH_VAR -> stack.addLast(ins.resolvedName ?: "unknown_var")
                InstructionKind.CONV -> { /* no-op in GML */ }
                InstructionKind.DUP -> {
                    val top = stack.lastOrNull() ?: "undefined"
                    stack.addLast(top)
                }
                InstructionKind.UNARY -> {
                    val v = stack.removeLastOrNull() ?: "0"
                    val op = ins.resolvedName ?: "!"
                    stack.addLast("$op($v)")
                }
                InstructionKind.ARITHMETIC, InstructionKind.COMPARE -> {
                    val right = stack.removeLastOrNull() ?: "0"
                    val left = stack.removeLastOrNull() ?: "0"
                    val op = ins.resolvedName ?: "+"
                    stack.addLast("($left $op $right)")
                }
                InstructionKind.POP_VAR -> {
                    val value = stripOuterParens(stack.removeLastOrNull() ?: "undefined")
                    val target = ins.resolvedName ?: "var_0"
                    lines.add("${indent()}$target = $value;")
                }
                InstructionKind.CALL -> {
                    val args = MutableList(ins.argCount) {
                        stripOuterParens(stack.removeLastOrNull() ?: "0")
                    }.reversed()
                    val fn = ins.resolvedName ?: "unknown_func"
                    stack.addLast("$fn(${args.joinToString(", ")})")
                }
                InstructionKind.POPZ -> {
                    val expr = stack.removeLastOrNull()
                    if (expr != null) {
                        lines.add("${indent()}${stripOuterParens(expr)};")
                    }
                }
                InstructionKind.BRANCH_FALSE -> {
                    val cond = stripOuterParens(stack.removeLastOrNull() ?: "false")
                    val target = ins.branchTarget
                    if (target != null && target > ins.offset) {
                        lines.add("${indent()}if ($cond) {")
                        openIfEnds.add(target)
                    } else {
                        lines.add("${indent()}if (!($cond)) goto label_${target ?: 0};")
                    }
                }
                InstructionKind.BRANCH_TRUE -> {
                    val cond = stripOuterParens(stack.removeLastOrNull() ?: "true")
                    lines.add("${indent()}if ($cond) goto label_${ins.branchTarget ?: 0};")
                }
                InstructionKind.BRANCH -> {
                    lines.add("${indent()}goto label_${ins.branchTarget ?: 0};")
                }
                InstructionKind.RET -> {
                    val value = stripOuterParens(stack.removeLastOrNull() ?: "0")
                    lines.add("${indent()}return $value;")
                }
                InstructionKind.EXIT -> {
                    if (ins.offset < (instructions.lastOrNull()?.offset ?: 0)) {
                        lines.add("${indent()}exit;")
                    }
                }
                InstructionKind.ENV -> {
                    lines.add("${indent()}// ${ins.mnemonic} ${ins.operands}")
                }
                InstructionKind.OTHER -> {
                    lines.add("${indent()}// ${ins.mnemonic} ${ins.operands}")
                }
            }
        }
        while (openIfEnds.isNotEmpty()) {
            openIfEnds.removeAt(openIfEnds.lastIndex)
            lines.add("${indent()}}")
        }
        return lines.joinToString("\n")
    }

    private fun signExtend23(raw: Int): Int {
        // Handle 16-bit or 23-bit signed jump offsets cleanly
        return if ((raw and 0x00400000) != 0) {
            raw or -0x00800000
        } else {
            raw
        }
    }

    private fun stripOuterParens(expr: String): String {
        if (expr.length >= 2 && expr.startsWith("(") && expr.endsWith(")")) {
            var depth = 0
            for (i in 0 until expr.length - 1) {
                when (expr[i]) {
                    '(' -> depth++
                    ')' -> depth--
                }
                if (depth == 0) return expr
            }
            return expr.substring(1, expr.length - 1)
        }
        return expr
    }
}
