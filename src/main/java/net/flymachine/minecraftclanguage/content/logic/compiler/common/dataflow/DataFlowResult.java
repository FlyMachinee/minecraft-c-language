package net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;

import java.util.BitSet;

public class DataFlowResult {
    private final BitSet[] in;
    private final BitSet[] out;

    public DataFlowResult(BitSet[] in, BitSet[] out) {
        this.in = in;
        this.out = out;
    }

    public DataFlowResult(DataFlowResult other) {
        this.in = other.in;
        this.out = other.out;
    }

    public BitSet in(BasicBlock<?> block) {
        return in[block.id()];
    }

    public BitSet in(int blockId) {
        return in[blockId];
    }

    public BitSet out(BasicBlock<?> block) {
        return out[block.id()];
    }

    public BitSet out(int blockId) {
        return out[blockId];
    }
}
