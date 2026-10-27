package net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;

import java.util.List;

public interface GraphNode<I extends AbstractInstruction> {
    enum NodeType {
        ENTRY, EXIT, BASIC_BLOCK
    }

    int id();

    NodeType type();

    List<Integer> predecessors();

    List<Integer> successors();

    List<String> labels();

    List<I> instructions();

    default boolean isEntry() {
        return type() == NodeType.ENTRY;
    }

    default boolean isExit() {
        return type() == NodeType.EXIT;
    }
}
