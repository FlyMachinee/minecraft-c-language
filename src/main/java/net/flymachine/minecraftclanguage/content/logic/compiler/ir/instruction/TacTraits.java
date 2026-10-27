package net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.InstructionTraits;

import java.util.Optional;

public final class TacTraits implements InstructionTraits<TacInstruction> {

    public static final TacTraits INSTANCE = new TacTraits();

    private TacTraits() { }

    @Override
    public Optional<String> labelOf(TacInstruction inst) {
        return inst instanceof TacLabel label ? Optional.of(label.name) : Optional.empty();
    }

    @Override
    public Optional<String> targetOf(TacInstruction inst) {
        if (inst instanceof TacJump jump) {
            return Optional.of(jump.target);
        } else if (inst instanceof TacJumpIfZero jumpIfZero) {
            return Optional.of(jumpIfZero.target);
        } else if (inst instanceof TacJumpIfNotZero jumpIfNotZero) {
            return Optional.of(jumpIfNotZero.target);
        } else if (inst instanceof TacJumpIfComparison jumpIfComparison) {
            return Optional.of(jumpIfComparison.target);
        }
        return Optional.empty();
    }

    @Override
    public boolean isLabel(TacInstruction inst) {
        return inst instanceof TacLabel;
    }

    @Override
    public boolean isUnconditionalJump(TacInstruction inst) {
        return inst instanceof TacJump;
    }

    @Override
    public boolean isConditionalJump(TacInstruction inst) {
        return inst instanceof TacJumpIfZero ||
               inst instanceof TacJumpIfNotZero ||
               inst instanceof TacJumpIfComparison;
    }

    @Override
    public boolean isReturn(TacInstruction inst) {
        return inst instanceof TacReturn;
    }

    @Override
    public TacLabel makeLabel(String label) {
        return new TacLabel(label);
    }
}
