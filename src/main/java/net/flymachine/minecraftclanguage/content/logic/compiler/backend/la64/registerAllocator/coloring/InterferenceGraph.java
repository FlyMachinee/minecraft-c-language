package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.coloring;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.RegisterAllowance;
import org.jgrapht.Graph;
import org.jgrapht.Graphs;
import org.jgrapht.generate.CompleteGraphGenerator;
import org.jgrapht.graph.DefaultEdge;
import org.jgrapht.graph.SimpleGraph;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class InterferenceGraph {
    private final LA64Register.RegType regType;
    private final Graph<HighLevelOperand, DefaultEdge> graph = new SimpleGraph<>(DefaultEdge.class);
    private final Map<HighLevelOperand, Node> nodesById = new LinkedHashMap<>();

    private InterferenceGraph(LA64Register.RegType regType) {
        this.regType = regType;
    }

    public static InterferenceGraph baseGprGraph() {
        return baseGraph(RegisterAllowance.GPR_ALLOWANCE);
    }

    public static InterferenceGraph baseFprGraph() {
        return baseGraph(RegisterAllowance.FPR_ALLOWANCE);
    }

    public static InterferenceGraph baseGraph(RegisterAllowance allowance) {
        LA64Register.RegType regType = allowance.isGpr ? LA64Register.RegType.GPR : LA64Register.RegType.FPR;
        InterferenceGraph graph = new InterferenceGraph(regType);
        allowance.argumentReg.forEach(reg -> graph.addNode((HighLevelOperand) reg, Double.POSITIVE_INFINITY));
        allowance.temporaryReg.forEach(reg -> graph.addNode((HighLevelOperand) reg, Double.POSITIVE_INFINITY));
        allowance.staticReg.forEach(reg -> graph.addNode((HighLevelOperand) reg, Double.POSITIVE_INFINITY));

        new CompleteGraphGenerator<HighLevelOperand, DefaultEdge>().generateGraph(graph.graph);
        return graph;
    }

    public LA64Register.RegType regType() {
        return regType;
    }

    public void addNode(HighLevelOperand id) {
        addNode(id, 0.0);
    }

    public void addNode(HighLevelOperand id, double spillCost) {
        if (!(id instanceof Pseudo) && !(id instanceof LA64Register reg && reg.getType() == regType)) {
            throw new IllegalArgumentException("Invalid interference graph node: " + id);
        }
        if (graph.addVertex(id)) {
            nodesById.put(id, new Node(id, spillCost));
        }
    }

    public void addEdge(HighLevelOperand left, HighLevelOperand right) {
        if (!left.equals(right)) {
            graph.addEdge(left, right);
        }
    }

    public Set<HighLevelOperand> nodes() {
        return Collections.unmodifiableSet(graph.vertexSet());
    }

    public Node node(HighLevelOperand id) {
        Node node = nodesById.get(id);
        if (node == null) {
            throw new IllegalArgumentException("Interference graph node not found: " + id);
        }
        return node;
    }

    public boolean hasNode(HighLevelOperand id) {
        return nodesById.containsKey(id);
    }

    public Set<HighLevelOperand> neighbors(HighLevelOperand id) {
        return Collections.unmodifiableSet(Graphs.neighborSetOf(graph, id));
    }

    boolean interferes(HighLevelOperand left, HighLevelOperand right) {
        return graph.containsEdge(left, right);
    }

    void merge(Pseudo remove, HighLevelOperand keep) {
        for (HighLevelOperand neighbor : neighbors(remove)) {
            addEdge(keep, neighbor);
        }
        graph.removeVertex(remove);
        nodesById.remove(remove);
    }

    public int degree(HighLevelOperand id) {
        return graph.degreeOf(id);
    }

    Graph<HighLevelOperand, DefaultEdge> graph() {
        return graph;
    }

    public final class Node {
        public final HighLevelOperand id;
        public double spillCost = 0;
        public int color = 0;
        public boolean spilled = false;

        private Node(HighLevelOperand id) {
            this.id = id;
        }

        private Node(HighLevelOperand id, double spillCost) {
            this.id = id;
            this.spillCost = spillCost;
        }

        public Set<HighLevelOperand> neighbors() { return InterferenceGraph.this.neighbors(id); }
    }
}
