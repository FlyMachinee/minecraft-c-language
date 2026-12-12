package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Immediate;

import static net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister.ZERO;

public final class IntegerStrengthReduction {

    private IntegerStrengthReduction() { }

    static void run(HighLevelFunction function) {
        function.insts.replaceAll(IntegerStrengthReduction::reduce);
    }

    private static HighLevelInstruction reduce(HighLevelInstruction instruction) {
        if (instruction instanceof Binary binary && isIntegerWord(binary.asmType)) {
            return reduceBinary(binary);
        }
        if (instruction instanceof DivOrMod divOrMod && isIntegerWord(divOrMod.asmType)
            && divOrMod.rhs instanceof Immediate divisor) {
            return reduceDivOrMod(divOrMod, divisor.value());
        }
        return instruction;
    }

    private static HighLevelInstruction reduceBinary(Binary binary) {
        HighLevelOperand value = binary.lhs;
        HighLevelOperand constant = binary.rhs;
        if (binary.op != Binary.Operator.SUB && binary.lhs instanceof Immediate) {
            // 交换律，将常数放在右边
            value = binary.rhs;
            constant = binary.lhs;
        }
        if (!(constant instanceof Immediate imm)) {
            return binary;
        }

        AsmType type = binary.asmType;
        long bits = imm.value();

        if (binary.op != Binary.Operator.MUL) {
            // x + 0 -> x, x - 0 -> x
            return bits == 0 ? new Move(type, value, binary.dst) : binary;
        }

        if (bits == 0) {
            // x * 0 -> 0
            return new Move(type, ZERO, binary.dst);
        }
        if (bits == 1) {
            // x * 1 -> x
            return new Move(type, value, binary.dst);
        }
        if (Long.bitCount(bits) == 1) {
            // x * 2^n -> x << n
            int shiftAmount = Long.numberOfTrailingZeros(bits);
            return new BitwiseShift(true, type, false, value, new Immediate(shiftAmount), binary.dst);
        }

        // alsl.d 可计算 x + (x << n)，1 <= n <= 4
        if (bits == 3 || bits == 5 || bits == 9 || bits == 17) {
            AsmType t = type.equals(AsmType.DWORD) ? AsmType.DWORD : AsmType.WORD;
            return new AddLeftShift(t, value, value, Long.numberOfTrailingZeros(bits - 1), binary.dst);
        }
        return binary;
    }

    private static HighLevelInstruction reduceDivOrMod(DivOrMod instruction, long divisor) {
        AsmType type = instruction.asmType;
        if (divisor == 1) {
            // x / 1 -> x, x % 1 -> 0
            return new Move(type, instruction.isDiv ? instruction.lhs : ZERO, instruction.dst);
        }
        // 带符号除法向零截断，负数直接算术右移会得到不同结果
        if (!instruction.isUnsigned || Long.bitCount(divisor) != 1) {
            return instruction;
        }
        if (instruction.isDiv) {
            // x / 2^n -> x >> n
            int shiftAmount = Long.numberOfTrailingZeros(divisor);
            return new BitwiseShift(false, type, true, instruction.lhs, new Immediate(shiftAmount), instruction.dst);
        }
        // x % 2^n -> x & (2^n - 1)
        return new Bitwise(Bitwise.Operator.AND, type, instruction.lhs, new Immediate(divisor - 1), instruction.dst);
    }

    private static boolean isIntegerWord(AsmType type) {
        return type.equals(AsmType.WORD) || type.equals(AsmType.DWORD);
    }
}
