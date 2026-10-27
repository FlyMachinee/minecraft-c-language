package net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg;

import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.BasicBlock;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.cfg.node.GraphNode;
import net.flymachine.minecraftclanguage.content.logic.compiler.common.instruction.AbstractInstruction;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class ControlFlowGraphDumper {

    private ControlFlowGraphDumper() { }

    public static <I extends AbstractInstruction> void dump(ControlFlowGraph<I> cfg, PrintStream stream) {
        stream.println("ControlFlowGraph(");
        for (GraphNode<I> node : cfg.nodes()) {
            dumpNode(node, stream);
            stream.println(",");
        }
        indent(stream, 0);
        stream.append(")");
    }

    private static <I extends AbstractInstruction> void dumpNode(GraphNode<I> node, PrintStream stream) {
        switch (node.type()) {
            case ENTRY -> {
                indent(stream, 1);
                stream.println("EntryNode(");
                field(stream, "id", String.valueOf(node.id()));
                field(stream, "successors", String.valueOf(node.successors()));
                indent(stream, 1);
                stream.append(")");
            }
            case EXIT -> {
                indent(stream, 1);
                stream.println("ExitNode(");
                field(stream, "id", String.valueOf(node.id()));
                field(stream, "predecessors", String.valueOf(node.predecessors()));
                indent(stream, 1);
                stream.append(")");
            }
            case BASIC_BLOCK -> {
                BasicBlock<I> block = (BasicBlock<I>) node;
                indent(stream, 1);
                stream.println("BasicBlock(");
                field(stream, "id", String.valueOf(block.id()));
                field(stream, "labels", String.valueOf(block.labels()));
                field(stream, "predecessors", String.valueOf(block.predecessors()));
                field(stream, "successors", String.valueOf(block.successors()));
                indent(stream, 2);
                stream.append("instructions=[\n");
                for (I instruction : block.instructions()) {
                    instruction.dump(stream, 3, true);
                    stream.println(",");
                }
                indent(stream, 2);
                stream.append("]\n");
                indent(stream, 1);
                stream.append(")");
            }
            default -> throw new IllegalStateException("Unknown node type: " + node.type());
        }
    }

    private static void field(PrintStream stream, String name, String value) {
        indent(stream, 2);
        stream.append(name).append('=').append(value).append(",\n");
    }

    public static <I extends AbstractInstruction> void dumpPretty(ControlFlowGraph<I> cfg, PrintStream stream) {
        stream.append("ControlFlowGraph(")
              .append(String.valueOf(cfg.nodes().size()))
              .append(" nodes) {\n");

        indent(stream, 1);
        stream.println("[ENTRY]");

        for (GraphNode<I> node : cfg.nodes()) {
            if (node.isEntry() || node.isExit()) {
                continue;
            }
            dumpPrettyBlock((BasicBlock<I>) node, stream);
        }

        indent(stream, 1);
        stream.println("[EXIT]");

        indent(stream, 0);
        stream.append('}');
    }

    private static <I extends AbstractInstruction> void dumpPrettyBlock(
        BasicBlock<I> block, PrintStream stream) {

        indent(stream, 1);
        stream.append('[').append(String.valueOf(block.id())).append(']');
        if (!block.labels().isEmpty()) {
            stream.append(' ');
            List<String> labels = block.labels();
            if (labels.size() == 1) {
                stream.append(labels.get(0));
            } else {
                stream.append(String.valueOf(labels));
            }
            stream.append(":");
        }
        stream.append(" pred=").append(String.valueOf(block.predecessors()));
        stream.append(" succ=").append(String.valueOf(block.successors()));
        stream.println();

        for (I instruction : block.instructions()) {
            instruction.dumpPretty(stream, 2, true);
            stream.println();
        }
    }

    private static void indent(PrintStream stream, int indentLevel) {
        stream.print("    ".repeat(indentLevel));
    }

    /**
     * 生成只含节点名称的概览图 DOT 文本
     */
    public static <I extends AbstractInstruction> String toDotOverview(ControlFlowGraph<I> cfg, String graphName) {
        StringBuilder dot = new StringBuilder(512);
        appendDotHeader(dot, graphName + "_overview");
        appendDotNodes(dot, cfg, false);
        appendDotEdges(dot, cfg);
        dot.append("}\n");
        return dot.toString();
    }

    /**
     * 生成带指令序列的完整图 DOT 文本
     */
    public static <I extends AbstractInstruction> String toDotDetailed(ControlFlowGraph<I> cfg, String graphName) {
        StringBuilder dot = new StringBuilder(1024);
        appendDotHeader(dot, graphName + "_detailed");
        appendDotNodes(dot, cfg, true);
        appendDotEdges(dot, cfg);
        dot.append("}\n");
        return dot.toString();
    }

    private static void appendDotHeader(StringBuilder dot, String graphName) {
        dot.append("digraph \"").append(graphName).append("\" {\n");
        dot.append("    graph [bgcolor=\"transparent\", splines=true, rankdir=TB, dpi=300,"
                   + " fontname=\"Fira Code\", fontcolor=\"black\"];\n");
        dot.append("    node [shape=box, style=rounded, fontname=\"Fira Code\","
                   + " fontcolor=\"black\", color=\"black\"];\n");
        dot.append("    edge [color=\"black\", dir=forward, fontname=\"Fira Code\","
                   + " fontcolor=\"black\"];\n");
    }

    private static <I extends AbstractInstruction> void appendDotNodes(
        StringBuilder dot, ControlFlowGraph<I> cfg, boolean detailed) {

        dot.append("    ").append(dotId(cfg.entry())).append(" [label=<<B>Entry</B>>];\n");
        dot.append("    ").append(dotId(cfg.exit())).append(" [label=<<B>Exit</B>>];\n");

        for (BasicBlock<I> block : cfg.blocks()) {
            dot.append("    ").append(dotId(block));
            if (detailed) {
                dot.append(" [xlabel=").append(blockTitle(block))
                   .append(", label=").append(detailedLabel(block)).append("]");
            } else {
                dot.append(" [label=").append(blockTitle(block)).append("]");
            }
            dot.append(";\n");
        }
    }

    private static <I extends AbstractInstruction> void appendDotEdges(StringBuilder dot, ControlFlowGraph<I> cfg) {
        for (GraphNode<I> node : cfg.nodes()) {
            for (int successorId : node.successors()) {
                GraphNode<I> successor = cfg.node(successorId);
                if (successor == null) {
                    continue;
                }
                dot.append("    ").append(dotId(node))
                   .append(" -> ").append(dotId(successor)).append(";\n");
            }
        }
    }

    private static <I extends AbstractInstruction> String dotId(GraphNode<I> node) {
        if (node.isEntry()) {
            return "Entry";
        }
        if (node.isExit()) {
            return "Exit";
        }
        return "B" + node.id();
    }

    private static <I extends AbstractInstruction> String blockTitle(BasicBlock<I> block) {
        return "<<B>B</B><SUB>" + block.id() + "</SUB>>";
    }

    private static <I extends AbstractInstruction> String detailedLabel(BasicBlock<I> block) {
        StringBuilder html = new StringBuilder();
        html.append("<<TABLE BORDER=\"0\" CELLBORDER=\"0\" CELLSPACING=\"0\" CELLPADDING=\"2\">");

        if (block.labels().isEmpty() && block.instructions().isEmpty()) {
            html.append("<TR><TD ALIGN=\"LEFT\">&lt;empty&gt;</TD></TR>");
        } else {
            for (String label : block.labels()) {
                html.append("<TR><TD ALIGN=\"LEFT\"><I>")
                    .append(escapeHtml(label))
                    .append(":</I></TD></TR>");
            }
            for (I instruction : block.instructions()) {
                html.append("<TR><TD ALIGN=\"LEFT\">")
                    .append(escapeHtml(prettyOf(instruction)))
                    .append("</TD></TR>");
            }
        }

        html.append("</TABLE>>");
        return html.toString();
    }

    private static <I extends AbstractInstruction> String prettyOf(I instruction) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream stream = new PrintStream(buffer, true, StandardCharsets.UTF_8);
        instruction.dumpPretty(stream, 0, false);
        stream.flush();
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private static String escapeHtml(String raw) {
        return raw.replace("\r", "")
                  .replace("\n", " ")
                  .replace("&", "&amp;")
                  .replace("<", "&lt;")
                  .replace(">", "&gt;");
    }
}
