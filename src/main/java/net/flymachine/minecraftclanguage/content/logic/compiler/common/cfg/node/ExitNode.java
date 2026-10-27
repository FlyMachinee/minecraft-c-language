package net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;

import java.util.List;

public record ExitNode<I extends AbstractInstruction>(List<Integer> predecessors) implements GraphNode<I> {

    @Override
    public int id() {
        return 1;
    }

    @Override
    public NodeType type() {
        return NodeType.EXIT;
    }

    @Override
    public List<Integer> successors() {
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
