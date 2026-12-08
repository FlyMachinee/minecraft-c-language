package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.cfg;

import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.HighLevelFunction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.HighLevelInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.HighLevelTraits;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.ControlFlowGraph;

public final class HighLevelControlFlowGraphHelper {

    private HighLevelControlFlowGraphHelper() { }

    public static ControlFlowGraph<HighLevelInstruction> build(HighLevelFunction function) {
        return ControlFlowGraph.build(function.insts, HighLevelTraits.INSTANCE);
    }

    public static void flattenInto(HighLevelFunction function, ControlFlowGraph<HighLevelInstruction> cfg) {
        function.insts.clear();
        function.insts.addAll(cfg.flatten());
    }
}
