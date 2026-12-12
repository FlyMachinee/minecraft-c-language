package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;

import java.util.ArrayList;
import java.util.List;

public final class BranchInvertPeephole {

    private BranchInvertPeephole() { }

    static void run(HighLevelFunction function) {
        List<HighLevelInstruction> instructions = function.insts;
        List<HighLevelInstruction> result = new ArrayList<>(instructions.size());

        //   beq $r1, $r2, label1
        //   b label2
        // label1:
        // =>
        //   bne $r1, $r2, label2
        // label1:

        for (int i = 0; i < instructions.size(); i++) {
            HighLevelInstruction instruction = instructions.get(i);
            if (i + 2 < instructions.size()
                && instructions.get(i + 1) instanceof Branch jump
                && instructions.get(i + 2) instanceof Label nextLabel) {
                HighLevelInstruction inverted = invert(instruction, nextLabel.name, jump.target);
                if (inverted != null) {
                    result.add(inverted);
                    i++; // 跳过无条件分支，保留下一条标签
                    continue;
                }
            }
            result.add(instruction);
        }

        if (result.size() < instructions.size()) {
            function.insts = result;
        }
    }

    private static HighLevelInstruction invert(HighLevelInstruction instruction, String fallthrough, String target) {
        if (instruction instanceof BranchIfZero branch && fallthrough.equals(branch.target)) {
            return new BranchIfNotZero(branch.asmType, branch.cond, target);
        }
        if (instruction instanceof BranchIfNotZero branch && fallthrough.equals(branch.target)) {
            return new BranchIfZero(branch.asmType, branch.cond, target);
        }
        if (instruction instanceof BranchIfCCZero branch && fallthrough.equals(branch.target)) {
            return new BranchIfCCNotZero(branch.cc, target);
        }
        if (instruction instanceof BranchIfCCNotZero branch && fallthrough.equals(branch.target)) {
            return new BranchIfCCZero(branch.cc, target);
        }
        if (instruction instanceof BranchIfComparison branch && fallthrough.equals(branch.target)) {
            return new BranchIfComparison(branch.cond.negated(), branch.isUnsigned, branch.asmType,
                                          branch.lhs, branch.rhs, target);
        }
        return null;
    }
}
