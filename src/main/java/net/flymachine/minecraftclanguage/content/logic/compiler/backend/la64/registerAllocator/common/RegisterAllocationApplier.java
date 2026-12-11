package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

public final class RegisterAllocationApplier {
    private RegisterAllocationApplier() { }

    public static void apply(HighLevelFunction function,
        Map<Pseudo, LA64Register> intAlloc, Map<Pseudo, LA64Register> floatAlloc) {

        Map<Pseudo, LA64Register> allocation = new HashMap<>(intAlloc);
        allocation.putAll(floatAlloc);
        var replacer = new PseudoReplacer(operand -> {
            LA64Register register = operand instanceof Pseudo pseudo ? allocation.get(pseudo) : null;
            return register != null ? (HighLevelOperand) register : operand;
        });
        function.insts.forEach(inst -> inst.accept(replacer));

        recordSavedRegisters(function, allocation.values().stream());
    }

    public static void rewriteCoalesced(HighLevelFunction function, Map<Pseudo, HighLevelOperand> replacement) {
        var replacer = new PseudoReplacer(
            operand -> operand instanceof Pseudo pseudo ? replacement.getOrDefault(pseudo, pseudo) : operand);

        var rewritten = new ArrayList<HighLevelInstruction>(function.insts.size());
        for (HighLevelInstruction inst : function.insts) {
            inst.accept(replacer);
            if (inst instanceof Move move && move.src.equals(move.dst)) {
                continue;
            }
            rewritten.add(inst);
        }
        function.insts = rewritten;

        // p.s. 这段代码好丑，以后再说吧
        recordSavedRegisters(function, replacement.values().stream()
                                                  .filter(LA64Register.class::isInstance)
                                                  .map(LA64Register.class::cast));
    }

    private static void recordSavedRegisters(HighLevelFunction function, Stream<LA64Register> registers) {
        registers.filter(LA64Register::isStatic)
                 .distinct()
                 .sorted(Comparator.comparing(LA64Register::getType).thenComparingInt(LA64Register::getNumber))
                 .filter(reg -> !function.savedRegisters.contains(reg))
                 .forEach(function.savedRegisters::add);
    }

    private record PseudoReplacer(UnaryOperator<HighLevelOperand> replace) implements HighLevelVisitor<Void> {
        private HighLevelOperand replaceOperand(HighLevelOperand operand) {
            return replace.apply(operand);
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
