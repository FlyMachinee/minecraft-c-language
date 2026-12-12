package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.AddLeftShift;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.Binary;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.BitwiseShift;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.HighLevelInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Immediate;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

public final class ShiftAddFusion {

    private ShiftAddFusion() { }

    static void run(ProcedureContext context) {
        List<HighLevelInstruction> instructions = context.func().insts;

        // 记录所有不能被移除的伪寄存器（取过地址的、静态的、在其他地方被使用过的）
        BitSet cannotRemove = (BitSet) context.addressTakenPseudos().clone();
        BitSet seenUses = new BitSet();
        BitSet seenDefs = new BitSet();
        BitSet uses = new BitSet();
        BitSet defs = new BitSet();
        for (HighLevelInstruction instruction : instructions) {
            uses.clear();
            defs.clear();
            context.collector().collect(instruction, uses, defs);
            recordRepeated(uses, seenUses, cannotRemove);
            recordRepeated(defs, seenDefs, cannotRemove);
        }

        List<HighLevelInstruction> result = new ArrayList<>(instructions.size());
        for (int i = 0; i < instructions.size(); i++) {
            HighLevelInstruction current = instructions.get(i);

            // 尝试将左移和加法融合为 AddLeftShift 指令
            if (current instanceof BitwiseShift shift && i + 1 < instructions.size()
                && instructions.get(i + 1) instanceof Binary add) {
                AddLeftShift fused = fuse(shift, add, context, cannotRemove);
                if (fused != null) {
                    result.add(fused);
                    i++;
                    continue;
                }
            }
            result.add(current);
        }

        if (result.size() != instructions.size()) {
            context.func().insts = result;
        }
    }

    private static void recordRepeated(BitSet operands, BitSet seen, BitSet repeated) {
        BitSet overlap = (BitSet) operands.clone();
        overlap.and(seen);
        repeated.or(overlap);
        seen.or(operands);
    }


    private static AddLeftShift fuse(BitwiseShift shift, Binary add, ProcedureContext context, BitSet cannotRemove) {
        // b = a << n
        // c = b + d
        // => c = (a << n) + d

        // 要求
        // 1. 移位操作必须是左移
        // 2. 移位量必须是立即数，且在 1 到 4 之间
        // 3. 二元操作必须是加法，且类型与移位操作相同
        // 4. 移位结果必须是伪寄存器，且不能被取地址、不能是静态的、不能在其他地方被使用的

        AsmType type = shift.asmType;
        if (!shift.isLeftShift
            || !(shift.rhs instanceof Immediate amount) || amount.value() < 1 || amount.value() > 4
            || add.op != Binary.Operator.ADD || add.asmType != type
            || !(shift.dst instanceof Pseudo temporary) || cannotRemove.get(context.interner().indexOf(temporary))
            || !(context.symbolTable().get(temporary.name()) instanceof BackendSymbolTable.ObjectEntry entry)
            || entry.isStatic()) {
            return null;
        }

        // 5. 移位结果必须是加法的一个操作数
        // 6. 加法的两个操作数必须是不同的
        boolean usedOnLeft = temporary.equals(add.lhs);
        boolean usedOnRight = temporary.equals(add.rhs);
        if (usedOnLeft == usedOnRight) {
            return null;
        }

        HighLevelOperand base = usedOnLeft ? add.rhs : add.lhs;
        return new AddLeftShift(type, base, shift.lhs, (int) amount.value(), add.dst);
    }
}
