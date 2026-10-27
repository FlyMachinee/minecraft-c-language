package net.flymachine.minecraftclanguage.content.logic.compiler.optimizer.cfg;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.ControlFlowGraph;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction.TacInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction.TacTraits;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.topLevel.TacFunction;

public final class TacControlFlowGraphUtil {

    private TacControlFlowGraphUtil() { }

    public static ControlFlowGraph<TacInstruction> build(TacFunction function) {
        return ControlFlowGraph.build(function.insts, TacTraits.INSTANCE);
    }

    public static void flattenInto(TacFunction function, ControlFlowGraph<TacInstruction> cfg) {
        function.insts.clear();
        function.insts.addAll(cfg.flatten());
    }
}
