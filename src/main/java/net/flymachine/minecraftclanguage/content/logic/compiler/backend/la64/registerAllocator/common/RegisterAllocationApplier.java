package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

public final class RegisterAllocationApplier {
    private RegisterAllocationApplier() { }

    public static void apply(HighLevelFunction function,
        Map<Pseudo, LA64Register> intAlloc, Map<Pseudo, LA64Register> floatAlloc) {

        Map<Pseudo, LA64Register> allocation = new HashMap<>(intAlloc);
        allocation.putAll(floatAlloc);
        PseudoReplacer.replace(function, allocation);

        allocation.values().stream()
                  .filter(LA64Register::isStatic)
                  .distinct()
                  .sorted(Comparator.comparing(LA64Register::getType).thenComparingInt(LA64Register::getNumber))
                  .filter(reg -> !function.savedRegisters.contains(reg))
                  .forEach(function.savedRegisters::add);
    }

    private record PseudoReplacer(Map<Pseudo, LA64Register> allocation)
        implements HighLevelVisitor<Void> {

        public static void replace(HighLevelFunction func, Map<Pseudo, LA64Register> allocation) {
            PseudoReplacer replacer = new PseudoReplacer(allocation);
            replacer.replaceInner(func);
        }

        private void replaceInner(HighLevelFunction func) {
            for (HighLevelInstruction inst : func.insts) {
                inst.accept(this);
            }
        }

        private HighLevelOperand replaceOperand(HighLevelOperand operand) {
            if (operand instanceof Pseudo pseudo) {
                LA64Register assigned = allocation.get(pseudo);
                if (assigned != null) {
                    return (HighLevelOperand) assigned;
                }
            }
            return operand;
        }

        @Override
        public Void visit(Move inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Ret inst) {
            return null;
        }

        @Override
        public Void visit(Binary inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(AddSi12 inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Label inst) {
            return null;
        }

        @Override
        public Void visit(Branch inst) {
            return null;
        }

        @Override
        public Void visit(BranchIfZero inst) {
            inst.cond = replaceOperand(inst.cond);
            return null;
        }

        @Override
        public Void visit(BranchIfNotZero inst) {
            inst.cond = replaceOperand(inst.cond);
            return null;
        }

        @Override
        public Void visit(BranchIfComparison inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            return null;
        }

        @Override
        public Void visit(Call inst) {
            return null;
        }

        @Override
        public Void visit(Compare inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(DivOrMod inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(BitwiseShift inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Bitwise inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(ZeroExtend inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(SignExtend inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(DoubleFromInt inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(DoubleToIntRoundZero inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(CompareDouble inst) {
            inst.lhs = replaceOperand(inst.lhs);
            inst.rhs = replaceOperand(inst.rhs);
            return null;
        }

        @Override
        public Void visit(GetCC inst) {
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(BranchIfCCZero inst) {
            return null;
        }

        @Override
        public Void visit(BranchIfCCNotZero inst) {
            return null;
        }

        @Override
        public Void visit(DoubleNegate inst) {
            inst.src = replaceOperand(inst.src);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(LoadAddress inst) {
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Load inst) {
            inst.ptr = replaceOperand(inst.ptr);
            inst.offset = replaceOperand(inst.offset);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(Store inst) {
            inst.ptr = replaceOperand(inst.ptr);
            inst.offset = replaceOperand(inst.offset);
            inst.src = replaceOperand(inst.src);
            return null;
        }

        @Override
        public Void visit(AddLeftShift inst) {
            inst.base = replaceOperand(inst.base);
            inst.index = replaceOperand(inst.index);
            inst.dst = replaceOperand(inst.dst);
            return null;
        }

        @Override
        public Void visit(CallIndirect inst) {
            inst.funcPtr = replaceOperand(inst.funcPtr);
            return null;
        }

        @Override
        public Void visit(CopyByteArray inst) {
            return null;
        }
    }
}
