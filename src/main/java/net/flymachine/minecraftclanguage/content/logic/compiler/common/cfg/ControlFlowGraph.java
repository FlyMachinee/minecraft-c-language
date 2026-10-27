package net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.EntryNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.ExitNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.GraphNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.InstructionTraits;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.*;

public final class ControlFlowGraph<I extends AbstractInstruction> {

    private final List<GraphNode<I>> slots;
    private final Map<String, Integer> labelToId;
    private List<GraphNode<I>> liveNodes;
    private List<BasicBlock<I>> liveBlocks;
    private final InstructionTraits<I> adapter;

    public ControlFlowGraph(
        List<GraphNode<I>> nodes, Map<String, Integer> labelToId, InstructionTraits<I> adapter) {
        this.slots = nodes;
        this.labelToId = labelToId;
        this.adapter = adapter;
    }

    public EntryNode<I> entry() {
        return (EntryNode<I>) slots.get(0);
    }

    public ExitNode<I> exit() {
        return (ExitNode<I>) slots.get(1);
    }

    /**
     * 返回按照节点 ID 排序的所有节点的不可变列表快照，已经排除了被删除的节点
     */
    public List<GraphNode<I>> nodes() {
        if (liveNodes == null) {
            List<GraphNode<I>> live = new ArrayList<>(slots.size());
            for (GraphNode<I> node : slots) {
                if (node != null) {
                    live.add(node);
                }
            }
            liveNodes = Collections.unmodifiableList(live);
        }
        return liveNodes;
    }

    /**
     * 返回按照节点 ID 排序的所有基本块的不可变列表快照，已经排除了被删除的节点
     */
    public List<BasicBlock<I>> blocks() {
        if (liveBlocks == null) {
            List<BasicBlock<I>> live = new ArrayList<>();
            for (GraphNode<I> node : nodes()) {
                if (node instanceof BasicBlock<I> block) {
                    live.add(block);
                }
            }
            liveBlocks = Collections.unmodifiableList(live);
        }
        return liveBlocks;
    }

    private void invalidateView() {
        liveNodes = null;
        liveBlocks = null;
    }

    /**
     * 返回所有节点的列表，包括被删除的节点（为 null），按照节点 ID 排序排列
     */
    public List<GraphNode<I>> slots() {
        return slots;
    }

    public int slotCount() {
        return slots.size();
    }

    public @Nullable GraphNode<I> node(int id) {
        return id >= 0 && id < slots.size() ? slots.get(id) : null;
    }

    public @NotNull GraphNode<I> requireNode(int id) {
        GraphNode<I> node = node(id);
        if (node == null) {
            throw new IllegalArgumentException("Node with id " + id + " does not exist");
        }
        return node;
    }

    /**
     * 删除 ID 为 id 的节点，并移除其入边和出边
     */
    public void deleteNode(int id) {
        if (id == 0 || id == 1) {
            throw new IllegalArgumentException("Cannot delete entry or exit node");
        }

        if (id < 0 || id >= slots.size() || slots.get(id) == null) {
            throw new IllegalArgumentException("Node with id " + id + " does not exist");
        }

        BasicBlock<I> nodeToDelete = (BasicBlock<I>) slots.get(id);
        for (int predecessorId : nodeToDelete.predecessors()) {
            if (!slots.get(predecessorId).successors().remove(Integer.valueOf(nodeToDelete.id()))) {
                throw new IllegalStateException("Inconsistent graph");
            }
        }
        for (int successorId : nodeToDelete.successors()) {
            if (!slots.get(successorId).predecessors().remove(Integer.valueOf(nodeToDelete.id()))) {
                throw new IllegalStateException("Inconsistent graph");
            }
        }

        slots.set(id, null);
        invalidateView();

        for (String label : nodeToDelete.labels()) {
            labelToId.remove(label);
        }
    }

    public Map<String, Integer> labelToIdMap() {
        return Collections.unmodifiableMap(labelToId);
    }

    public BasicBlock<I> blockByLabel(String label) {
        Integer id = labelToId.get(label);
        if (id == null) {
            throw new IllegalStateException("No block found for label: " + label);
        }
        return (BasicBlock<I>) requireNode(id);
    }

    public boolean hasLabel(String label) {
        return labelToId.containsKey(label);
    }

    /**
     * 移除指定标签（基本块以及映射），返回是否成功移除
     * <p>
     * 需保证标签已不被语句使用
     */
    public void removeLabel(String label) {
        Integer id = labelToId.remove(label);
        if (id == null) {
            throw new IllegalStateException("No block found for label: " + label);
        }
        BasicBlock<I> block = (BasicBlock<I>) requireNode(id);
        block.labels().remove(label);
    }

    /**
     * 将标签添加到指定的基本块中
     * <p>
     * 需保证标签在图中唯一
     */
    public void addLabelToBlock(String label, int id) {
        if (labelToId.containsKey(label)) {
            throw new IllegalArgumentException("Label already exists: " + label);
        }
        labelToId.put(label, id);
        BasicBlock<I> block = (BasicBlock<I>) requireNode(id);
        block.labels().add(label);
    }

    public static <I extends AbstractInstruction> ControlFlowGraph<I> build(
        List<I> insts, InstructionTraits<I> adapter) {
        ControlFlowGraphBuilder<I> builder = new ControlFlowGraphBuilder<>(insts, adapter);
        return builder.build();
    }

    public List<I> flatten() {
        List<I> flattened = new ArrayList<>();
        for (BasicBlock<I> block : blocks()) {
            for (String label : block.labels()) {
                flattened.add(adapter.makeLabel(label));
            }
            flattened.addAll(block.instructions());
        }
        return flattened;
    }

    /**
     * 检查控制流图的一致性，返回发现的问题列表，空列表表示通过
     */
    public List<String> validate() {
        List<String> problems = new ArrayList<>();
        checkSlots(problems);
        checkEdges(problems);
        checkSuccessorCounts(problems);
        checkLabels(problems);
        checkInstructions(problems);
        return problems;
    }

    private void checkSlots(List<String> problems) {
        if (slots.size() < 2) {
            problems.add("graph must have at least the entry and exit slots, found " + slots.size());
            return;
        }
        if (!(slots.get(0) instanceof EntryNode)) {
            problems.add("slot 0 must be an entry node, found " + describe(slots.get(0)));
        }
        if (!(slots.get(1) instanceof ExitNode)) {
            problems.add("slot 1 must be an exit node, found " + describe(slots.get(1)));
        }
        for (int id = 0; id < slots.size(); id++) {
            GraphNode<I> node = slots.get(id);
            if (node == null) {
                continue;
            }
            if (node.id() != id) {
                problems.add("node in slot " + id + " reports id " + node.id());
            }
            if (id >= 2 && node.type() != GraphNode.NodeType.BASIC_BLOCK) {
                problems.add("slot " + id + " holds a " + node.type() + " node, expected a basic block");
            }
        }
    }

    private void checkEdges(List<String> problems) {
        for (GraphNode<I> node : nodes()) {
            for (int successorId : node.successors()) {
                GraphNode<I> successor = node(successorId);
                if (successor == null) {
                    problems.add("node " + node.id() + " has dangling successor " + successorId);
                } else if (!successor.predecessors().contains(node.id())) {
                    problems.add("edge " + node.id() + " -> " + successorId
                                 + " has no matching entry in the successor's predecessors");
                }
            }
            for (int predecessorId : node.predecessors()) {
                GraphNode<I> predecessor = node(predecessorId);
                if (predecessor == null) {
                    problems.add("node " + node.id() + " has dangling predecessor " + predecessorId);
                } else if (!predecessor.successors().contains(node.id())) {
                    problems.add("edge " + predecessorId + " -> " + node.id()
                                 + " has no matching entry in the predecessor's successors");
                }
            }
        }
    }

    private void checkSuccessorCounts(List<String> problems) {
        for (GraphNode<I> node : nodes()) {
            int expected = expectedSuccessorCount(node);
            if (expected < 0) {
                continue;
            }
            int actual = node.successors().size();
            if (actual != expected) {
                problems.add("node " + node.id() + " (" + node.type() + ") has " + actual
                             + " successors, expected " + expected);
            }
        }
    }

    private int expectedSuccessorCount(GraphNode<I> node) {
        if (node.isExit()) {
            return 0;
        }
        if (node.isEntry()) {
            return 1;
        }
        if (!(node instanceof BasicBlock<I> block)) {
            return -1;
        }
        I last = block.lastInstruction();
        if (last == null || adapter.isUnconditionalJump(last) || adapter.isReturn(last)) {
            return 1;
        }
        if (adapter.isConditionalJump(last)) {
            return 2;
        }
        return 1;
    }

    private void checkLabels(List<String> problems) {
        for (BasicBlock<I> block : blocks()) {
            for (String label : block.labels()) {
                Integer mapped = labelToId.get(label);
                if (mapped == null) {
                    problems.add("label '" + label + "' owned by node " + block.id()
                                 + " is missing from the label map");
                } else if (mapped != block.id()) {
                    problems.add("label '" + label + "' maps to node " + mapped
                                 + " but is owned by node " + block.id());
                }
            }
        }
        for (Map.Entry<String, Integer> entry : labelToId.entrySet()) {
            if (node(entry.getValue()) == null) {
                problems.add("label '" + entry.getKey() + "' maps to missing node " + entry.getValue());
            }
        }
    }

    private void checkInstructions(List<String> problems) {
        for (BasicBlock<I> block : blocks()) {
            for (I instruction : block.instructions()) {
                if (adapter.isLabel(instruction)) {
                    problems.add("node " + block.id() + " holds a label inside its instruction list");
                }
            }
            checkJumpTarget(block, problems);
        }
    }

    private void checkJumpTarget(BasicBlock<I> block, List<String> problems) {
        I last = block.lastInstruction();
        Optional<String> targetOpt = adapter.targetOf(last);
        if (targetOpt.isEmpty()) {
            return;
        }

        String target = targetOpt.get();
        Integer targetId = labelToId.get(target);
        if (targetId == null) {
            problems.add("node " + block.id() + " jumps to unknown label '" + target + "'");
        } else if (!block.successors().contains(targetId)) {
            problems.add("node " + block.id() + " jumps to '" + target + "' (node " + targetId
                         + ") which is not among its successors");
        }
    }

    private static <I extends AbstractInstruction> String describe(GraphNode<I> node) {
        return node == null ? "null" : node.type().toString();
    }
}
