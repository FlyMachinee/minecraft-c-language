package net.flymachine.minecraftclanguage.content.logic.compiler.optimizer.algorithm.liveness;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction.TacInstruction;

import java.util.BitSet;

/**
 * 活跃变量分析的结果，按块 ID 索引
 */
public final class LivenessResult {
    private final BitSet[] in;
    private final BitSet[] out;

    public LivenessResult(BitSet[] in, BitSet[] out) {
        this.in = in;
        this.out = out;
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
}
