package net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg;

import java.util.Optional;

public interface ControlFlowGraphAdapter<I extends AbstractInstruction> {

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
