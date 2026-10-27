package net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;

import java.util.List;

public record EntryNode<I extends AbstractInstruction>(List<Integer> successors) implements GraphNode<I> {

    @Override
    public int id() {
        return 0;
    }

    @Override
    public NodeType type() {
        return NodeType.ENTRY;
    }

    @Override
    public List<Integer> predecessors() {
        return List.of();
    }

    @Override
    public List<String> labels() {
        return List.of();
    }

    @Override
    public List<I> instructions() {
        return List.of();
    }
}
