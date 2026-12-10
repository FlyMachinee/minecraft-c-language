package net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.registerAllocator.coloring;

import net.flymachine.minecraftclanguage.content.logic.architecture.la64.register.LA64Register;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.HighLevelOperand;
import net.flymachine.minecraftclanguage.content.logic.compiler.backend.la64.highLevel.operand.Pseudo;
import org.jgrapht.Graph;
import org.jgrapht.graph.AsSubgraph;
import org.jgrapht.graph.DefaultEdge;
import org.jgrapht.nio.Attribute;
import org.jgrapht.nio.AttributeType;
import org.jgrapht.nio.DefaultAttribute;
import org.jgrapht.nio.IntegerIdProvider;
import org.jgrapht.nio.dot.DOTExporter;

import java.io.StringWriter;
import java.util.*;
import java.util.stream.Collectors;

public final class InterferenceGraphDumper {
    private static final String OUTLINE_COLOR = "#000000";
    private static final double OUTLINE_WIDTH = 1.2;
    private static final String[] FILL_COLORS = {
        "#D9AFAFCC", "#D9BFAFCC", "#D9CFAFCC", "#D9D9AFCC",
        "#CFD9AFCC", "#BFD9AFCC", "#AFD9AFCC", "#AFD9BFCC",
        "#AFD9CFCC", "#AFD9D9CC", "#AFCFD9CC", "#AFBFD9CC",
        "#AFAFD9CC", "#BFAFD9CC", "#CFAFD9CC", "#D9AFD9CC",
        "#D9AFCFCC", "#D9AFBFCC", "#E3C8C8CC", "#E3D0C8CC",
        "#E3DCC8CC", "#DCE3C8CC", "#D0E3C8CC", "#C8E3C8CC",
        "#C8E3D0CC", "#C8E3DCCC", "#C8DCE3CC", "#C8D0E3CC",
        "#C8C8E3CC", "#D0C8E3CC", "#DCC8E3CC", "#E3C8DCCC"
    };

    private InterferenceGraphDumper() { }

    public static String toDot(InterferenceGraph graph, String graphName) {
        return toDot(graph, graphName, false);
    }

    public static String toDot(InterferenceGraph graph, String graphName, boolean showSpillCost) {
        return toDot(graph, graphName, showSpillCost, false);
    }

    public static String toDot(InterferenceGraph graph, String graphName, boolean showSpillCost,
        boolean hidePhysicalOnly) {
        Set<HighLevelOperand> visibleNodes =
            graph.nodes().stream()
                 .filter(id -> !hidePhysicalOnly || id instanceof Pseudo ||
                               graph.neighbors(id).stream().anyMatch(Pseudo.class::isInstance))
                 .sorted(Comparator.comparingInt(
                     id -> id instanceof LA64Register reg ? reg.getNumber() : Integer.MAX_VALUE))
                 .collect(Collectors.toCollection(LinkedHashSet::new));

        Graph<HighLevelOperand, DefaultEdge> visible = new AsSubgraph<>(graph.graph(), visibleNodes);
        Map<HighLevelOperand, String> positions = registerPositions(visibleNodes, showSpillCost, hidePhysicalOnly);

        var exporter = new DOTExporter<HighLevelOperand, DefaultEdge>(new IntegerIdProvider<>());
        exporter.setGraphIdProvider(() -> quoteDot(graphName));
        exporter.setGraphAttributeProvider(() -> graphAttributes(hidePhysicalOnly));
        exporter.setVertexAttributeProvider(id ->
                                                nodeAttributes(graph.node(id), showSpillCost, positions.get(id), null));
        exporter.setEdgeAttributeProvider(edge ->
                                              edgeAttributes(visible.getEdgeSource(edge), visible.getEdgeTarget(edge)));

        var writer = new StringWriter();
        exporter.exportGraph(visible, writer);
        return writer.toString();
    }

    public static String toCompactDot(InterferenceGraph graph, String graphName, boolean showSpillCost) {
        Set<HighLevelOperand> pseudos = graph.nodes().stream()
                                             .filter(Pseudo.class::isInstance)
                                             .collect(Collectors.toCollection(LinkedHashSet::new));
        Graph<HighLevelOperand, DefaultEdge> visible = new AsSubgraph<>(graph.graph(), pseudos);

        Map<Set<HighLevelOperand>, List<String>> groups = new LinkedHashMap<>();
        List<HighLevelOperand> registers = graph.nodes().stream()
                                                .filter(LA64Register.class::isInstance)
                                                .sorted(Comparator.comparingInt(id -> ((LA64Register) id).getNumber()))
                                                .toList();
        for (HighLevelOperand id : registers) {
            Set<HighLevelOperand> neighbors = graph.neighbors(id).stream()
                                                   .filter(Pseudo.class::isInstance)
                                                   .collect(Collectors.toSet());
            if (!neighbors.isEmpty()) {
                groups.computeIfAbsent(neighbors, ignored -> new ArrayList<>())
                      .add("$" + ((LA64Register) id).getPrimaryName());
            }
        }

        Map<HighLevelOperand, List<String>> markers = new HashMap<>();
        List<String> legend = new ArrayList<>();
        for (var entry : groups.entrySet()) {
            String group = "R" + (legend.size() + 1);
            legend.add(group + " = " + String.join(", ", entry.getValue()));
            for (HighLevelOperand pseudo : entry.getKey()) {
                markers.computeIfAbsent(pseudo, ignored -> new ArrayList<>()).add(group);
            }
        }

        var exporter = new DOTExporter<HighLevelOperand, DefaultEdge>(new IntegerIdProvider<>());
        exporter.setGraphIdProvider(() -> quoteDot(graphName));
        exporter.setGraphAttributeProvider(() -> {
            Map<String, Attribute> attrs = graphAttributes(false);
            attrs.put("layout", DefaultAttribute.createAttribute("neato"));
            attrs.put("overlap", DefaultAttribute.createAttribute("false"));
            attrs.put("pack", DefaultAttribute.createAttribute(12));
            if (!legend.isEmpty()) {
                attrs.put("labelloc", DefaultAttribute.createAttribute("t"));
                attrs.put("fontname", DefaultAttribute.createAttribute(quoteDot("Fira Code")));
                attrs.put("label", DefaultAttribute.createAttribute(quoteDot(String.join("\n", legend))));
            }
            return attrs;
        });
        exporter.setVertexAttributeProvider(id ->
                                                nodeAttributes(graph.node(id), showSpillCost, null,
                                                               markers.getOrDefault(id, List.of())));
        exporter.setEdgeAttributeProvider(edge ->
                                              edgeAttributes(visible.getEdgeSource(edge), visible.getEdgeTarget(edge)));

        var writer = new StringWriter();
        exporter.exportGraph(visible, writer);
        return writer.toString();
    }

    private static Map<HighLevelOperand, String> registerPositions(Set<HighLevelOperand> visibleNodes,
        boolean showSpillCost, boolean hidePhysicalOnly) {
        List<HighLevelOperand> registers = visibleNodes.stream()
                                                       .filter(LA64Register.class::isInstance)
                                                       .toList();
        Map<HighLevelOperand, String> positions = new HashMap<>();
        int count = registers.size();
        double spacing = showSpillCost ? 1.35 : 1.0;
        double radius = count > 1 ? spacing / (2 * Math.sin(Math.PI / count)) : 0;

        for (int i = 0; i < count; i++) {
            double x;
            double y;
            if (hidePhysicalOnly) {
                x = i * spacing;
                y = 0;
            } else {
                double angle = 2 * Math.PI * i / count;
                x = radius * Math.sin(angle);
                y = radius * Math.cos(angle);
            }
            positions.put(registers.get(i), x + "," + y + "!");
        }
        return positions;
    }

    private static Map<String, Attribute> edgeAttributes(HighLevelOperand source, HighLevelOperand target) {
        boolean physicalOnly = source instanceof LA64Register && target instanceof LA64Register;
        Map<String, Attribute> attrs = new LinkedHashMap<>();
        attrs.put("color", DefaultAttribute.createAttribute(physicalOnly ? "#0000002B" : OUTLINE_COLOR));
        attrs.put("penwidth", DefaultAttribute.createAttribute(physicalOnly ? 0.85 : OUTLINE_WIDTH));
        return attrs;
    }

    private static Map<String, Attribute> graphAttributes(boolean hidePhysicalOnly) {
        Map<String, Attribute> attrs = new LinkedHashMap<>();
        attrs.put("layout", DefaultAttribute.createAttribute("neato"));
        attrs.put("overlap", DefaultAttribute.createAttribute("scale"));
        attrs.put("start", DefaultAttribute.createAttribute(42));
        if (hidePhysicalOnly) {
            attrs.put("sep", DefaultAttribute.createAttribute("\"+20\""));
        }
        attrs.put("splines", DefaultAttribute.createAttribute("line"));
        attrs.put("dpi", DefaultAttribute.createAttribute(300));
        attrs.put("bgcolor", DefaultAttribute.createAttribute("transparent"));
        attrs.put("outputorder", DefaultAttribute.createAttribute("edgesfirst"));
        attrs.put("pad", DefaultAttribute.createAttribute(0.24));
        return attrs;
    }

    private static Map<String, Attribute> nodeAttributes(InterferenceGraph.Node node, boolean showSpillCost,
        String position, List<String> registerGroups) {
        Map<String, Attribute> attrs = new LinkedHashMap<>();
        String name = node.id instanceof LA64Register reg ? "$" + reg.getPrimaryName()
            : "%" + ((Pseudo) node.id).name();
        attrs.put("fontname", DefaultAttribute.createAttribute("Fira Code"));
        attrs.put("fontcolor", DefaultAttribute.createAttribute(OUTLINE_COLOR));
        attrs.put("color", DefaultAttribute.createAttribute(OUTLINE_COLOR));
        attrs.put("penwidth", DefaultAttribute.createAttribute(OUTLINE_WIDTH));

        if (position != null) {
            attrs.put("pos", DefaultAttribute.createAttribute(position));
        }
        if (node.color > 0) {
            String fill = FILL_COLORS[(node.color - 1) % FILL_COLORS.length];
            attrs.put("fillcolor", DefaultAttribute.createAttribute(fill));
            attrs.put("style", DefaultAttribute.createAttribute(node.spilled ? "dashed,filled" : "filled"));
        } else if (node.spilled) {
            attrs.put("style", DefaultAttribute.createAttribute("dashed"));
        }
        if (showSpillCost || registerGroups != null) {
            String label = escapeLabel(name)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
            if (registerGroups != null && !registerGroups.isEmpty()) {
                label += " <FONT POINT-SIZE=\"8\">[" + String.join(", ", registerGroups) + "]</FONT>";
            }
            if (showSpillCost) {
                double spillCost = node.spillCost;
                String cost = spillCost == Double.POSITIVE_INFINITY
                    ? "&#8734;" : Double.toString(spillCost);
                label += "<BR/><FONT POINT-SIZE=\"8\">" + cost + "</FONT>";
            }

            attrs.put("label", new DefaultAttribute<>(label, AttributeType.HTML));
            attrs.put("shape", DefaultAttribute.createAttribute("box"));
            attrs.put("width", DefaultAttribute.createAttribute(0.42));
            attrs.put("height", DefaultAttribute.createAttribute(0.32));
            attrs.put("margin", DefaultAttribute.createAttribute("0.06,0.03"));
            attrs.put("fontsize", DefaultAttribute.createAttribute(11));
        } else {
            attrs.put("label", DefaultAttribute.createAttribute(escapeLabel(name)));
            attrs.put("shape", DefaultAttribute.createAttribute("circle"));
            attrs.put("width", DefaultAttribute.createAttribute(0.55));
            attrs.put("height", DefaultAttribute.createAttribute(0.55));
            attrs.put("fontsize", DefaultAttribute.createAttribute(13));
        }

        return attrs;
    }

    private static String quoteDot(String value) {
        return "\"" + escapeLabel(value).replace("\"", "\\\"") + "\"";
    }

    private static String escapeLabel(String value) {
        return value.replace("\\", "\\\\").replace("\r", "\\r").replace("\n", "\\n");
    }

}
