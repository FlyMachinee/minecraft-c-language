package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.CallingConvention;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.Placement;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.Signature;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.abi.lp64d.callConv.Slot;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.FloatingPointRegister;
import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.GeneralPurposeRegister;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.*;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;

import java.util.BitSet;

public final class UseDefCollector implements HighLevelVisitor<Void> {
    private final OperandInterner interner;
    private BitSet useSet;
    private BitSet defSet;

    public UseDefCollector(OperandInterner interner) {
        this.interner = interner;
    }

    public void collect(HighLevelInstruction inst, BitSet useSet, BitSet defSet) {
        this.useSet = useSet;
        this.defSet = defSet;
        inst.accept(this);
    }

    private void use(HighLevelOperand operand) {
        if (operand instanceof Pseudo pseudo) {
            useSet.set(interner.intern(pseudo));
        } else if (operand instanceof GeneralPurposeRegister gpr) {
            useSet.set(interner.intern(gpr));
        } else if (operand instanceof FloatingPointRegister fpr) {
            useSet.set(interner.intern(fpr));
        }
    }

    private void def(HighLevelOperand operand) {
        if (operand instanceof Pseudo pseudo) {
            defSet.set(interner.intern(pseudo));
        } else if (operand instanceof GeneralPurposeRegister gpr) {
            defSet.set(interner.intern(gpr));
        } else if (operand instanceof FloatingPointRegister fpr) {
            defSet.set(interner.intern(fpr));
        }
    }

    private void usePlacement(Placement placement) {
        if (placement instanceof Placement.InSlots inSlots) {
            for (Slot slot : inSlots.slots()) {
                useSlot(slot);
            }
        } else if (placement instanceof Placement.ByReference byRef) {
            useSlot(byRef.pointerSlot());
        }
    }

    private void useSlot(Slot slot) {
        if (slot instanceof Slot.GAR gar) {
            useSet.set(interner.intern(CallingConvention.GAR_REGS[gar.index()]));
        } else if (slot instanceof Slot.FAR far) {
            useSet.set(interner.intern(CallingConvention.FAR_REGS[far.index()]));
        }
    }

    private void useArguments(Signature signature) {
        if (signature.ret() instanceof Placement.ByReference byRef) {
            usePlacement(byRef);
        }
        for (Placement param : signature.params()) {
            usePlacement(param);
        }
    }

    private void defCallerSavedRegisters() {
        RegisterAllowance.TEMPORARY_GPR.forEach(this::def);
        RegisterAllowance.TEMPORARY_FPR.forEach(this::def);
        RegisterAllowance.ARGUMENT_GPR.forEach(this::def);
        RegisterAllowance.ARGUMENT_FPR.forEach(this::def);
    }

    @Override
    public Void visit(Move inst) {
        use(inst.src);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(Ret inst) {
        return null;
    }

    @Override
    public Void visit(Binary inst) {
        use(inst.lhs);
        use(inst.rhs);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(AddSi12 inst) {
        use(inst.src);
        def(inst.dst);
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
        use(inst.cond);
        return null;
    }

    @Override
    public Void visit(BranchIfNotZero inst) {
        use(inst.cond);
        return null;
    }

    @Override
    public Void visit(BranchIfComparison inst) {
        use(inst.lhs);
        use(inst.rhs);
        return null;
    }

    @Override
    public Void visit(Call inst) {
        useArguments(inst.signature);
        defCallerSavedRegisters();
        return null;
    }

    @Override
    public Void visit(Compare inst) {
        use(inst.lhs);
        use(inst.rhs);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(DivOrMod inst) {
        use(inst.lhs);
        use(inst.rhs);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(BitwiseShift inst) {
        use(inst.lhs);
        use(inst.rhs);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(Bitwise inst) {
        use(inst.lhs);
        use(inst.rhs);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(ZeroExtend inst) {
        use(inst.src);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(SignExtend inst) {
        use(inst.src);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(DoubleFromInt inst) {
        use(inst.src);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(DoubleToIntRoundZero inst) {
        use(inst.src);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(CompareDouble inst) {
        use(inst.lhs);
        use(inst.rhs);
        return null;
    }

    @Override
    public Void visit(GetCC inst) {
        def(inst.dst);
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
        use(inst.src);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(LoadAddress inst) {
        // 取地址不会读取对象当前存放的值
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(Load inst) {
        use(inst.ptr);
        use(inst.offset);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(Store inst) {
        use(inst.src);
        use(inst.ptr);
        use(inst.offset);
        return null;
    }

    @Override
    public Void visit(AddLeftShift inst) {
        use(inst.base);
        use(inst.index);
        def(inst.dst);
        return null;
    }

    @Override
    public Void visit(CallIndirect inst) {
        use(inst.funcPtr);
        useArguments(inst.signature);
        defCallerSavedRegisters();
        return null;
    }

    @Override
    public Void visit(CopyByteArray inst) {
        return null;
    }
}
