package net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;

import java.util.List;

public record BasicBlock<I extends AbstractInstruction>(
    int id, List<Integer> successors, List<Integer> predecessors,
    List<I> instructions, List<String> labels) implements GraphNode<I> {

    @Override
    public NodeType type() {
        return NodeType.BASIC_BLOCK;
    }

    public I lastInstruction() {
        if (instructions.isEmpty()) {
            return null;
        }
        return instructions.get(instructions.size() - 1);
    }
}
