package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.coloring;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.AsmType;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.instruction.Move;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.ProcedureContext;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.common.RegisterAllocationApplier;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

final class RegisterCoalescer {
    private RegisterCoalescer() { }

    static boolean coalesce(ProcedureContext ctx, InterferenceGraph gpr, InterferenceGraph fpr) {
        int gprCount = countRegisters(gpr);
        int fprCount = countRegisters(fpr);
        boolean coalesced = false;

        // 并查集，存储合并结果
        RegisterDisjointSet registers = new RegisterDisjointSet();

        for (var inst : ctx.func().insts) {
            if (!(inst instanceof Move move) || !(move.asmType instanceof AsmType.PrimitiveType)) {
                continue;
            }

            HighLevelOperand src = registers.find(move.src);
            HighLevelOperand dst = registers.find(move.dst);
            InterferenceGraph graph = move.asmType == AsmType.DOUBLE ? fpr : gpr;
            int k = move.asmType == AsmType.DOUBLE ? fprCount : gprCount;

            if (src.equals(dst) || !graph.hasNode(src) || !graph.hasNode(dst) || graph.interferes(src, dst)) {
                continue;
            }

            // 处理 伪寄存器之间 和 伪寄存器与物理寄存器之间 的 Move 指令
            // 若出现物理寄存器，则始终尝试合并至物理寄存器
            boolean keepSource = src instanceof LA64Register;
            HighLevelOperand keep = keepSource ? src : dst;
            if ((keepSource ? dst : src) instanceof Pseudo remove) {
                // 伪寄存器之间，适用 Briggs 测试
                // 伪寄存器与物理寄存器之间，适用 Briggs 测试和 George 测试，通过其一即可
                if (briggs(graph, remove, keep, k)
                    || (keep instanceof LA64Register && george(graph, remove, keep, k))) {
                    registers.union(remove, keep);
                    graph.merge(remove, keep);
                    coalesced = true;
                }
            }
        }

        if (coalesced) {
            RegisterAllocationApplier.rewriteCoalesced(ctx.func(), registers.replacements());
        }
        return coalesced;
    }

    private static int countRegisters(InterferenceGraph graph) {
        return (int) graph.nodes().stream().filter(LA64Register.class::isInstance).count();
    }

    private static boolean briggs(InterferenceGraph graph, Pseudo remove, HighLevelOperand keep, int k) {
        // Briggs 测试：合并后，度数大于等于 k 的邻居数小于 k

        // 合并后的邻居
        Set<HighLevelOperand> neighbors = new HashSet<>(graph.neighbors(remove));
        neighbors.addAll(graph.neighbors(keep));

        int significantNeighbors = 0;
        for (HighLevelOperand neighbor : neighbors) {
            // 合并后邻居的度数
            int degree = graph.degree(neighbor);
            if (graph.interferes(neighbor, remove) && graph.interferes(neighbor, keep)) {
                // 若邻居同时与 remove 和 keep 相邻，则合并后度数减一
                degree--;
            }

            if ((degree >= k) && (++significantNeighbors >= k)) {
                return false;
            }
        }
        return true;
    }

    private static boolean george(InterferenceGraph graph, Pseudo pseudo, HighLevelOperand register, int k) {
        // George 测试：伪寄存器的每个邻居要么与指定物理寄存器相邻，要么度数小于 k

        for (HighLevelOperand neighbor : graph.neighbors(pseudo)) {
            if (!graph.interferes(neighbor, register) && (graph.degree(neighbor) >= k)) {
                return false;
            }
        }
        return true;
    }

    private static final class RegisterDisjointSet {
        private final Map<HighLevelOperand, HighLevelOperand> father = new LinkedHashMap<>();

        HighLevelOperand find(HighLevelOperand operand) {
            if (!father.containsKey(operand)) {
                father.put(operand, operand);
                return operand;
            }

            if (father.get(operand).equals(operand)) {
                return operand;
            } else {
                HighLevelOperand root = find(father.get(operand));
                father.put(operand, root);
                return root;
            }
        }

        void union(Pseudo remove, HighLevelOperand keep) {
            father.put(remove, keep);
        }

        Map<Pseudo, HighLevelOperand> replacements() {
            Map<Pseudo, HighLevelOperand> replacements = new LinkedHashMap<>();
            for (HighLevelOperand u : father.keySet()) {
                if (u instanceof Pseudo pseudo) {
                    HighLevelOperand root = find(u);
                    if (!root.equals(u)) {
                        replacements.put(pseudo, root);
                    }
                }
            }
            return replacements;
        }
    }
}
