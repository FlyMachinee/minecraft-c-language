package net.flymachine.minecraftclanguage.content.logic.compiler.optimizer.algorithm.reachingCopies;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction.TacInstruction;

import java.util.BitSet;

public final class ReachingCopiesResult {

    private final BitSet[] in;
    private final BitSet[] out;
    private final CopyInterner interner;

    public ReachingCopiesResult(BitSet[] in, BitSet[] out, CopyInterner interner) {
        this.in = in;
        this.out = out;
        this.interner = interner;
    }

    public BitSet in(BasicBlock<TacInstruction> block) {
        return in[block.id()];
    }

    public BitSet in(int blockId) {
        return in[blockId];
    }

    public BitSet out(BasicBlock<TacInstruction> block) {
        return out[block.id()];
    }

    public BitSet out(int blockId) {
        return out[blockId];
    }

    public CopyInterner interner() {
        return interner;
    }
}
