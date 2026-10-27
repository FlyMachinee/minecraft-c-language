package net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow;

import java.util.BitSet;

public record DataFlowResult(BitSet[] befores, BitSet[] afters) { }
