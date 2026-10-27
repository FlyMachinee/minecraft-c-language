package net.flymachine.minecraftclanguage.content.logic.compiler.optimizer.algorithm.simple;

import it.unimi.dsi.fastutil.ints.IntArraySet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.ControlFlowGraph;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.GraphNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.ir.instruction.TacInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.optimizer.algorithm.common.FunctionContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayDeque;
import java.util.Queue;

public final class UnreachableBlockElimination implements SimpleTraversalPass {

    @Override
    public boolean runOn(FunctionContext ctx) {
        ControlFlowGraph<TacInstruction> cfg = ctx.cfg();
        IntSet allBlocks = new IntArraySet();
        for (BasicBlock<TacInstruction> block : cfg.blocks()) {
            allBlocks.add(block.id());
        }

        IntSet reachableNodes = bfs(cfg);

        allBlocks.removeAll(reachableNodes);
        if (!allBlocks.isEmpty()) {
            for (int unreachableId : allBlocks) {
                cfg.deleteNode(unreachableId);
            }
            return true;
        } else {
            return false;
        }
    }

    private static @NotNull IntSet bfs(ControlFlowGraph<TacInstruction> cfg) {
        IntSet reachableNodes = new IntArraySet();
        Queue<Integer> queue = new ArrayDeque<>();
        queue.add(cfg.entry().id());
        reachableNodes.add(cfg.entry().id());
        while (!queue.isEmpty()) {
            int currentId = queue.poll();
            GraphNode<TacInstruction> currentNode = cfg.requireNode(currentId);
            for (int successorId : currentNode.successors()) {
                if (reachableNodes.add(successorId)) {
                    queue.add(successorId);
                }
            }
        }
        return reachableNodes;
    }
}
