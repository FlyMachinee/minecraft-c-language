package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.coloring;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.CompilerOptions;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.RegisterAllocationApplier;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.liveness.LivenessAnalysis;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.dataflow.DataFlowResult;

import java.util.*;

public final class GraphColoringAllocator {
    private GraphColoringAllocator() { }

    public static void allocate(ProcedureContext ctx, CompilerOptions options) {
        InterferenceGraph gprGraph;
        InterferenceGraph fprGraph;

        while (true) {
            DataFlowResult liveness = LivenessAnalysis.analyze(ctx);
            gprGraph = InterferenceGraphBuilder.buildIntegerGraph(ctx, liveness);
            fprGraph = InterferenceGraphBuilder.buildFloatingPointGraph(ctx, liveness);
            if (!RegisterCoalescer.coalesce(ctx, gprGraph, fprGraph)) {
                break;
            }
            ctx.updateCfg();
        }

        boolean dump = options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_INTERFERENCE);
        boolean compact = options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_INTERFERENCE_COMPACT);
        boolean spillCost = options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_INTERFERENCE_SPILL_COST);
        boolean hidePhysicalOnly =
            options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_INTERFERENCE_HIDE_PHYSICAL_ONLY);
        boolean colored = options.dumping().contains(CompilerOptions.DumpKind.HL_ASM_INTERFERENCE_COLORED);

        if (dump && !colored) {
            dumpGraph(gprGraph, ctx.func().name + "_gpr", compact, spillCost, hidePhysicalOnly);
            dumpGraph(fprGraph, ctx.func().name + "_fpr", compact, spillCost, hidePhysicalOnly);
        }

        Map<Pseudo, LA64Register> gprAllocation = color(gprGraph);
        Map<Pseudo, LA64Register> fprAllocation = color(fprGraph);

        if (dump && colored) {
            dumpGraph(gprGraph, ctx.func().name + "_gpr_colored", compact, spillCost, hidePhysicalOnly);
            dumpGraph(fprGraph, ctx.func().name + "_fpr_colored", compact, spillCost, hidePhysicalOnly);
        }

        RegisterAllocationApplier.apply(ctx.func(), gprAllocation, fprAllocation);
    }

    private static void dumpGraph(InterferenceGraph graph, String name, boolean compact, boolean spillCost,
        boolean hidePhysicalOnly) {
        if (compact) {
            System.out.println("=== Dumping Compact Interference Graph for " + name + " ===");
            System.out.print(InterferenceGraphDumper.toCompactDot(graph, "interference_" + name, spillCost));
        } else {
            System.out.println("=== Dumping Interference Graph for " + name + " ===");
            System.out.print(InterferenceGraphDumper.toDot(graph, "interference_" + name, spillCost, hidePhysicalOnly));
        }
        System.out.println("=== Dumping Complete ===");
        System.out.println();
    }

    private static Map<Pseudo, LA64Register> color(InterferenceGraph graph) {
        List<LA64Register> registers = graph.nodes().stream()
                                            .filter(LA64Register.class::isInstance)
                                            .map(LA64Register.class::cast)
                                            .sorted(Comparator.comparingInt(LA64Register::getNumber))
                                            .toList();

        // 物理寄存器节点预着色
        for (HighLevelOperand id : graph.nodes()) {
            InterferenceGraph.Node node = graph.node(id);
            node.color = id instanceof LA64Register reg ? registerColor(reg) : 0;
            node.spilled = false;
        }

        Deque<Pseudo> stack = simplify(graph, registers.size());
        return select(graph, registers, stack);
    }

    private static Deque<Pseudo> simplify(InterferenceGraph graph, int registerCount) {
        Map<Pseudo, Integer> degrees = new LinkedHashMap<>();
        Deque<Pseudo> lowDegree = new ArrayDeque<>();
        Deque<Pseudo> stack = new ArrayDeque<>();

        for (HighLevelOperand id : graph.nodes()) {
            if (id instanceof Pseudo pseudo) {
                int degree = graph.degree(pseudo);
                degrees.put(pseudo, degree);
                if (degree < registerCount) {
                    lowDegree.addLast(pseudo);
                }
            }
        }

        // 循环移除度小于寄存器数量的伪寄存器，将其压栈
        while (!degrees.isEmpty()) {
            // 若没有这样的伪寄存器，则选择一个来溢出
            // 该溢出并不是真正的溢出
            Pseudo next = lowDegree.isEmpty() ? selectSpillCandidate(graph, degrees) : lowDegree.pollFirst();
            degrees.remove(next);
            stack.push(next);

            // 更新相邻节点的度数
            for (HighLevelOperand neighbor : graph.neighbors(next)) {
                if (neighbor instanceof Pseudo pseudo && degrees.containsKey(pseudo)) {
                    int degree = degrees.get(pseudo) - 1;
                    degrees.put(pseudo, degree);
                    if (degree < registerCount) {
                        lowDegree.addLast(pseudo);
                    }
                }
            }
        }
        return stack;
    }

    private static Pseudo selectSpillCandidate(InterferenceGraph graph, Map<Pseudo, Integer> degrees) {
        // 溢出成本为 spillCost / degree，选择成本最小的伪寄存器溢出
        return degrees.entrySet().stream()
                      .min(Comparator.comparingDouble(
                          e -> graph.node(e.getKey()).spillCost / Math.max(1, e.getValue())))
                      .orElseThrow()
                      .getKey();
    }

    private static Map<Pseudo, LA64Register> select(InterferenceGraph graph, List<LA64Register> registers,
        Deque<Pseudo> stack) {

        Map<Pseudo, LA64Register> allocation = new LinkedHashMap<>();

        // (曾经) 被使用过的颜色集合
        BitSet usedColors = new BitSet();

        // 依次为栈中的节点着色
        while (!stack.isEmpty()) {
            Pseudo pseudo = stack.pop();

            // 相邻节点的已使用颜色
            BitSet forbidden = new BitSet();
            for (HighLevelOperand neighbor : graph.neighbors(pseudo)) {
                forbidden.set(graph.node(neighbor).color);
            }

            // 从空闲的颜色中挑选一个作为当前节点的着色
            // 优先级：使用过的 caller-save > 未使用过的 caller-save > 使用过的 callee-save > 未使用过的 callee-save
            LA64Register best = null;
            // 计算每个颜色的优先级值，选择优先级值最小的颜色
            int minPriority = Integer.MAX_VALUE;

            for (LA64Register reg : registers) {
                int color = registerColor(reg);
                if (forbidden.get(color)) {
                    continue;
                }

                int priority = (reg.isStatic() ? 2 : 0) + (usedColors.get(color) ? 0 : 1);
                if (priority < minPriority) {
                    best = reg;
                    minPriority = priority;
                }
            }

            InterferenceGraph.Node node = graph.node(pseudo);
            if (best == null) {
                // 无可选颜色，溢出
                node.spilled = true;
            } else {
                // 着色
                node.color = registerColor(best);
                allocation.put(pseudo, best);
                usedColors.set(node.color);
            }
        }
        return allocation;
    }

    private static int registerColor(LA64Register register) {
        return register.getNumber() + 1;
    }
}
