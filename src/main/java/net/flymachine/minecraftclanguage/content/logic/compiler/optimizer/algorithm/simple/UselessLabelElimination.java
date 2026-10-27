package net.flymachine.minecraftclanguage.content.logic.compiler.optimizer.algorithm.simple;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.ControlFlowGraph;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction.TacInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction.TacTraits;
import net.flymachine.minecraftclanguage.content.logic.compiler.optimizer.algorithm.common.FunctionContext;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public final class UselessLabelElimination implements SimpleTraversalPass {

    @Override
    public boolean runOn(FunctionContext ctx) {
        ControlFlowGraph<TacInstruction> cfg = ctx.cfg();
        Set<String> labels = new HashSet<>(cfg.labelToIdMap().keySet());

        for (BasicBlock<TacInstruction> block : cfg.blocks()) {
            Optional<String> targetOpt = TacTraits.INSTANCE.targetOf(block.lastInstruction());
            targetOpt.ifPresent(labels::remove);
        }

        if (!labels.isEmpty()) {
            for (String label : labels) {
                cfg.removeLabel(label);
            }
            return true;
        }

        return false;
    }
}
