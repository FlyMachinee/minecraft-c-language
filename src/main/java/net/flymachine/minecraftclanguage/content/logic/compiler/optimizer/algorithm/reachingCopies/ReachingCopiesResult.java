package net.flymachine.minecraftclanguage.content.logic.compiler.optimizer.algorithm.reachingCopies;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow.DataFlowResult;

public final class ReachingCopiesResult extends DataFlowResult {
    private final CopyInterner interner;

    public ReachingCopiesResult(DataFlowResult result, CopyInterner interner) {
        super(result);
        this.interner = interner;
    }

    public CopyInterner interner() {
        return interner;
    }
}
