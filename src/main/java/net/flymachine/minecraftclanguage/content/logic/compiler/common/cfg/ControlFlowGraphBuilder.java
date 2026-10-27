package net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.EntryNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.ExitNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.GraphNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.InstructionTraits;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ControlFlowGraphBuilder<I extends AbstractInstruction> {
    private final List<I> body;
    private final InstructionTraits<I> adapter;
    private final Map<String, Integer> labelToId = new HashMap<>();
    private int nextId = 2;

    public ControlFlowGraphBuilder(List<I> body, InstructionTraits<I> adapter) {
        this.body = body;
        this.adapter = adapter;
    }

    public ControlFlowGraph<I> build() {
        List<BasicBlock<I>> blocks = partition(body);
        if (blocks.isEmpty()) {
            throw new IllegalStateException("Function body has no basic blocks");
        }
        return buildGraph(blocks);
    }

    private List<BasicBlock<I>> partition(List<I> body) {
        List<BasicBlock<I>> finished = new ArrayList<>();
        BasicBlock<I> current = emptyBlock();

        for (I inst : body) {
            if (adapter.isLabel(inst)) {
                if (!current.instructions().isEmpty()) {
                    finished.add(current);
                    current = emptyBlock();
                }
                String name = adapter.labelOf(inst).orElseThrow();
                current.labels().add(name);
                if (labelToId.put(name, current.id()) != null) {
                    throw new IllegalStateException("Duplicate label: " + name);
                }
            } else if (adapter.isTerminator(inst)) {
                current.instructions().add(inst);
                finished.add(current);
                current = emptyBlock();
            } else {
                current.instructions().add(inst);
            }
        }

        if (!current.instructions().isEmpty() || !current.labels().isEmpty()) {
            finished.add(current);
        }

        return finished;
    }

    private BasicBlock<I> emptyBlock() {
        return new BasicBlock<>(nextId++, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    }

    private ControlFlowGraph<I> buildGraph(List<BasicBlock<I>> blocks) {
        List<GraphNode<I>> nodes = new ArrayList<>();
        nodes.add(new EntryNode<>(new ArrayList<>()));
        nodes.add(new ExitNode<>(new ArrayList<>()));
        nodes.addAll(blocks);

        ControlFlowGraph<I> cfg = new ControlFlowGraph<>(nodes, labelToId, adapter);

        addEdge(cfg.entry(), blocks.get(0));

        for (BasicBlock<I> block : blocks) {
            I last = block.lastInstruction();
            if (adapter.isReturn(last)) {
                addEdge(block, cfg.exit());
            } else if (adapter.isUnconditionalJump(last)) {
                int targetId = labelToId.get(adapter.targetOf(last).orElseThrow());
                addEdge(block, cfg.requireNode(targetId));
            } else if (adapter.isConditionalJump(last)) {
                processConditionalJump(cfg, block, adapter.targetOf(last).orElseThrow());
            } else {
                addEdge(block, fallthroughNode(cfg, block));
            }
        }

        return cfg;
    }

    private void processConditionalJump(ControlFlowGraph<I> cfg, BasicBlock<I> block, String target) {
        int targetId = labelToId.get(target);
        addEdge(block, cfg.requireNode(targetId));
        addEdge(block, fallthroughNode(cfg, block));
    }

    private @NotNull GraphNode<I> fallthroughNode(ControlFlowGraph<I> cfg, BasicBlock<I> block) {
        int id = block.id();
        return id == cfg.slotCount() - 1 ? cfg.exit() : cfg.requireNode(id + 1);
    }

    private void addEdge(GraphNode<I> from, GraphNode<I> to) {
        from.successors().add(to.id());
        to.predecessors().add(from.id());
    }
}
