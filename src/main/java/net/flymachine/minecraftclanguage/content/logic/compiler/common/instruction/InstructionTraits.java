package net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction;

import java.util.Optional;

public interface InstructionTraits<I extends AbstractInstruction> {

    Optional<String> labelOf(I inst);

    Optional<String> targetOf(I inst);

    boolean isLabel(I inst);

    boolean isUnconditionalJump(I inst);

    boolean isConditionalJump(I inst);

    boolean isReturn(I inst);

    default boolean isTerminator(I inst) {
        return isUnconditionalJump(inst) || isConditionalJump(inst) || isReturn(inst);
    }

    I makeLabel(String label);
}
